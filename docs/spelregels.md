# Spelregels voor elke bouwer (Claude, Jules, Antigravity)

1. **Lees eerst** `OVERDRACHT.md`, `docs/PLAN.md` en je taakkaart. Doe **alleen** wat op de kaart staat.
2. **Branch:** `feat/T-xx-korte-naam`, gemaakt vanaf `my-gallery`. Nooit direct op `my-gallery` of `develop` pushen. Lever een PR aan naar `my-gallery`.
3. **Eigen code** in `lib/custom/` (Dart) of `android/app/src/main/kotlin/deckers/thibault/aves/custom/` (Kotlin). In originele Aves-bestanden maximaal een paar regels, met `// CUSTOM: T-xx` erbij.
4. **Verboden zonder akkoord van Claude of Idries:**
   - code aanpassen die bestanden wist, verplaatst, hernoemt of metadata in bestanden schrijft;
   - pakketten toevoegen of bijwerken (`pubspec.yaml`, Gradle);
   - de Flutter-versie of `.flutter` veranderen;
   - workflows aanpassen;
   - `android/key.properties`, sleutels of wachtwoorden in de repo zetten.
5. **Geen gok-API's:** zoek in de echte code op hoe Aves iets doet (bestand en functie) voordat je iets schrijft.
6. **Klein houden:** één taak is één PR. Geen formatteren of opruimen buiten je taak.
7. **Controle:** `./flutterw analyze` zonder nieuwe fouten (als je lokaal kunt draaien). Anders controleert de PR-build het. De PR-build draait ook alle tests in `test/custom/`. Pure logica in `lib/custom/` krijgt daar een unit-test.
8. **Commit en PR in het Nederlands:** `T-xx: wat er veranderd is`. Zet in de PR-tekst de checklist van de kaart met afvinkvakjes.
9. **Terugmelding** (maximaal 10 regels): wat er gedaan is, welke bestanden, twijfels. Geen code terugplakken.
