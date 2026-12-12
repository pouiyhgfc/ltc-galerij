# Planning — LTC Galerij

Gemaakt op 12 dec 2026. De uren zijn schattingen voor een beginner met Claude Code (sessies van 1–3 uur, inclusief testen op de telefoon). Pas de planning aan als er tentamens of iets anders tussenkomen.

## Overzicht
| Wanneer | Wat | Uren | Klaar wanneer |
|---|---|---|---|
| **13–19 dec** | **Fase 0:** gereedschap installeren, Flutter-submodule ophalen, keystore maken (met back-up op 2 plekken), `libre` bouwen, installeren op de telefoon. Daarnaast de kaart in de gewone Aves checken (batterij, autostart, locatie van media). **Fase 1:** eigen app-ID, de naam "LTC Galerij" en een icoon. | 3–6 | LTC Galerij staat naast Aves op de telefoon |
| **20–25 dec** | **Fase 2:** thema zwart met oranje. **Fase 3:** Explorer als startscherm op `Fotobibliotheek`, plus de verbergregel voor WhatsApp, LINE en Telegram. | 5–10 | **Eerste mijlpaal**, af vóór vertrek op 26 dec |
| **26 dec – half jan** | Reizen, niet bouwen. Gebruik de app elke dag en noteer wat stoort of mist in `docs/wensen.md`. Maak bewust een paar video's (Maleisië is UTC+8, Thailand UTC+7): dat is testmateriaal voor fase 5. | 0 | Er staat een wensenlijst |
| **Half jan – 31 jan** | **Fase 4:** menu en layout, op basis van de wensenlijst. **Fase 5:** video-tijden omrekenen via GPS (eerst 10 video's loggen, daarna pas opslaan). | 9–17 | De reisvideo's staan op de juiste tijd naast de foto's |
| **Feb – mrt** (tijdens het afstuderen, ±1 sessie per week) | **Fase 6:** snelle offline kaart. Eerst `flutter_map` met lokale `.pmtiles`, alleen als dat niet genoeg is MapLibre. Altijd testen in vliegtuigmodus. | 10–25 | Alle foto's met een locatie staan op de kaart, snel en offline |
| **Later, optioneel** | **Fase 7:** systeemprullenbak, alleen testen op kopieën. Updates van Aves mergen (eens per paar maanden). | 6–10 | |

**Totaal:** ongeveer 15–30 uur tot de eerste mijlpaal en fase 5, en 35–70 uur met de kaart erbij.

## Vaste checks na elke fase
- `./flutterw analyze` geeft geen fouten.
- Een nieuwe build is op de telefoon geïnstalleerd als update, zonder dat er data verloren gaat.
- Getest op `Pictures/TestGalerij` (kopieën) voordat je hem op de echte bibliotheek loslaat.
- Gemerged naar `my-gallery`, gepusht, en de "Stand" in `OVERDRACHT.md` bijgewerkt.

## Nog te beslissen
- Het icoon (fase 1).
- Of de kaart `flutter_map` blijft of MapLibre wordt (na de eerste poging in fase 6).

## Onderzoek
Er is nu geen extra onderzoek nodig: wat nog open staat, zoekt Claude Code op in de code zelf. Alleen vóór fase 6 komt er één prompt over offline kaartpakketten. Draai die pas in februari, want pakketten veranderen snel.
