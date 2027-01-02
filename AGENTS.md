# AGENTS.md — LTC Galerij (voor elke AI-agent: Antigravity/Gemini, Opus, Claude)

Eigen Android-galerij (Kotlin + Jetpack Compose) voor één telefoon: Xiaomi Redmi Note 15 Pro 5G, HyperOS, Android 15/16. **Vooral bekijken**; de app wijzigt nooit bestaande bestanden. Enige uitzondering: de foto-editor bewaart een nieuwe kopie in `Pictures/LTC Bewerkt/` (zie `docs/superpowers/plans/2026-12-22-foto-editor.md`). Verwijderen (op verzoek van Idries, 26-12-2026) gaat alleen via `prullenbak/PrullenbakVraag.kt`, ook bij Dubbele foto's (`dubbel/`), dat zelf alleen leest: altijd naar de prullenbak. Met het recht 'Media beheren' (akkoord Idries, 27-12-2026) gebeurt dat zonder vraag van Android, en pas als de balk met Terugzetten weg is: tot dan staat de foto alleen in `prullenbak/Wachtrij.kt` en is hij nergens in de app te zien. Een nieuwe leesquery in `IndexDao` slaat de tabel `wacht` dus ook over. Nooit `createDeleteRequest`. Verplaatsen (akkoord Idries, 1-1-2027) gaat uitsluitend via `verplaats/Verplaatser.kt` (`RELATIVE_PATH` via `MediaStore.createWriteRequest`), nooit overschrijven, hernoemen of wissen. Taal: Nederlands, kort en praktisch.

**Lees vóór je iets doet:**
1. `OVERDRACHT.md`: de stand en de volgende stap
2. `docs/spelregels.md`: vaste regels (verplicht)
3. De opdracht of het plan dat je krijgt. Voer alleen die taak uit, met precies de namen en het gedrag die erin staan.

Oudere plannen in `docs/superpowers/` zijn achtergrond, geen opdracht.
