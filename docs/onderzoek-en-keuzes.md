# Onderzoek en keuzes (31 december 2026)

Wat ging er fout of juist goed bij anderen, en wat doet LTC Bestanden ermee. Alleen dingen die zijn nagelezen in broncode of meldingen, of zelf gemeten.
Bron-afkortingen: XF = XFiles, TW = Twig, MF = Material Files, AM = Amaze, FO = Fossify, XP = X-plore, GAL = LTC Galerij, LAP = LTC-app.
XF, TW, MF, AM en FO zijn GPL: alleen lessen, geen code.

## 1. Wat fout ging en hoe wij het voorkomen
| Probleem | Bron | Onze keuze | Stand |
|---|---|---|---|
| Bestanden weg na knippen en plakken met "overslaan" of "overschrijven" | fork van MF #46, FO General-Discussion #1005, AM #4721 | Alles eerst plannen; bron pas weg na controle; oud bestand naar prullenbak | gebouwd en getest |
| Map in zichzelf kopiëren laat lege map achter | AM #4731 | Weigeren vóór de eerste stap | getest |
| Half bestand onder de echte naam na uitval | code van XF | Tijdelijk bestand, `fsync`, dan pas hernoemen | getest met 26 + 30 keer echt afschieten |
| Hele map vervangen bij "overschrijven" | code van XF | Samenvoegen per bestand | getest |
| Bestand opslaan over zichzelf wist het | MF #1664 | Zelfde bestand wordt herkend; alleen "beide bewaren" | getest |
| Verplaatst naar een map die niet in beeld was | XF #16, XDA over XP | Knop noemt altijd de doelmap | scherm |
| Kopiëren stopt met het scherm uit | meerdere HyperOS-gidsen | Achtergronddienst, uitleg in Instellingen, herstel na uitval | bewijs pas op Idries' telefoon |
| Lijst klopt niet na eigen actie | FO #554 | Na elke actie de geraakte mappen opnieuw lezen | scherm |
| Zoeken heel traag | FO #98 | Vier mappen tegelijk, resultaten meteen tonen | kern gebouwd |
| Lange namen afgekapt | FO #72, MF #1678 | Naam mag twee regels | scherm |
| Zip geeft bestand van 0 bytes | FO #87 | Controlegetal per bestand; pas zichtbaar als alles klopt | getest |
| Crash bij heel veel bestanden | FO #88 | Test met 10.000 bestanden | kern getest |
| Gedoe met rechten en meldingen | MF #1643, #1650 | Eén scherm voor toegang; melding-recht pas vragen bij de eerste lange opdracht | scherm |

## 2. Wat traag of onrustig maakt
| Les | Bron | Onze keuze |
|---|---|---|
| Android zet bij elk nieuw bestand een regel in MediaStore: 3000 kleine bestanden 41,8 s, zonder 6,4 s | gemeten door XF op OnePlus 7 Pro | `requestRawExternalStorageAccess`, en na afloop de geraakte paden in één keer laten scannen |
| Elke vraag over een bestand is een ritje naar een ander proces; een map steeds opnieuw lezen maakt het tot 100x trager | Syncthing #10945 (Android 17) | Eén vraag per bestand, vier tegelijk; alleen geraakte mappen opnieuw |
| Vraag aan de opslag tijdens het tekenen van een rij laat de app vastlopen | TW, lessen over de boom | Rijen krijgen alleen kant-en-klare gegevens |
| De eerste beelden van een scroll haperen: rijen pas gemaakt als ze in beeld komen | XF: 58 naar 6 trage beelden | Vaste sleutels, één soort rij, rijen vooraf klaar |
| Animatie bij openen en herstellen geeft gespring | XF, en Idries over GAL | Geen verschuif-animaties; direct op de juiste plek |
| Vegen tussen panelen tikt ook iets aan | TW | Standaard pager van Compose, die dat afvangt |
| USB-stick verschijnt niet: Android meldt het niet altijd | TW, gemeten | Elke 3 s kijken zolang de app in beeld is |
| Xiaomi past dikte van een variabel lettertype niet toe | GAL | Figtree als losse bestanden per dikte |

