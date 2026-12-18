# Grok Trading AI Android App — பதிப்பு 12.2

## V12.2 — 50-Coin Smart Market Dashboard + Binance 5m 10-Agent Paper Floor
- CHIEF, SCOUT, RUG, WHALE, SNIPER, RISK, EXIT, SHILL, SIGNAL, JOURNAL என்ற 10 role-based agents.
- ஒவ்வொரு 50 USDT Spot pair scan-லும் 10 role report; SCOUT candle quality, RUG 5-candle quote-volume + latest/20-bar volume ratio, SNIPER RSI/EMA/MACD confirmation, RISK final veto.
- Hard -15% stop; +80% வந்தால் original position-இன் பாதியை விற்று, மீதியை peak-இல் இருந்து -15% trailing stop மூலம் நிர்வகிக்கும்.
- WHALE holder-cluster / SHILL social intelligence தரவு Binance spot kline endpoint-ல் கிடைக்காது; N/A என்று காட்டப்படும். சரிபார்க்கப்பட்டதாக app கூறாது.
- Agent floor deterministic rule-based logic; 10 தனித்த AI/LLM agents அல்ல.

## பாதுகாப்பு
- இந்த APK PAPER TRADING மட்டும் செய்கிறது. Live Binance orders இல்லை.
- 5m quote-volume என்பது pool liquidity அல்ல; 10x entry-size rule-க்கு market-volume proxy மட்டுமே.
- Stop-loss என்பது gap/slippage காரணமாக குறிப்பிட்ட விலையில் execute ஆகும் உத்தரவாதம் அல்ல.
- 30 நாள் paper observation மற்றும் Binance Testnet integration/testing முடியும் வரை live trading தொடங்க வேண்டாம்.
- API keys-ஐ APK-ல் சேமிக்க வேண்டாம் அல்லது யாரிடமும் பகிர வேண்டாம்.

## Build
Java 17 + Gradle + Android Gradle Plugin 8.7.3. GitHub Actions workflow debug APK-ஐ உருவாக்கும்.


## V12.2 Dashboard
- 50 USDT Spot pairs; unavailable symbols are reported per scan.
- Market breadth summary: loaded/unavailable counts, BUY/SELL/HOLD counts, bullish/bearish EMA trend, average RSI and last refresh.
- Ranked top-8 indicator watchlist with signal, score, RSI and trend.


## V13.0 — Institutional Trading Intelligence (Paper)
- Scanner target expanded to 100 Binance USDT Spot pairs; unavailable/delisted symbols are reported during scan.
- V12.2 portfolio, 10-role risk floor and local SharedPreferences data keys are retained.
- Live exchange orders remain disabled. Paper mode only until a separately reviewed and explicitly authorized release.
- Planned V13 modules: advanced indicators, order-book/sentiment, multi-timeframe confirmation, risk analytics, backtest metrics, trade journal, alerts, and emergency stop.


## V13.0 implementation notes
- 100-symbol USDT Spot watchlist; scan results explicitly list symbols unavailable on Binance.
- Expanded rule-based technical analysis: EMA, RSI, MACD, rolling VWAP, Bollinger bands, ATR, ADX-style directional-strength proxy and simplified Supertrend confirmation.
- Ranked six-point indicator score and VWAP/Supertrend-confirmed BUY rule; signal changes appear in the in-app alert panel and optional Tamil voice alert.
- Manual multi-timeframe confirmation across 5m, 15m and 1h.
- Manual Binance depth snapshot with bid/ask quantity imbalance and spread; public Fear & Greed and BTC dominance feeds are best-effort and show unavailable when the provider rate-limits or is offline.
- ATR-aware paper position sizing capped by the existing 5 USDT trade amount; paper backtest now reports profit factor and an approximate marked-equity maximum drawdown.
- Emergency stop disables auto scan and auto paper entries. It does not liquidate existing simulated positions.
- Existing SharedPreferences keys for balance, positions and history are unchanged to preserve V12.2 local paper data.
- This remains transparent rule-based analysis, not an LLM or guaranteed trading signal. WHALE holder-cluster and SHILL social-feed intelligence remain unavailable without dedicated feeds. Live exchange orders are not implemented or enabled.
