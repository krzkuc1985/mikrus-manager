# Środowisko deweloperskie (Windows, bez uprawnień admina)

Stan: 2026-10-06. Wszystko w `%LOCALAPPDATA%` (bez instalacji maszynowych), zmienne na poziomie użytkownika.

## Zainstalowane (✅)

| Komponent | Wersja | Ścieżka |
| --- | --- | --- |
| JDK (Microsoft OpenJDK) | 21.0.12.1 LTS | `%LOCALAPPDATA%\Programs\jdk-21.0.12.1+1` |
| Android cmdline-tools | latest (13114758) | `%LOCALAPPDATA%\Android\Sdk\cmdline-tools\latest` |
| Android platform-tools (adb) | 37.0.1 | `%LOCALAPPDATA%\Android\Sdk\platform-tools` |
| Android platform | **android-37.0** (+ android-36) | `%LOCALAPPDATA%\Android\Sdk\platforms\android-37.0` |
| Android build-tools | **37.0.0** (+ 36.0.0) | `%LOCALAPPDATA%\Android\Sdk\build-tools\37.0.0` |
| Android emulator | latest | `%LOCALAPPDATA%\Android\Sdk\emulator` |
| System image | android-36;google_apis;x86_64 | `...\system-images\android-36\google_apis\x86_64` |
| AVD | `Mikrus_API36` (Pixel 6) | `~\.android\avd\Mikrus_API36.avd` |
| Android Studio | 2026.2.1 | `C:\Program Files\Android\Android Studio` |
| AEHD (akceleracja emulatora) | 2.2 — działa | `...\extras\google\Android_Emulator_Hypervisor_Driver` |
| Git | 2.51.1 | systemowy |
| winget | 1.29.380 | systemowy |

Zmienne `JAVA_HOME`, `ANDROID_HOME`, `ANDROID_SDK_ROOT` + `PATH` ustawione dla użytkownika.
**Uwaga:** biegnące już procesy (np. sesja OpenCode) ich nie widzą — w każdej nowej powłoce ustaw je jawnie (niżej).

## Wersje projektu (zweryfikowane, działające)

| Element | Wersja |
| --- | --- |
| AGP | 9.4.1 |
| Gradle | 9.8.0 |
| Kotlin | 2.4.20 |
| compileSdk / targetSdk | 37 |
| minSdk | 26 |
| Compose BOM | 2026.09.00 |
| Retrofit / OkHttp / kotlinx.serialization | 3.0.0 / 5.5.0 / 1.11.0 |

**AGP 9 = wbudowany Kotlin.** Nie stosuj pluginu `org.jetbrains.kotlin.android` — build go odrzuca.
Wersję KGP przypinamy w root `build.gradle.kts` (`buildscript { classpath(kotlin-gradle-plugin:2.4.20) }`),
aby zgadzała się z pluginami Compose i serializacji. DI na razie ręczne (`di/AppContainer.kt`); Hilt dopiero
po potwierdzeniu zgodności KSP.

## Budowanie z terminala

```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\Programs\jdk-21.0.12.1+1"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:ANDROID_HOME\emulator;$env:Path"

.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --console=plain
```

Wynik: `app\build\outputs\apk\debug\app-debug.apk`. Status z ostatniego uruchomienia: **BUILD SUCCESSFUL**, 99/99 testów OK (stan 2026-10-17).

`local.properties` (gitignored) zawiera `sdk.dir` (forward slashe).

## Emulator

```powershell
emulator -avd Mikrus_API36
adb devices
```

AEHD 2.2 działa (`emulator -accel-check` → „installed and usable”), ale **host-GPU tego emulatora bywa niestabilny**
przy syntetycznych gestach (`input swipe`/`motionevent`; na Pixel Launcherze nie łapią uchwytu zmiany rozmiaru).
`input tap` działa. Sprawdzone działające ustawienie:

```powershell
Start-Process -FilePath "$env:ANDROID_HOME\emulator\emulator.exe" `
  -ArgumentList "-avd","Mikrus_API36","-no-boot-anim","-gpu","swiftshader_indirect"
```

**Do testów UI bez klawiatury/dotyku** używamy debugowego seeda profilu (tylko `BuildConfig.DEBUG`):
`MainActivity` czyta `files/seed.json` = `{ "srv": "...", "key": "...", "alias": "..." }`, dodaje profil
i otwiera dashboard. Wstrzyknięcie (klucz nie trafia do linii poleceń):

```powershell
adb push seed.json /data/local/tmp/seed.json
adb shell run-as dev.kkucharski.mikrusmanager cp /data/local/tmp/seed.json files/seed.json
adb shell am start -n dev.kkucharski.mikrusmanager/.MainActivity
```

AVD używa API 36; docelowo można utworzyć AVD na API 37 (`system-images;android-37.0;google_apis;x86_64`).

## Do zainstalowania w razie potrzeby

```powershell
sdkmanager "platforms;android-37.0" "build-tools;37.0.0"   # już zainstalowane
sdkmanager "system-images;android-37.0;google_apis;x86_64" # opcjonalny obraz API 37
```
