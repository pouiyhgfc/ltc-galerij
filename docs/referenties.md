# Referenties en licenties

| Onderdeel | Bron | Licentie | Gebruik |
|---|---|---|---|
| Jetpack Compose, Material 3, AndroidX | developer.android.com | Apache-2.0 | UI-basis |
| Kotlin | kotlinlang.org | Apache-2.0 | taal |
| Room | developer.android.com | Apache-2.0 | lokale media-index |
| Paging 3 | developer.android.com | Apache-2.0 | grote rasters |
| Coil 3 | coil-kt.github.io/coil | Apache-2.0 | miniaturen en afbeeldingen |
| Media3 / ExoPlayer | developer.android.com | Apache-2.0 | video afspelen |
| Telephoto | saket.github.io/telephoto | Apache-2.0 | zoomen in de viewer |
| `androidx.exifinterface` | developer.android.com | Apache-2.0 | EXIF-tijden en GPS lezen |
| Timeshape | github.com/RomanIakovlev/timeshape | MIT (code) / ODbL (OSM-data) | offline tijdzone via GPS |
| `zstd-jni` | github.com/luben/zstd-jni | BSD-2-Clause | decompressie voor Timeshape |
| MapLibre Native Android | github.com/maplibre/maplibre-native | BSD-2-Clause | kaart en clustering |
| OpenFreeMap | openfreemap.org | ODbL (OpenStreetMap) | online kaarttegels |
| Android Image Cropper | github.com/CanHub/Android-Image-Cropper | Apache-2.0 | bijsnijkader in foto-editor |
| TinyCLIP ViT-40M/32 Text-19M (LAION-400M) | huggingface.co/wkcn, github.com/microsoft/Cream | MIT | zoeken op wat er op een foto staat; verkleind en gemeten in branch `zoekmodel` |
| CLIP-tokenizer (merges) | github.com/openai/CLIP | MIT | Engelse zoektekst in stukjes knippen |
| PicQuery | github.com/greyovo/PicQuery | MIT | alleen de aanpak: CLIP met ONNX Runtime op Android |
| ONNX Runtime Android | github.com/microsoft/onnxruntime | MIT | draait het zoekmodel |
| ML Kit tekstherkenning (Chinees + Latijn) | developers.google.com/ml-kit | Google-voorwaarden, gesloten | tekst op foto's lezen, op de telefoon; versturen van gebruiksgegevens staat uit in het manifest |
| FrequencyWords (nl) + opus-mt-nl-en | github.com/hermitdave/FrequencyWords, huggingface.co/Helsinki-NLP | CC-BY-SA-4.0 (lijst), Apache-2.0 (model) | woordenlijst Nederlands naar Engels; eigen verbeteringen in branch `zoekmodel` |
| JUnit 4 | junit.org | EPL-1.0 | alleen tests |

Bij code die is overgenomen uit ReFra (Apache-2.0) of Aves (BSD-3) staat een bronregel in de code.
