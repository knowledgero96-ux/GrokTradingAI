# Grok Trading AI Android App

## இந்த project என்ன செய்கிறது?
- CoinGecko public endpoint மூலம் BTC/ETH USD மற்றும் INR snapshot காட்டும்.
- விருப்பமாக xAI Grok API key கொடுத்தால் snapshot அடிப்படையில் தமிழ் analysis தரும்.
- தானாக order place செய்யாது; உறுதியான buy/sell signals அல்லது support/resistance உருவாக்காது.

## APK உருவாக்குவது (GitHub Actions)
1. GitHub-ல் புதிய repository உருவாக்கவும்.
2. இந்த ZIP-ஐ extract செய்து உள்ள files அனைத்தையும் repository-க்கு upload செய்யவும்.
3. GitHub repository > Actions > Build Android APK > Run workflow.
4. Workflow முடிந்ததும் Artifacts பகுதியில் `Grok-Trading-AI-APK` பதிவிறக்கவும்.
5. APK-ஐ Android-ல் நிறுவும்போது browser/files app-க்கு install unknown apps அனுமதி தேவைப்படலாம்.

## API key
Grok analysis-க்கு xAI API key தேவை; xAI API பயன்பாடு கட்டணமாக இருக்கலாம். Key இந்த app-ல் user தானாக உள்ளிடும். யாரிடமும் பகிர வேண்டாம். இது ஒரு ஆரம்ப prototype; API key app-இல் உள்ளிடப்படுவதால் rooted/compromised device-ல் முழுப் பாதுகாப்பு உறுதி செய்ய முடியாது. Production பயன்பாட்டிற்கு secure backend proxy பரிந்துரைக்கப்படுகிறது.

## Build
Java 17 + Gradle + Android Gradle Plugin 8.7.3.
