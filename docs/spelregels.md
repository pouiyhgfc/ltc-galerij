# Spelregels voor elke bouwer (Claude, Gemini, Opus)

1. **Eerst lezen:** `AGENTS.md`, `OVERDRACHT.md` en je eigen taak. Doe **alleen** die taak.
2. **Branch:** `feat/A-xx-korte-naam` vanaf de nieuwste `main` (`git checkout main && git pull`). Push de branch, Claude opent en merget de PR. Nooit direct op `main` pushen (behalve Claude bij het fundament).
3. **Precies de namen uit het plan.** De Interfaces-blokken zijn bindend: dezelfde klasse-, functie- en bestandsnamen, en dezelfde parameters. Twijfel je, zet het dan als vraag in je terugmelding in plaats van te gokken.
4. **Verboden zonder akkoord van Claude:**
   - code die bestanden schrijft, wist, verplaatst of hernoemt, of metadata schrijft (enige uitzonderingen: `prullenbak/PrullenbakVraag.kt`, `verplaats/Verplaatser.kt` — alleen `RELATIVE_PATH`, nooit inhoud of wissen —, `bewerk/KopieBewaarder.kt` en het tussenbestand van `bewerk/VideoMaker.kt`, zoals in de plannen van de foto- en video-editor);
   - nieuwe permissies (zoals `MANAGE_EXTERNAL_STORAGE`);
   - nieuwe bibliotheken buiten het plan;
   - versies veranderen in `gradle/libs.versions.toml`;
   - workflows aanpassen;
   - sleutels in de repo zetten.
5. **Uiterlijk:** alleen kleuren uit `LtcKleuren`. Geen animaties die schuiven of springen, geen pop-ups. Teksten in het Nederlands.
6. **Tests:** pure logica krijgt een JVM-test in `app/src/test/...`. Tests nooit afzwakken om ze groen te krijgen.
7. **Controle:** de PR-build (test, lint en debug-build) moet groen zijn. Lokaal bouwen hoeft niet.
8. **Wat is er nieuw:** merkt de gebruiker iets van je taak, schrijf dat dan in `docs/nieuw.txt` (vervang wat er stond). Dat staat in de app bij de update.
9. **Klein houden:** één taak is één PR. Niet opruimen of formatteren buiten je taak.
10. **Terugmelding** (maximaal 10 regels): wat er gedaan is, welke bestanden, en twijfels. Geen code terugplakken.
