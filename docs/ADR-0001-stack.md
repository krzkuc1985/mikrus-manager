# ADR-0001 — Stack technologiczny aplikacji

Data: 2026-10-06 · Status: przyjęte

## Kontekst

Budujemy nieoficjalną aplikację Android do monitorowania VPS mikr.us. Wymagania: widget na pulpit (CPU/RAM/dysk +
amfetamina), obsługa wielu serwerów, zgodność wizualna ze stroną, praca w środowisku bez uprawnień administratora.

## Decyzje

1. **Natywny Kotlin + Jetpack Compose**, nie Flutter/React Native.
   Uzasadnienie: widgety na pulpicie (Glance) są realne tylko natywnie; pełna kontrola nad motywem i bezpieczeństwem.
2. **AGP 9.4.1 + Gradle 9.8 + wbudowany Kotlin (KGP 2.4.20).**
   Uzasadnienie: współczesne biblioteki AndroidX (Compose 1.12.x, lifecycle 2.11) wymagają AGP ≥9.1 i compileSdk 37.
   AGP 9 usuwa potrzebę pluginu `org.jetbrains.kotlin.android`.
3. **compileSdk = targetSdk = 37, minSdk = 26.**
4. **Material 3, dark-first**, kolory z `docs/DESIGN-TOKENS.md`.
5. **Retrofit 3 + OkHttp 5 + kotlinx.serialization** + `converter-kotlinx-serialization`.
6. **DI: ręczny kontener** (`AppContainer`) na start, Hilt odłożony.
   Uzasadnienie: KSP ma obecnie własną numerację (2.3.x) rozjechaną z Kotlinem (2.4.x) — ryzyko blokady builda.
   Hilt wrócimy w Etapie 1 po weryfikacji zgodności KSP/KGP.
7. **Bezpieczeństwo:** klucz API w nagłówku `Authorization`, docelowo w `EncryptedSharedPreferences`/Keystore;
   brak telemetrii; brak logowania sekretów.

## Konsekwencje

- Szybki, działający build (zweryfikowany 2026-10-06: `assembleDebug` + 3 testy; obecnie 99/99 testów).
- Trzeba pamiętać o przypięciu KGP w root `build.gradle.kts`, gdy używamy pluginu Compose/serializacji.
- Ewentualne problemy z wtyczkami trzecimi zakładającymi `kotlin.android` — rozwiązywać przez wbudowany Kotlin.

## Weryfikacja

`.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL, `app-debug.apk` (~13,7 MB).
