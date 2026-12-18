# T-02: Eigen icoon en naam in de app

**Fase:** 1 · **Bouwer:** Gemini (Jules/Antigravity) · **Branch:** `feat/T-02-icoon-naam` · **PR naar:** `my-gallery`

## Doel
Op het startscherm van de telefoon staat een **eigen icoon**: een zwarte achtergrond met een eenvoudig zacht oranje beeldmerk. In de app zelf (menu, Over) staat **"LTC Galerij"** in plaats van "Aves".

## Bestanden
| Bestand | Wat te doen |
|---|---|
| `android/app/src/libre/res/values/colors.xml` | **nieuw**: `ic_launcher_background` = `#000000` |
| `android/app/src/libre/res/values-nl/strings.xml` | **nieuw**: `app_name` = `LTC Galerij` (overschrijft `main/res/values-nl/strings.xml`) |
| `android/app/src/libre/res/drawable/ic_launcher_foreground.xml` | **nieuw**: vector-beeldmerk in `#E8925A` |
| `android/app/src/libre/res/drawable/ic_launcher_mono.xml` | **nieuw**: hetzelfde beeldmerk, eenkleurig (`#FFFFFF`), voor themed icons |
| `lib/l10n/app_en.arb` | regel 2: `"appName"` wordt `"LTC Galerij"` |
| `lib/l10n/app_nl.arb` | regel 2: `"appName"` wordt `"LTC Galerij"` |

## Precies
- **Overschrijven via de flavor, niet in `main`:** zowel `android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` als `ic_launcher_round.xml` gebruiken `@color/ic_launcher_background`, `@drawable/ic_launcher_foreground` en `@drawable/ic_launcher_mono`. Resources met dezelfde naam in `src/libre/res/` winnen automatisch. Raak `src/main/res` dus **niet** aan.
- **Nederlandse app-naam op het startscherm:** `android/app/src/main/res/values-nl/strings.xml` (regel 3) bevat `<string name="app_name">Aves</string>`. Op een Nederlands ingestelde telefoon wint `main/res/values-nl/` van `libre/res/values/strings.xml`. Voeg daarom `android/app/src/libre/res/values-nl/strings.xml` toe:
  ```xml
  <?xml version="1.0" encoding="utf-8"?>
  <resources>
      <string name="app_name">LTC Galerij</string>
  </resources>
  ```
- **Vector:** `android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108"`. Het beeldmerk blijft binnen de veilige zone (cirkel met diameter 66 rond het midden 54,54).
- **Beeldmerk:** een eenvoudig, strak teken, zonder tekst. Voorstel: een **cameralens / sluiter-ring** (ring met dikte ±6 en een kleine stip in het midden). Het mag geen bestaand logo nabootsen.
- **`colors.xml`:**
  ```xml
  <?xml version="1.0" encoding="utf-8"?>
  <resources>
      <color name="ic_launcher_background">#000000</color>
  </resources>
  ```
- **`.arb`:** `"appName": "Aves"` staat al op regel 2 in zowel `lib/l10n/app_en.arb` als `lib/l10n/app_nl.arb`. Pas alleen die waarde aan naar `"LTC Galerij"`; laat `welcomeMessage` en alle andere sleutels ongemoeid.

## Niet doen
- `src/main/res` en de mipmap-PNG's niet aanpassen.
- `android/app/src/main/res/drawable-v31/ic_launcher_splash.xml` (Android 12+ splashscreen) en `lib/widgets/common/identity/aves_logo.dart` (`AvesLogo` in zijmenu/Over) **niet** aanpassen — die komen in fase 3.
- Geen nieuwe pakketten. Geen andere teksten in `.arb`.

## Klaar als
- [ ] De PR-build is groen
- [ ] De diff raakt alleen de 6 bestanden hierboven
- [ ] Op de telefoon: het eigen icoon op het startscherm (na de update kan het even duren of moet je de launcher herstarten), en "LTC Galerij" onder het icoon (ook bij Nederlandse taalinstelling), in het menu en bij Over
