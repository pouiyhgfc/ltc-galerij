> **VEROUDERD, niet meer volgen.** Dit was de werkwijze van 18 december 2026 voor Task 10 en 11; die zijn klaar. De app mag intussen wel internet gebruiken (kaart), kopieën bewaren en naar de prullenbak verplaatsen. De huidige stand staat in [OVERDRACHT.md](../OVERDRACHT.md), de regels in [spelregels.md](spelregels.md).

# Vervolg via Antigravity (vanaf Task 10)

Claude is gestopt na Task 9. Opus neemt in Antigravity de rol van Claude over: controleren, PR's maken en mergen. Gemini blijft bouwen.

## Stand (18 dec)
- Gemerged op `main`: Task 1–9, plus A-05b (miniaturen), A-07b (mapomslag) en A-10a (Media3 1.9.0 en Telephoto 0.19.0 staan al in `libs.versions.toml`).
- Open: **Task 10** (viewer) en **Task 11** (eindcontrole). Zie `docs/superpowers/plans/2026-12-18-mijlpaal-a.md`.

## Werkwijze per taak
1. Gemini bouwt op een branch `feat/A-xx-...` vanaf de nieuwste `main` en pusht alleen die branch.
2. Opus maakt de PR (GitHub-website of `gh pr create`), wacht tot de check **Bouwen** groen is, leest de diff na tegen `docs/spelregels.md` en het plan, en merget (squash).
3. Is de build rood: er komt een issue met de foutregels. Lees het, herstel op dezelfde branch, en sluit het issue.
4. Elke merge op `main` maakt vanzelf een nieuwe release: https://github.com/pouiyhgfc/ltc-galerij/releases/latest/download/LTC-Galerij.apk

## Bekende valkuilen
- **compileSdk staat op 37.** Bibliotheken die Compose 1.13 meetrekken (zoals Coil 3.7.0) eisen 37.1 en laten de build vallen. Verhoog dus geen versies zonder reden.
- **Database-werk nooit op de hoofdthread.** De DAO-functies zijn `suspend`, of geven een `Flow` of `PagingSource` terug.
- **ViewModels altijd via `viewModel()`.** Dan hoort elke ViewModel bij zijn eigen scherm in de back stack.
- **De app is alleen om te bekijken.** Niets schrijven, wissen, verplaatsen of hernoemen. Geen nieuwe permissies, geen `INTERNET`.

## Aanwijzingen voor Task 10 (viewer)
- `Bron` als in het plan: `Alles` / `Map(pad)`. Route-encodering `alles` of `map:<Uri.encode(pad)>`.
- ID's voor de pager:
  - `Bron.Map`: `dao.idsInMap(pad)` (suspend).
  - `Bron.Alles`: voeg aan `IndexDao` toe: `@Query("SELECT id FROM media ORDER BY momentUtc DESC, id DESC") abstract suspend fun idsAlles(): List<Long>`. Dat is de enige toegestane wijziging in de index.
- Voor één item: voeg toe `@Query("SELECT * FROM media WHERE id = :id") abstract suspend fun item(id: Long): MediaItem?`.
- Foto's:
  - Telephoto `ZoomableAsyncImage(model = item.uri, ...)`. `MediaItem.uri` staat in `nl.ltc.galerij.index`.
  - Tijdens het laden eerst `Miniatuur(item)` tonen, zodat het beeld niet leeg is.
- Video's:
  - Eén `ExoPlayer` alleen voor de pagina die in beeld is (`pagerState.settledPage`).
  - Speelt pas na een tik op play. Bij wegswipen `pause()`, en bij het verlaten van het scherm `release()`.
- Delen: `Intent(ACTION_SEND)` met `type = item.mime`, `putExtra(EXTRA_STREAM, item.uri)` en `FLAG_GRANT_READ_URI_PERMISSION`, gestart via `Intent.createChooser`.
- Info:
  - `ModalBottomSheet` met datum en tijd (`ZoneId.systemDefault()`, Nederlands formaat), map, afmetingen, grootte in MB en de duur.
  - Pure opmaakfuncties krijgen een JVM-test.
- In `LtcApp.kt`:
  - Voeg in elke tabgrafiek de route `"<tab>/viewer?bron={bron}&id={id}"` toe.
  - Koppel de lege `onOpen`-callbacks van Alles, Structuur en Mappen hieraan.
  - Verberg de tabbalk en de bovenbalk zolang de viewer open is.

## Task 11 (eindcontrole, Opus)
- Loop het hele plan na: ontwerp (§ doelen) tegen de code, en de Review Focus-punten 1–5.
- Idries test op de telefoon:
  - alle 4 tabs;
  - doorklikken en terug;
  - van tab wisselen en terugkomen (je staat nog op dezelfde plek);
  - 50 foto's snel swipen;
  - een video afspelen en wegswipen;
  - Delen;
  - Instellingen → Opnieuw inlezen.
- Werk `OVERDRACHT.md` bij. Daarna is mijlpaal A klaar. De Kaart-tab (MapLibre) is een volgende mijlpaal.
