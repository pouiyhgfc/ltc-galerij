# Laptop en telefoon controleren elkaar (30 dec 2026)

**Vraag van Idries:** na een export stonden er 1000, later 2600 foto's op de kaart in plaats van ongeveer 4700. "Synchroniseer de twee apps aan elkaar zodat het nooit fout kan gaan", ook voor nieuwe gebruikers.

## Wat er mis was (bewezen op een echte Android in de cloud)
| | Wat | Gevolg |
|---|---|---|
| 1 | Snapchat-foto's kregen begin december datum en plek van een los script (piexif). Dat vergeet de vier bytes achter een EXIF-lijst. ExifInterface van Android stopt dan vlak vóór de plek. | ruim 2400 foto's zonder plek en in de verkeerde tijdzone |
| 2 | Android leest in video's alleen `©xyz`, niet `loci` (Snapchat) of `location.ISO6709` (laptop). | bijna 1500 video's zonder plek (opgelost in 1.0.109) |
| 3 | Het overzetten zelf was goed: Android ziet na de export elk bestand. | geen |

## Afspraken tussen de twee apps
- **De laptop is de baas.** Na elke export stuurt hij een lijst: pad, grootte, datum, breedte, lengte (`laptop/LaptopLijst.kt`, laptop: `kern/telefoonlijst.py`). Een halve lijst telt nooit mee (aantal en `EINDE`).
- **De app leest eerst zelf** en vult uit de lijst alleen aan wat ontbreekt. Alleen bij hetzelfde pad én dezelfde grootte.
- **Ontbreekt er iets**, dan laat de app Android die bestanden één keer per lijst opzoeken.
- **De app meldt terug** wat hij ziet. De laptop zet dat bij "Gelukt", en Instellingen op de telefoon toont het onder Laptop.
- De verbinding loopt via `LaptopProvider`, alleen voor adb (recht `DUMP`). Geen nieuw recht voor de gebruiker, geen internet.
- Zonder LTC Galerij controleert de laptop alleen of Android alles ziet. Dat werkt met elke galerij-app.

## Controle
Workflow **Samen** (branch `proef-synchroon`): bouwt de app, doet twee exports met de echte kabelcode op een emulator, en vergelijkt per bestand. Draai die na elke wijziging in `index/`, `tijd/` of `laptop/`.
