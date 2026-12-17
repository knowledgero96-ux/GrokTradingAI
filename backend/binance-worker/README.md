# Grok Trading AI — Binance Spot Bridge

This Worker keeps Binance API credentials off the Android APK. **It defaults to Spot Testnet.**

## Required secrets

Set these with `wrangler secret put` (never commit real values):
- `BINANCE_API_KEY`
- `BINANCE_API_SECRET`
- `APP_ACCESS_TOKEN` — generate a long random token for the Android app's Authorization bearer header.

## Deploy (free Cloudflare Workers plan may be sufficient)

1. Create a Cloudflare account and install Wrangler on a trusted computer, or use Cloudflare's web dashboard to create a Worker and paste `src/worker.js`.
2. Add the three secrets above in Worker Settings → Variables and Secrets.
3. Keep `BINANCE_MODE=testnet` and `ALLOW_LIVE_TRADING=false`.
4. Create Binance Spot Testnet API keys and use those keys only.
5. Deploy, then call `GET /health` and authenticated `GET /api/account`.

## API

- `GET /health` — reports configured mode.
- `GET /api/account` — signed account balance request.
- `POST /api/order` — market order. BUY accepts exactly 5 USDT using quoteOrderQty; SELL requires base quantity. Live mode also requires the explicit confirmation string in the request body.
- `GET /api/orders?symbol=BTCUSDT` — open orders for one USDT spot pair.

All private Binance calls are HMAC-SHA256 signed on the Worker. The app must send `Authorization: Bearer APP_ACCESS_TOKEN`. Do not put Binance API key/secret in the APK or send them to anyone.

## Before any real-money mode

This is a minimal execution bridge, not a complete unattended trading service. Do not set live mode until the Android client has order reconciliation, duplicate-order protection, persistent position state, exchange LOT_SIZE/MIN_NOTIONAL filter checks, emergency stop and loss-limit enforcement tested end-to-end. Restrict Binance API permissions to Spot trading only; disable withdrawals and use IP restrictions where possible. Live trading is off by default.
