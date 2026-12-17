# PLAN — LTC Galerij

Een eigen galerij voor **alleen mijn telefoon** (Redmi Note 15 Pro 5G). Gebouwd als fork van Aves v1.15.14. Hij hoeft niet groot te zijn, wel goed werken.
**Alles gebeurt via GitHub. Mijn laptop is niet nodig.**

## 1. Hoe we werken (de werkstroom)

```
Taakkaart (docs/taken/) ──> bouwer (Claude, Jules of Antigravity) ──> branch + PR
        ▲                                                          │
        │                                              GitHub Actions bouwt de APK
   Claude schrijft de kaart                                        │
   en controleert de PR  <── groen? ── merge naar my-gallery ──> Release "LTC Galerij 0.N"
                                                                   │
                                          Idries installeert de APK op de telefoon en test
                                          (wens of fout melden = GitHub-issue)
```

- **Bouwen gebeurt in de cloud:** GitHub Actions bouwt bij elke push een ondertekende APK (`libre`, arm64).
  - Push naar `my-gallery`: er komt een **Release** met de APK. Die download je op je telefoon vanaf GitHub (in de browser ingelogd).
  - Push van een PR: alleen een controle of het bouwt, geen release. Dat spaart bouwminuten.
- **Testen:** alleen jij, op je telefoon. Meld wat je ziet als GitHub-issue (dat kan vanaf je telefoon), met een screenshot, label `fout` of `wens`.
- **Versies:** elke release heet `LTC Galerij 0.N` en is altijd een update van de vorige. Je data blijft bewaard, omdat elke versie met dezelfde sleutel wordt ondertekend.

## 2. Wie doet wat (tokens sparen)
| Wie | Doet | Doet niet |
|---|---|---|
| **Claude** | Plan en ontwerp. De bouwstraat (CI). Code verkennen en **taakkaarten** schrijven met exacte bestanden, regels en controle. Alles met **datums, tijdzones en bestandsacties**. Elke PR nalezen en mergen. Upstream-updates. | Eenvoudig, goed omschreven uitvoerwerk |
| **Gemini via Jules** (werkt rechtstreeks op GitHub, geen laptop nodig) **of Antigravity** (op de laptop) | Taakkaarten uitvoeren: thema, kleuren, teksten, iconen, menu en layout, instellingen, docs | Code die bestanden wist, verplaatst of metadata schrijft. Nieuwe pakketten toevoegen zonder akkoord |
| **Idries** | Eenmalig de sleutel instellen (fase 0). APK's installeren en testen. Issues maken. Keuzes maken | |

Hoe een taak loopt:
1. Claude schrijft `docs/taken/T-xx.md`.
2. Jij geeft die aan Jules of Antigravity: "Voer docs/taken/T-xx.md uit".
3. De bouwer maakt een PR.
4. Claude kijkt alleen naar de diff en de uitslag van de build.
5. Merge, en de APK komt vanzelf.

## 3. Structuur in de repo
| Pad | Wat |
|---|---|
| `OVERDRACHT.md` | De huidige stand en de volgende stap, voor elke nieuwe sessie |
| `docs/PLAN.md` | Dit plan |
| `docs/spelregels.md` | Vaste regels voor elke bouwer (Claude, Jules, Antigravity) |
| `docs/taken/` | De taakkaarten (`T-01.md` …) plus `_sjabloon.md` |
| `docs/onderzoek/` | De onderzoeksrapporten |
| `lib/custom/` | **Onze Dart-code** (thema, verbergregel, kaart enz.) |
| `android/app/src/main/kotlin/deckers/thibault/aves/custom/` | **Onze Kotlin-code** (video-tijden) |
| `.github/workflows/ltc-build.yml` | De bouwstraat |

In de originele Aves-bestanden alleen kleine haakjes (een import en een aanroep), gemarkeerd met `// CUSTOM:`. Zo kunnen we Aves-updates blijven mergen.

## 4. Fasering
| Fase | Wat | Wie | Klaar wanneer | Wanneer |
|---|---|---|---|---|
| **0. Bouwstraat** | De workflow `ltc-build.yml` (bouwen, ondertekenen, release, foutmelding). Ondertekenen met eigen sleutel. Eigen app-ID (`…aves.ltc`) en de naam **LTC Galerij**, zodat hij naast Aves kan staan. De overbodige Aves-workflows en Dependabot uit. | Claude. **Idries:** 4 geheimen in GitHub zetten (10 min) | Versie 0.1 staat op je telefoon, naast de gewone Aves | 18–20 dec |
| **1. Eigen look** | Thema zwart met zacht oranje en rustige kleuren, overal in de app. Eigen icoon | Claude: kaart T-01. Gemini: bouwen | De kleuren kloppen op alle schermen | 20–22 dec |
| **2. Mappen eerst** | Explorer als startscherm op `Pictures/Fotobibliotheek`. Eén regel die `*/WhatsApp/*`, `*/LINE/*` en `*/Telegram/*` verbergt | Claude: kaarten T-02 en T-03. Gemini: T-02. Claude: T-03 | **Mijlpaal 1:** dagelijks bruikbaar | 22–24 dec |
| *Reis* | De app elke dag gebruiken. Wensen en fouten als issue melden vanaf je telefoon. Een paar video's maken in Maleisië (UTC+8) en Thailand (UTC+7) | Idries | Er staat een lijst met issues | 26 dec – half jan |
| **3. Opruimen** | Menu en layout naar je wensen: items verbergen en volgorde aanpassen, niets slopen | Claude: kaarten uit de issues. Gemini: bouwen | Het menu bevat alleen wat je gebruikt | 2e helft jan |
| **4. Juiste tijden** | Video's (UTC) offline via GPS omrekenen naar de lokale tijd. Alleen de weergave en sortering, **de bestanden zelf blijven onaangeroerd** | Claude (regel van Idries: tijdzones doet Claude). Idries: screenshots van het infopaneel van 3–5 video's | Reisvideo's staan op de juiste tijd naast de foto's | eind jan |
| **5. Snelle kaart** | Een kaart die snel is, alle foto's met een locatie toont en offline werkt. Eerst onderzoek (de prompt ligt klaar, draaien in februari) | Claude: ontwerp en clustering. Gemini: deeltaken | Snel, compleet en werkt in vliegtuigmodus | feb – mrt |
| **6. Onderhoud** | Eens per paar maanden een Aves-update mergen | Claude | | doorlopend |

Geschrapt om het simpel te houden: de systeemprullenbak (de prullenbak van Aves is goed genoeg).

## 5. Wat Idries eenmalig moet doen (fase 0)
1. Claude maakt de ondertekeningssleutel en stuurt een bestand met 4 waarden.
2. Op GitHub: repo → **Settings → Secrets and variables → Actions → New repository secret**. Vier keer: `LTC_STORE_B64`, `LTC_STORE_PASSWORD`, `LTC_KEY_ALIAS`, `LTC_KEY_PASSWORD`.
3. Bewaar het bestand met de sleutel op 2 veilige plekken. Zonder die sleutel kun je geen updates meer installeren zonder dataverlies.
4. Telefoon: in de browser inloggen op GitHub, en "Onbekende apps installeren" toestaan voor de browser.

## 6. Grenzen
- Ik (Claude) kan de logs van GitHub Actions niet openen. Ik zie wel of een build gelukt is (via de checks). Bij een fout zet de workflow de laatste regels van het log in een issue, en dat kan ik lezen.
- Ik zie je telefoon niet. Wat je ziet, stuur je als screenshot (in de chat of in een issue).
