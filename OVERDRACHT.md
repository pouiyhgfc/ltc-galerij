# OVERDRACHT — LTC Galerij (eigen app)

**Wat:** eigen Android-galerij voor Idries' Redmi, alleen om te bekijken, met vier vaste tabs (Alles · Mappen · Structuur · Kaart). Gebouwd en geleverd via GitHub, zonder laptop.
**Ontwerp:** `docs/superpowers/specs/2026-12-18-ltc-galerij-eigen-app-design.md` · **Plan:** `docs/superpowers/plans/2026-12-18-mijlpaal-a.md` · **Regels:** `docs/spelregels.md`

## Locaties
- **GitHub (privé):** https://github.com/pouiyhgfc/ltc-galerij, branch `main` (standaard)
- **Lokaal (voor Antigravity):** `C:\Users\Idrie\project\ltc-galerij`
- **Downloadlink (altijd de nieuwste):** https://github.com/pouiyhgfc/ltc-galerij/releases/latest/download/LTC-Galerij.apk
- **Ondertekenen:** de 4 GitHub-geheimen `LTC_STORE_B64`, `LTC_STORE_PASSWORD`, `LTC_KEY_ALIAS`, `LTC_KEY_PASSWORD`. De sleutel heeft Idries op 2 plekken bewaard.

## Rolverdeling
- **Claude:** het fundament, de index, de logica en de keuzes. Elke PR nakijken en mergen.
- **Gemini (Antigravity):** de schermtaken uit het plan.
- **Opus:** controle van de kaarten.
- **Idries:** testen en issues melden ("Fout" of "Wens").

## Stand
- 18 dec: ontwerp en plan goedgekeurd. De Aves-fork is opgeruimd (de oude releases `ltc-0.*` staan nog op GitHub, Idries verwijdert ze zelf).
- **Task 1 klaar:** de bouwstraat werkt (AGP 9.5.3, Kotlin 2.5.0, Gradle 9.9.4, Compose BOM 2025.12.00), release LTC Galerij 1.0.1.
- **Klaar:** **Mijlpaal A afgerond (Task 1–11):** fundament, tabbalk, toestemmingen, verbergregel, index, miniaturen (Coil 3.3.0 + `loadThumbnail`), Alles (maandkoppen + sleepbalk), mappenboom + mapomslag, Structuur, Mappen, Viewer (#26: Telephoto 0.19.0, Media3 1.9.0, info & delen) en eindcontrole. compileSdk 37.
- **Let op versies:** Coil 3.7.0 en Compose 1.13 eisen compileSdk 37.1. Daarom staat Coil op 3.3.0.
- **Volgende:**
  1. Idries test de nieuwe release op de telefoon (via de vaste downloadlink) en meldt eventuele issues. Als alles bevalt mag de oude Aves-app (`deckers.thibault.aves.ltc`) van de telefoon verwijderd worden.
  2. **Fase 4 — Juiste tijden:** EXIF/video-achtergrondronde en offline GPS-tijdzone.
  3. **Fase 5 — Kaart-tab:** MapLibre + clustering (eerst online, daarna fase 6 offline).

## Plekken in video's (29 dec 2026)
- Android leest in video's alleen het `©xyz`-blok van telefooncamera's. Snapchat gebruikt `loci`, de LTC-app op de laptop (ExifTool, Keys) `location.ISO6709`. `tijd/VideoPlek.kt` leest die erbij; op 1709 echte video's gecontroleerd tegen ExifTool, 0 verschillen.
- `LEESVERSIE` in `Indexeerder`: ophogen als het lezen van plekken beter wordt; dan wordt alles zonder plek één keer opnieuw gelezen.
- Tijden en plekken lezen gaat door als de app dicht is (`ZoekTaak`), en de kaart zegt hoeveel er nog komt. Een bestand dat even niet te openen is, komt de volgende keer opnieuw aan de beurt.

## Laptop en telefoon controleren elkaar (30 dec 2026)
- Plan en oorzaken: `docs/superpowers/plans/2026-12-30-laptop-en-telefoon.md`. Laptopkant: `kern/telefoonlijst.py` in ltc-app.
- `tijd/FotoPlek.kt` leest de plek uit JPEG's waar ExifInterface op vastloopt (piexif zonder "volgende lijst"). `LEESVERSIE` 3: na de update leest de app alles zonder plek één keer opnieuw.
- De tijdzones (Timeshape) nemen veel geheugen. Past het niet, dan leest de app door zonder: de plek klopt meteen, de tijd volgt een volgende keer. `largeHeap` staat daarom aan.
- Een bestand openen via `openFileDescriptor`: alleen het `ParcelFileDescriptor` sluiten, nooit ook het kanaal.
- Workflow Samen (branch `proef-synchroon`) test beide apps samen op een emulator.
