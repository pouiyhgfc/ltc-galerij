# OVERDRACHT — LTC Galerij (eigen app)

**Wat:** eigen Android-galerij voor Idries' Redmi, alleen om te bekijken, met vier vaste tabs (Alles · Mappen · Structuur · Kaart). Gebouwd en geleverd via GitHub, zonder laptop.
**Ontwerp:** `docs/superpowers/specs/2026-12-18-ltc-galerij-eigen-app-design.md` · **Plan:** `docs/superpowers/plans/2026-12-18-mijlpaal-a.md` · **Regels:** `docs/spelregels.md`

## Locaties
- **GitHub (privé):** https://github.com/pouiyhgfc/ltc-galerij, branch `main` (standaard)
- **Lokaal (voor Antigravity):** `C:\Users\Idrie\project\ltc-galerij`
- **Downloadlink (altijd de nieuwste):** https://github.com/pouiyhgfc/ltc-galerij/releases/latest/download/LTC-Galerij.apk
- **Ondertekenen:** de 4 GitHub-geheimen `LTC_STORE_B64`, `LTC_STORE_PASSWORD`, `LTC_KEY_ALIAS`, `LTC_KEY_PASSWORD`. De sleutel heeft Idries op 2 plekken bewaard.

## Rolverdeling
- **Claude:** het fundament, de index, de logica en de keuzes. Elke PR nakijken en mergen.
- **Gemini (Antigravity):** de schermtaken uit het plan.
- **Opus:** controle van de kaarten.
- **Idries:** testen en issues melden ("Fout" of "Wens").

## Stand
- 18 dec: ontwerp en plan goedgekeurd. De Aves-fork is opgeruimd (de oude releases `ltc-0.*` staan nog op GitHub, Idries verwijdert ze zelf).
- **Task 1 klaar:** de bouwstraat werkt (AGP 9.5.3, Kotlin 2.5.0, Gradle 9.9.4, Compose BOM 2025.12.00), release LTC Galerij 1.0.1.
- **Volgende: Task 2** (tabbalk, Gemini). Daarna Task 3 en 4 (Claude).