## 3. Wat goed werkte en wij overnemen
- Uit GAL: kleuren, letters, vier vaste knoppen, wissel zonder animatie, "Ongedaan maken" zonder bevestigingsvenster, testen op een Android in de cloud met schermbeelden.
- Uit XP en XF: boom die ter plekke openklapt, twee panelen waartussen je veegt, vakje rechts om te selecteren.
- Uit TW: prullenbak met gegevens naast het bestand, zodat hij ook na opnieuw installeren klopt.

## 4. Wat Idries stoort (uit zijn eigen apps)
Dunne letters; een sleepbalk aan de zijkant die per ongeluk beweegt (GAL, 29 dec); dingen die vanzelf verschijnen of verspringen; zoeken naar functies; twee keer moeten klikken voor één ding (LAP, 31 dec); wit met oranje in één icoon. Dus: geen sleepbalk, geen bevestiging bij iets wat terug te draaien is, elke knop op een vaste plek.

## 5. Wat we gebruiken
| Onderdeel | Keuze | Andere bekeken opties | Waarom |
|---|---|---|---|
| Taal en scherm | Kotlin 2.5.0, Compose BOM 2025.12.00, zoals GAL | Views | bewezen combinatie op zijn telefoon |
| Motor | eigen module `kern`, zonder Android | Room-logboek, WorkManager | te testen met een echt afgeschoten proces |
| Miniaturen | Coil 3.3.0 met coil-video | Glide, zelf maken | zit al in GAL |
| Zip | `java.util.zip` met eigen controles | zip4j, Commons Compress, libarchive | geen extra gewicht; wachtwoord, 7z en rar later |
| Navigatie | eigen tabwissel in één scherm | Navigation Compose | vier tabs en een paar vensters; scheelt een bibliotheek |
| Instellingen en favorieten | `SharedPreferences` | DataStore, Room | een handvol waarden |
| Achtergrond | voorgronddienst `dataSync` | WorkManager, `mediaProcessing` | past bij kopiëren; limiet 6 uur per dag |
| Echt niet-overschrijven in één stap | nu niet | `renameat2` | Android weigert dat op de telefoonopslag (FuseDaemon, `do_rename`). Alternatief zonder C++: de naam eerst bezetten met `createNewFile`; kan na uitval een leeg bestand achterlaten |

## 6. Skills en hulpmiddelen
Nuttig en gebruikt: `referenties-eerst`, `vergelijk-eerst`, `taken-verdelen`, `superpowers:test-driven-development`, `superpowers:systematic-debugging`, `superpowers:verification-before-completion`.
Later: `buitenstaander-test` (vóór delen met vrienden), `code-onderhoud` (na de gebruikstest), `design:accessibility-review` (contrast en tikvlakken).
Ontbreekt nog: een vaste werkwijze voor schermtests op een Android in de cloud (staat nu los in branches van GAL). Kandidaat voor een eigen skill als het hier werkt.
Ontbreekt in de werkomgeving: Android SDK (bouwen gaat via GitHub Actions), een eigen repo (kan Claude niet aanmaken), toegang tot zijn telefoon.

## 7. Gevonden door de controle-agent, nagespeeld en hersteld
Twee bronnen met dezelfde naam overschreven elkaar bij "overschrijven". Logboek ging dicht als de stick eruit was. Een gered tijdelijk bestand bleef onzichtbaar. Eén bestand op slot blokkeerde het hele herstel. Gelukte kopie werd niet gemeld aan andere apps als het vervolg mislukte. "Lege map" bij alleen verborgen bestanden. Map en inhoud allebei gekozen gaf dubbel werk. Tekens als `:` mogen op de telefoon ook niet. Elke logregel apart bewaren kostte onnodig tijd. Kijken in de prullenbak maakte op elke stick een map aan.
Gevonden door de proef op echte FAT: alleen hoofdletters wijzigen deed niets, zonder fout.
Bewust zo gelaten: verplaatste foto's krijgen in MediaStore een nieuw nummer, dus LTC Galerij bekijkt ze opnieuw voor het zoeken. Zonder de vlag is kopiëren van veel kleine bestanden een paar keer trager.

## 8. Niet bewezen
Stroomuitval en een losgetrokken stick; gedrag van HyperOS; snelheid op zijn toestel; of `fsync` op een map op een USB-stick werkt.
