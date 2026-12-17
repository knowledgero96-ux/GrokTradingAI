# Grok Trading AI Android App — பதிப்பு 10.0

## அம்சங்கள்
- Binance public market data மூலம் 30 USDT spot pairs scan.
- ஒவ்வொரு paper trade-க்கும் 5 USDT simulation amount; 0.1% simulated fee.
- Automatic paper scan மற்றும் indicator-based paper trading.
- Portfolio P/L, daily loss limit, stop-loss / take-profit, trade history, candlestick chart.
- Historical candle அடிப்படையிலான backtest.

## முக்கிய குறிப்பு
இந்த APK **Paper Trading மட்டும்** செய்கிறது. Binance account-ஐ இணைக்காது; உண்மையான live orders place செய்யாது. Binance API key-ஐ இந்த app-ல் உள்ளிட வேண்டாம் அல்லது யாரிடமும் பகிர வேண்டாம். Live trading-க்கு பாதுகாப்பான backend, API credential பாதுகாப்பு, permission controls மற்றும் முழுமையான testing தேவை. இந்த build-ல் Live Trading enable செய்யப்படவில்லை.

## Build
Java 17 + Gradle + Android Gradle Plugin 8.7.3. GitHub Actions மூலம் debug APK உருவாக்கப்படும்.
