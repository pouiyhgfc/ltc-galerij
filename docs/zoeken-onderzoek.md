# Zoeken: wat is uitgezocht en gemeten

Lees dit eerst; niet opnieuw uitzoeken. Meetcode: branch `zoekmodel` (`zoekmodel/*.py`), workflow `Zoekmodel`.
Meting: 1.500 COCO-foto's, 58 Nederlandse woorden, score = gemiddelde precisie (AP), gewone pc-processor met 2 threads.

## Metingen (23-12-2026)
| Model | AP | MB | ms/foto |
|---|---|---|---|
| TinyCLIP 40M/19M, klein, met woordenlijst | 0,663 | 45 + 45 | 31 |
| SigLIP 2 B/16-224, niet verkleind, Nederlands los woord | 0,758 | 1500 | 419 |
| idem, "een foto van ..." | 0,745 | | |
| idem, Engels via woordenlijst | 0,798 | | |
| SigLIP 2, kant-en-klare INT8 beeld (onnx-community) | 0,53 | 95 | 253 |
| SigLIP 2, kant-en-klare INT8 tekst | 0,57 | 283 | |
| **SigLIP 2 B/16, eigen verkleining (gekozen)** | **0,811** | 95 + 99 | 356 |
| idem, alles 4 bits | 0,80 | 63 + 99 | 444 |
| idem, alles INT8 | 0,58 | 95 | 123 |
| SigLIP 2 B/32-256, eigen verkleining | 0,773 | 102 | 99 |

Tijden verschillen per GitHub-machine; vergelijk alleen binnen dezelfde ronde.

## Gekozen
- Beeld: INT8, behalve de lagen `fc2` en de kop (die alleen compact opslaan). Precies die lagen maakten het stuk.
- Tekst: 4 bits, woordenschat van 256.000 naar 55.700 stukjes (nl, en, ar, zh, ja). Zoekvector = Nederlands + "a photo of <Engels>".
- Tonen als score > gemiddelde + 2,5 x spreiding, > beste - 0,05 en > 0,08: 85% raak, vindt 66%. Aanwezig haalt minstens 0,092; vuurwerk, paspoort en bubble tea (niet aanwezig) blijven onder 0,075.

## Vast
- Standaard INT8 maakt deze modellen stuk. Beeld: QInt8 per kanaal met `reduce_range`. Tekst: alleen de opslag in INT8, rekenen met gewone getallen.
- Vaste ondergrens 0,12 (extern advies) is te hoog voor SigLIP 2: "strand" haalt 0,115, "kat" 0,108. Grens per zoekvraag bepalen.
- Woordenlijst Nederlands naar Engels helpt, ook bij een meertalig model.
- Google ML Kit: geen Arabisch, en R8 knipt het stuk (NullPointerException in TextRecognition.getClient). Keuze: PaddleOCR PP-OCRv5 via ONNX Runtime.
- Arabische PP-OCRv5 geeft letters in schermvolgorde: omdraaien (`inLeesvolgorde`). De gewone lezer slaat Arabisch soms zeker van zijn zaak over; daarom ook kijken of er te weinig letters zijn.
- Videobeelden met OPTION_CLOSEST: met OPTION_CLOSEST_SYNC krijg je bij korte filmpjes steeds hetzelfde beeld.
- GitHub weigert bestanden boven 100 MB in git: modellen in een prerelease zetten (telt niet mee voor de vaste downloadlink).
- Geen nieuwe permissies, dus geen voorgronddienst: inlezen met de app open of via JobScheduler (sinds 24-12 ook zonder lader, op verzoek van Idries).
- opus-mt-nl-en alleen als ONNX (Xenova); het originele bestand is een onveilige pickle.
- Schermtest: testfoto's met Pillow taggen, niet met piexif (dan leest Android de GPS niet).

- Op zijn kop of een kwartslag rechtsom gefotografeerde tekst gaf 0%: elke regel onder 0,9 zekerheid ook gekeerd lezen.
- Lezen pas na het bekijken van alle foto's is te laat: iemand zoekt meteen. Documenten direct lezen (`tekstachtig.bin`).

## Meting namen op pasjes (24-12-2026)
55 nagemaakte foto's van verzonnen pasjes (recht, scheef, gekeerd, klein, wazig, glans); deel van de naamwoorden goed gelezen.
| Instelling | Gemiddeld | Zwakste |
|---|---|---|
| eerst (foto 1600, zoeken 1280) | 76% | gekeerd en op zijn kop 0%, 35 graden scheef 38% |
| + omgekeerde regels | 94% | 35 graden scheef 38% |
| + foto 2400, zoeken 1600 (alleen documenten) | 99% | 35 graden scheef 93% |

`tekstachtig.bin`: gemiddelde tekstvector van 10 zinnen als "a photo of a passport" min 10 als "a photo of a landscape", 768 getallen.
Pasjes, brieven en bonnen halen 0,12 tot 0,22; gewone foto's blijven onder 0,02. Grens 0,08.
Namen (niet in de woordenlijst, 6+ letters) worden ook met een leesfout gevonden: `lijktErop`.

## Besluiten van Idries
- Het grote model mag (app ongeveer 250 MB) als het beter werkt. TinyCLIP blijft de terugval.

## Hoe het nu werkt
`hulp/zoekbestanden.sh` haalt de modellen uit prerelease `modellen-1` (sha256 gecontroleerd). `ZoekIndexeerder` bekijkt foto's met de app open
of op de achtergrond (`ZoekTaak`), eerst beeld, dan tekst, en bewaart in `zoek.db` (los van `index.db`). `leesZoekVraag` haalt datum, land, plaats,
soort en "zonder" uit de tekst; `Zoeker` geeft twee groepen: "In naam, map of tekst" en "Op de foto".

## Nog niet
Gezichten, tellen, wijken binnen een stad, tekst in video's.
