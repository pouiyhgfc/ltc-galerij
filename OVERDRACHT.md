# OVERDRACHT: LTC Galerij

**Wat:** eigen Android-galerij met vier vaste tabs (Alles, Mappen, Structuur, Kaart), zoeken, een foto- en video-editor en een prullenbak. Gebouwd en geleverd via GitHub, zonder laptop.
**Lees eerst:** dit bestand, dan `docs/spelregels.md`. Hoe deze app met de andere LTC-apps samenhangt: [overzicht](https://github.com/pouiyhgfc/ltc-website/blob/main/docs/overzicht.md).
**Achtergrond:** het ontwerp in `docs/superpowers/specs/` en de plannen in `docs/superpowers/plans/` zeggen waarom iets zo is. Ze zijn van het moment zelf. Spreken ze dit bestand of de code tegen, dan geldt dit bestand.

## Locaties
- **GitHub (openbaar):** https://github.com/pouiyhgfc/ltc-galerij, branch `main`. Dus nooit eigen foto's, namen, plekken of paden in code, tests of schermbeelden.
- **Downloadlink (altijd de nieuwste):** https://github.com/pouiyhgfc/ltc-galerij/releases/latest/download/LTC-Galerij.apk
- **Ondertekenen:** de 4 GitHub-geheimen `LTC_STORE_B64`, `LTC_STORE_PASSWORD`, `LTC_KEY_ALIAS`, `LTC_KEY_PASSWORD`. De eigenaar bewaart de sleutel op 2 plekken.
- **Elke merge op `main` met code gaat meteen naar iedereen** met de downloadlink. Alleen tekst (`docs/`, `.md`) maakt geen nieuwe versie. Wie de app al heeft, ziet de update in de app zelf. Zet daarom bij elke merge met code in `docs/nieuw.txt` wat de gebruiker ervan merkt, in een paar korte regels.

## Rolverdeling
- **Claude** bouwt, controleert en merget (sinds 23 dec 2026).
- **Antigravity (Gemini of Opus)** bouwt alleen een afgebakende opdracht die het krijgt, op een eigen branch. Claude kijkt die na.
- **De eigenaar** test op de telefoon en beslist.

## Stand (2 jan 2027)
Klaar en uitgebracht:
- Alles, Mappen, Structuur, viewer, juiste tijden en de kaart met vlaggen
- Zoeken op wat er op de foto staat, tekst op de foto, plek en datum (met kalender)
- Foto-editor en video-editor, altijd als kopie in `Pictures/LTC Bewerkt`, met Auto volgens het recept van LTC Foto's
- Verwijderen naar de prullenbak met Terugzetten, dubbele foto's zoeken, foto naar het klembord
- Meer foto's tegelijk kiezen, delen en verwijderen (#66)
- Updates in de app: map `updates/`, gelijk aan die in LTC Bestanden en LTC Blokker. Verander je daar iets, doe het dan in alle drie. De app zoekt `update.txt` en `v<versie>/LTC-Galerij.apk` bij de releases; verander die namen nooit. `update-proef.yml` speelt het na op Android 13, 14 en 16.

Nog niet gebouwd: foto's verplaatsen naar mappen en mappen maken. Het ophalen op de laptop moet die verplaatsing dan overnemen; dat deel staat in ltc-app op de branch `fix/vernieuwen-geen-dubbele` (op 2 jan nog niet samengevoegd). Breng het verplaatsen pas uit als dat er ook in zit, anders komen foto's dubbel op de laptop.

**Let op versies:** compileSdk 37. Coil 3.7.0 en Compose 1.13 eisen 37.1, daarom blijft Coil op 3.3.0. Media3 is 1.11.2, Telephoto 0.19.0.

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
