# AI SCALPING BOT — Qajeelfama Ijaarsaa fi Fayyadamaa (Afaan Oromoo)

**AI SCALPING BOT** appii daldaalaa (trading) Android bifa gurraachaa fi warqee (Black & Gold) qabu yoo ta'u, gabaa **XAUUSD (Gold)** fi **BTCUSD (Bitcoin)** qofa irratti shaakala demo kallattii fi xiinxala teeknikaalaa kenna.

> **Hubachiisa Tekinoolojii fi Nageenyaa:**
> - Appiin kun naannoo AI Studio Android keessatti **Kotlin + Jetpack Compose + Android SDK** fayyadamuun ijaarame (Flutter/Dart utuu hin taane Android native dha).
> - Tajaajilli Firebase waan hin banamneef, herregni fayyadamaa fi seenaan daldaalaa kuusaa **Room Database** fi **PBKDF2-SHA256** tiin bilbila keessatti nageenyaan kuufama; ibsi AI ammoo moodii fakkeenyaa (*Sample AI*) fayyadama.
> - **Gatiin gabaa kallattiin** API gabaa ifa ta'e (Binance Public Spot & Kraken Public Feed) irraa dhufa — gatiin sobaa (*fake price*) hin jiru.
> - **Daldaalli Dhugaa (Real Trading)** hanga Broker API wabii qabu (akka OANDA v20 ykn Kraken Pro) server nageenya qabu (backend) irratti wal-qabsiifamee hayyama fayyadamaa argatutti **CUFAA** dha. Furtuun API (*API Secret*) gonkumaa APK keessa hin kaa'amu.

---

## Amaloota Gurguddoo

1. **Seensa fi Galmee Nageenyaa**: Email fi password (PBKDF2-SHA256), uumuu herregaa, deebii gaaffii nageenyaan password jijjiiruu, profile fi Logout.
2. **Gabatee Gurguddaa (Dashboard)**: Baalaansii Demo, Equity, Bu'aa/Kasaaraa Guyyaa, Bu'aa Waliigalaa, Daldaala Banaan, Sadarkaa Injifannoo (Win Rate), Haala Gabaa fi Wal-qunnamtii Kallattii.
3. **Gabaawwan Filataman**: **XAUUSD** fi **BTCUSD** qofa, yeroo chaartii `M1, M5, M15, M30, H1, H4, D1`.
4. **Xiinxala Scalping fi Chaartii**: Candlestick kallattii, EMA 9 / 21 / 50, RSI (14), MACD, ATR volatility filter, Support & Resistance, Entry / Stop Loss / Take Profit, Risk/Reward fi Confidence Score (bu'aa mirkaneessuu hin danda'u).
5. **Daldaala Ofumaan (Auto Trading) fi Harkaan**: Auto Trading ON/OFF, Manual BUY/SELL, Close All, **EMERGENCY STOP**, fi SL/TP ofumaan cufuu.
6. **Hanga Lootii (Lot Size)**: `0.01, 0.02, 0.05, 0.10, 0.20, 0.50, 1.00, 2.00, 5.00` fi galtee lootii filannoo.
7. **Too'annoo Balaa (Risk Management)**: Max Daily Loss, Max Drawdown %, Risk %, Max Open Trades, Daily Profit Target, Trading Session Filter, fi Emergency Account Protection (daldaalli kamiyyuu Stop Loss malee hin raawwatamu).
8. **Qindaa'ina (Settings)**: Afaan (**English** fi **Afaan Oromoo**), Theme Gurraacha, Sagalee beeksisa daldaalaa, fi qindaa'ina Broker Backend.

---

## Akkaataa Install Godhamu (Installation)

1. Koodii pirojektii kanaa gara kompiitara keessanii buufadhaa (`git clone <repo-url>`).
2. **Android Studio** (ykn Gradle + Java 17 + Android SDK 36) banaa.
3. Pirojekticha banaatii Gradle Sync akka xumuramu eegaa.
4. Bilbila Android (akka Samsung Galaxy S9 — Android 8+ / minSdk 24+) USB debugging banaa wal-qabsiisaa ykn Emulator banaa, sana booda **Run** cuqaasaa.

---

## Akkaataa Release APK Ijaaran (Release APK Build Instructions)

### Karaa 1: Command Line (Gradle)

1. Keystore signing keessan qopheessaa (`my-upload-key.jks`) fi environment variables guutaa:
   ```bash
   export KEYSTORE_PATH=/path/to/my-upload-key.jks
   export STORE_PASSWORD=your_store_password
   export KEY_PASSWORD=your_key_password
   ```
2. Release APK ijaaruuf ajaja kana raawwadhaa:
   ```bash
   gradle assembleRelease
   ```
   *(Yoo Gradle wrapper qabaattan `./gradlew assembleRelease` fayyadamaa).*
3. Faayiliin APK xumurame asitti argama:
   `app/build/outputs/apk/release/app-release.apk`

### Karaa 2: GitHub Actions (Ofumaan)

Faayiliin `.github/workflows/build-apk.yml` pirojektii keessatti qophaa'eera:
1. Koodicha gara GitHub push godhaa.
2. GitHub Repository -> **Settings -> Secrets and variables -> Actions** keessatti `ANDROID_STORE_PASSWORD` fi `ANDROID_KEY_PASSWORD` galchaa.
3. GitHub Actions **Java 17**, **Android SDK**, fi **Gradle** ofumaan fe'uun APK ijaaree akka **Artifact** (`ai-scalping-bot-apk`) ol-kaa'a.
