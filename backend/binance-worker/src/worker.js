const TESTNET = "https://testnet.binance.vision";
const LIVE = "https://api.binance.com";
const json = (data, status = 200) => new Response(JSON.stringify(data), {
  status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" }
});

function cors(request, env) {
  const origin = request.headers.get("Origin") || "";
  const allowed = (env.ALLOWED_ORIGIN || "").split(",").map(x => x.trim()).filter(Boolean);
  if (!origin || allowed.includes(origin)) return {
    "access-control-allow-origin": origin || "*",
    "access-control-allow-methods": "GET,POST,OPTIONS",
    "access-control-allow-headers": "authorization,content-type",
    "vary": "Origin"
  };
  return null;
}

async function hmacHex(secret, message) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const signature = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(message));
  return [...new Uint8Array(signature)].map(b => b.toString(16).padStart(2, "0")).join("");
}

async function binanceRequest(env, path, params = {}, method = "GET") {
  const mode = (env.BINANCE_MODE || "testnet").toLowerCase();
  if (mode !== "testnet" && mode !== "live") throw new Error("BINANCE_MODE must be testnet or live");
  if (mode === "live" && env.ALLOW_LIVE_TRADING !== "true") throw new Error("Live trading is disabled by server configuration");
  const base = mode === "live" ? LIVE : TESTNET;
  const values = { ...params, recvWindow: 5000, timestamp: Date.now() };
  const query = new URLSearchParams(values).toString();
  const signature = await hmacHex(env.BINANCE_API_SECRET, query);
  const response = await fetch(`${base}${path}?${query}&signature=${signature}`, {
    method, headers: { "X-MBX-APIKEY": env.BINANCE_API_KEY }
  });
  const body = await response.text();
  let parsed;
  try { parsed = JSON.parse(body); } catch { parsed = { message: body.slice(0, 500) }; }
  if (!response.ok) {
    const error = new Error(parsed.msg || parsed.message || `Binance HTTP ${response.status}`);
    error.status = response.status;
    error.details = parsed;
    throw error;
  }
  return parsed;
}

function authorized(request, env) {
  const token = env.APP_ACCESS_TOKEN;
  return !!token && request.headers.get("Authorization") === `Bearer ${token}`;
}

export default {
  async fetch(request, env) {
    const corsHeaders = cors(request, env);
    if (!corsHeaders) return json({ error: "Origin not allowed" }, 403);
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: corsHeaders });
    const reply = async (data, status = 200) => {
      const response = json(data, status);
      const headers = new Headers(response.headers);
      Object.entries(corsHeaders).forEach(([k, v]) => headers.set(k, v));
      return new Response(response.body, { status: response.status, headers });
    };

    const url = new URL(request.url);
    if (url.pathname === "/health" && request.method === "GET") {
      return reply({ ok: true, mode: env.BINANCE_MODE || "testnet", liveEnabled: env.ALLOW_LIVE_TRADING === "true" });
    }
    if (!authorized(request, env)) return reply({ error: "Unauthorized" }, 401);
    if (!env.BINANCE_API_KEY || !env.BINANCE_API_SECRET || !env.APP_ACCESS_TOKEN) {
      return reply({ error: "Server secrets are not configured" }, 503);
    }

    try {
      if (url.pathname === "/api/account" && request.method === "GET") {
        const account = await binanceRequest(env, "/api/v3/account");
        return reply({
          mode: env.BINANCE_MODE || "testnet",
          canTrade: account.canTrade === true,
          balances: (account.balances || []).filter(x => Number(x.free) > 0 || Number(x.locked) > 0)
        });
      }

      if (url.pathname === "/api/order" && request.method === "POST") {
        const body = await request.json();
        const symbol = String(body.symbol || "").toUpperCase();
        const side = String(body.side || "").toUpperCase();
        if (!/^[A-Z0-9]{5,20}USDT$/.test(symbol)) return reply({ error: "Only USDT spot pairs are allowed" }, 400);
        if (!["BUY", "SELL"].includes(side)) return reply({ error: "Invalid order side" }, 400);

        const mode = (env.BINANCE_MODE || "testnet").toLowerCase();
        if (mode === "live" && body.liveConfirmation !== "I_UNDERSTAND_REAL_MONEY_RISK") {
          return reply({ error: "Explicit live-order confirmation is required" }, 400);
        }

        const params = { symbol, side, type: "MARKET", newOrderRespType: "FULL" };
        if (side === "BUY") {
          const quoteOrderQty = Number(body.quoteOrderQty);
          if (!Number.isFinite(quoteOrderQty) || quoteOrderQty < 5 || quoteOrderQty > 5) {
            return reply({ error: "BUY amount must be exactly 5 USDT for this build" }, 400);
          }
          params.quoteOrderQty = quoteOrderQty.toFixed(2);
        } else {
          const quantity = Number(body.quantity);
          if (!Number.isFinite(quantity) || quantity <= 0) return reply({ error: "Invalid SELL quantity" }, 400);
          params.quantity = String(quantity);
        }
        const order = await binanceRequest(env, "/api/v3/order", params, "POST");
        return reply({
          mode, symbol: order.symbol, orderId: order.orderId, side: order.side,
          status: order.status, executedQty: order.executedQty,
          cumulativeQuoteQty: order.cummulativeQuoteQty, transactTime: order.transactTime,
          fills: (order.fills || []).map(f => ({ price: f.price, qty: f.qty, commission: f.commission, commissionAsset: f.commissionAsset }))
        }, 201);
      }

      if (url.pathname === "/api/orders" && request.method === "GET") {
        const symbol = String(url.searchParams.get("symbol") || "").toUpperCase();
        if (!/^[A-Z0-9]{5,20}USDT$/.test(symbol)) return reply({ error: "Valid USDT pair required" }, 400);
        const orders = await binanceRequest(env, "/api/v3/openOrders", { symbol });
        return reply({ orders });
      }
      return reply({ error: "Not found" }, 404);
    } catch (error) {
      return reply({ error: error.message || "Request failed", details: error.details || null }, error.status || 502);
    }
  }
};
