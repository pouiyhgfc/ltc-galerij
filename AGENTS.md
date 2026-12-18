# AGENTS.md — LTC Galerij (voor elke AI-agent: Antigravity, Jules, Claude)

Persoonlijke Android-galerij voor één telefoon (Xiaomi Redmi Note 15 Pro 5G, HyperOS, Android 15/16). Fork van Aves v1.15.14 (Flutter + Kotlin, BSD-3). Taal: Nederlands, kort en praktisch.

**Lees vóór je iets doet:**
1. `OVERDRACHT.md`: de stand en de volgende stap
2. `docs/PLAN.md`: werkstroom, rolverdeling en fases
3. `docs/spelregels.md`: vaste regels (verplicht)
4. je taakkaart in `docs/taken/`

**Kernregels (uit `docs/spelregels.md`):**
- Werk op een branch `feat/T-xx-...` vanaf `my-gallery` en lever een PR naar `my-gallery`. Nooit direct op `my-gallery` of `develop`.
- Eigen code in `lib/custom/` of `android/app/src/main/kotlin/deckers/thibault/aves/custom/`. In Aves-bestanden alleen kleine haakjes met `// CUSTOM: T-xx`.
- Verboden zonder akkoord: code die bestanden wist, verplaatst, hernoemt of metadata in bestanden schrijft; pakketten toevoegen of bijwerken; de Flutter-versie of `.flutter` veranderen; workflows aanpassen; sleutels in de repo zetten.
- Geen gok-API's: zoek in de code op hoe Aves het doet (bestand en functie).
- Bouwen hoeft niet lokaal: GitHub Actions (`.github/workflows/ltc-build.yml`) bouwt elke PR (met analyze) en elke push naar `my-gallery` (dan komt er een release).
