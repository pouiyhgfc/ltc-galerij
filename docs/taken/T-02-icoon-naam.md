# T-02: Eigen icoon en naam in de app

**Fase:** 1 · **Bouwer:** Gemini (Jules/Antigravity) · **Branch:** `feat/T-02-icoon-naam` · **PR naar:** `my-gallery`

## Doel
Op het startscherm van de telefoon staat een **eigen icoon**: een zwarte achtergrond met een eenvoudig zacht oranje beeldmerk. In de app zelf (menu, Over) staat **"LTC Galerij"** in plaats van "Aves".

## Bestanden
| Bestand | Wat te doen |
|---|---|
| `android/app/src/libre/res/values/colors.xml` | **nieuw**: `ic_launcher_background` = `#000000` |
| `android/app/src/libre/res/drawable/ic_launcher_foreground.xml` | **nieuw**: vector-beeldmerk in `#E8925A` |
| `android/app/src/libre/res/drawable/ic_launcher_mono.xml` | **nieuw**: hetzelfde beeldmerk, eenkleurig (`#FFFFFF`), voor themed icons |
| `lib/l10n/app_en.arb` en `lib/l10n/app_nl.arb` | `"appName"` wordt `"LTC Galerij"` |

## Precies
- **Overschrijven via de flavor, niet in `main`:** `android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` gebruikt `@color/ic_launcher_background`, `@drawable/ic_launcher_foreground` en `@drawable/ic_launcher_mono`. Resources met dezelfde naam in `src/libre/res/` winnen automatisch. Raak `src/main/res` dus **niet** aan.
- **Vector:** `android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108"`. Het beeldmerk blijft binnen de veilige zone (cirkel met diameter 66 rond het midden 54,54).
- **Beeldmerk:** een eenvoudig, strak teken, zonder tekst. Voorstel: een **cameralens / sluiter-ring** (ring met dikte ±6 en een kleine stip in het midden). Het mag geen bestaand logo nabootsen.
- **`colors.xml`:**
  ```xml
  <?xml version="1.0" encoding="utf-8"?>
  <resources>
      <color name="ic_launcher_background">#000000</color>
  </resources>
  ```
- **`.arb`:** pas alleen de waarde van `appName` aan. In `app_nl.arb` voeg je hem toe als hij er niet staat.

## Niet doen
- `src/main/res` en de mipmap-PNG's niet aanpassen.
- Geen nieuwe pakketten. Geen andere teksten in `.arb`.

## Klaar als
- [ ] De PR-build is groen
- [ ] De diff raakt alleen de 5 bestanden hierboven
- [ ] Op de telefoon: het eigen icoon op het startscherm (na de update kan het even duren of moet je de launcher herstarten), en "LTC Galerij" in het menu en bij Over
