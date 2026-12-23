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

## Vast
- Standaard INT8 maakt deze modellen stuk. Beeld: QInt8 per kanaal met `reduce_range`. Tekst: alleen de opslag in INT8, rekenen met gewone getallen.
- Vaste ondergrens 0,12 (extern advies) is te hoog voor SigLIP 2: "strand" haalt 0,115, "kat" 0,108. Grens per zoekvraag bepalen.
- Woordenlijst Nederlands naar Engels helpt, ook bij een meertalig model.
- Google ML Kit: geen Arabisch, en R8 knipt het stuk (NullPointerException in TextRecognition.getClient). Keuze: PaddleOCR PP-OCRv5 via ONNX Runtime.
- GitHub weigert bestanden boven 100 MB in git: modellen in een prerelease zetten (telt niet mee voor de vaste downloadlink).
- Geen nieuwe permissies, dus geen voorgronddienst: inlezen met de app open of via JobScheduler aan de lader.
- opus-mt-nl-en alleen als ONNX (Xenova); het originele bestand is een onveilige pickle.
- Schermtest: testfoto's met Pillow taggen, niet met piexif (dan leest Android de GPS niet).

## Besluiten van Idries
- Het grote model mag (app ongeveer 250 MB) als het beter werkt. TinyCLIP blijft de terugval.
