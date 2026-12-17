# Grok Trading AI Android App

## Version 10.0
- 30 USDT spot-market pairs scanned using Binance public market data.
- 5 USDT fixed paper-trade size with 0.1% simulated fee.
- Automatic paper scanning and indicator-based paper trading.
- Portfolio P/L, daily loss guard, stop-loss / take-profit, trade history and candle chart.
- Backtesting uses historical candles and is not a prediction.

## Important trading limitation
This build is **paper trading only**. It does not connect to a Binance account and does not place live orders. Do not enter or share Binance API keys. Live trading requires a separately secured backend, credential protection, permission controls and end-to-end testing; it is not enabled in this APK.

## Build
Java 17 + Gradle + Android Gradle Plugin 8.7.3. GitHub Actions builds the debug APK.
