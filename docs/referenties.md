# Referenties en licenties

| Onderdeel | Bron | Licentie | Gebruik |
|---|---|---|---|
| Jetpack Compose, Material 3, AndroidX | developer.android.com | Apache-2.0 | UI-basis |
| Kotlin | kotlinlang.org | Apache-2.0 | taal |
| Room | developer.android.com | Apache-2.0 | lokale media-index |
| Paging 3 | developer.android.com | Apache-2.0 | grote rasters |
| Coil 3 | coil-kt.github.io/coil | Apache-2.0 | miniaturen en afbeeldingen |
| Media3 (ExoPlayer, Transformer, Effect, Muxer) | developer.android.com | Apache-2.0 | video afspelen en bewerken |
| Telephoto | saket.github.io/telephoto | Apache-2.0 | zoomen in de viewer |
| `androidx.exifinterface` | developer.android.com | Apache-2.0 | EXIF-tijden en GPS lezen |
| Timeshape | github.com/RomanIakovlev/timeshape | MIT (code) / ODbL (OSM-data) | offline tijdzone via GPS |
| `zstd-jni` | github.com/luben/zstd-jni | BSD-2-Clause | decompressie voor Timeshape |
| MapLibre Native Android | github.com/maplibre/maplibre-native | BSD-2-Clause | kaart en clustering |
| OpenFreeMap | openfreemap.org | ODbL (OpenStreetMap) | online kaarttegels |
| Android Image Cropper | github.com/CanHub/Android-Image-Cropper | Apache-2.0 | bijsnijkader in foto-editor |
| SigLIP 2 B/16-224 | huggingface.co/google/siglip2-base-patch16-224 | Apache-2.0 | zoeken op wat er op een foto staat; zelf verkleind, zie `docs/zoeken-onderzoek.md` |
| PP-OCRv5 mobile | github.com/PaddlePaddle/PaddleOCR | Apache-2.0 | tekst op foto's lezen; ook de instellingen van DBPostProcess |
| GeoNames | geonames.org | CC BY 4.0 | plaatsnamen (steden vanaf 5.000 inwoners) |
| PicQuery | github.com/greyovo/PicQuery | MIT | alleen de aanpak: CLIP met ONNX Runtime op Android |
| ONNX Runtime Android | github.com/microsoft/onnxruntime | MIT | draait het zoekmodel |
| FrequencyWords (nl) + opus-mt-nl-en | github.com/hermitdave/FrequencyWords, huggingface.co/Helsinki-NLP | CC-BY-SA-4.0 (lijst), Apache-2.0 (model) | woordenlijst Nederlands naar Engels; eigen verbeteringen in branch `zoekmodel` |
| Auto-recept: eigen werk uit LTC Foto's (laptop) | github.com/pouiyhgfc/ltc-app, `static/bewerken.js` | eigen werk | recept van de Auto-knop in de foto-editor |
| Dubbelen: eigen werk uit de LTC-app (laptop) | github.com/pouiyhgfc/ltc-app, `kern/media.py`, `kern/sorteren.py` | eigen werk | dHash met afstand 3; hier met een extra controle op 32 x 32 grijswaarden (kopie hooguit 1,2 verschil, andere tekst op dezelfde foto 2,9, grens 1,5) |
| Dubbelen: Immich, Czkawka, snapsift | github.com | AGPL / MIT | alleen de les: foto's kort na elkaar worden snel ten onrechte dubbel genoemd, dus de tijd telt mee en er wordt niets ongevraagd weggegooid |
| JUnit 4 | junit.org | EPL-1.0 | alleen tests |

Bij code die is overgenomen uit ReFra (Apache-2.0) of Aves (BSD-3) staat een bronregel in de code.
