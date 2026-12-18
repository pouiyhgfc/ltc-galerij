# Prompts voor Gemini (Jules / Antigravity)

Kopieer per taak het blok hieronder en plak het als opdracht in Jules of Antigravity.

---

## T-01: Thema zwart met zacht oranje

```text
Lees eerst AGENTS.md, docs/spelregels.md en docs/taken/T-01-thema.md.

Voer docs/taken/T-01-thema.md precies uit:
- Eerst: `git checkout my-gallery && git pull`. Werk daarna op een nieuwe branch `feat/T-01-thema` vanaf `my-gallery`.
- Raak alleen de 4 bestanden uit de tabel op de taakkaart aan; geen formatteren buiten je taak, geen nieuwe pakketten, geen bestandsacties op media.
- Controleer indien mogelijk met `./flutterw analyze` (anders controleert de PR-build).
- Commit in het Nederlands (`T-01: ...`) en push de branch naar origin. Een PR openen hoeft niet, dat doet Claude.

Sluit je antwoord af met een terugmelding van maximaal 10 regels: wat er gedaan is, welke bestanden zijn aangepast/aangemaakt en eventuele twijfels (plak geen code terug).
```

---

## T-02: Eigen icoon en naam in de app

```text
Lees eerst AGENTS.md, docs/spelregels.md en docs/taken/T-02-icoon-naam.md.

Voer docs/taken/T-02-icoon-naam.md precies uit:
- Eerst: `git checkout my-gallery && git pull`. Werk daarna op een nieuwe branch `feat/T-02-icoon-naam` vanaf `my-gallery`.
- Raak alleen de 6 bestanden uit de tabel op de taakkaart aan (vergeet `android/app/src/libre/res/values-nl/strings.xml` niet); raak `src/main/res`, `ic_launcher_splash.xml` en `AvesLogo` niet aan; geen nieuwe pakketten.
- Controleer indien mogelijk met `./flutterw analyze` (anders controleert de PR-build).
- Commit in het Nederlands (`T-02: ...`) en push de branch naar origin. Een PR openen hoeft niet, dat doet Claude.

Sluit je antwoord af met een terugmelding van maximaal 10 regels: wat er gedaan is, welke bestanden zijn aangepast/aangemaakt en eventuele twijfels (plak geen code terug).
```

---

## T-03: Explorer als startscherm op Fotobibliotheek

```text
Lees eerst AGENTS.md, docs/spelregels.md en docs/taken/T-03-explorer-start.md.

Voer docs/taken/T-03-explorer-start.md precies uit:
- Eerst: `git checkout my-gallery && git pull`. Werk daarna op een nieuwe branch `feat/T-03-explorer-start` vanaf `my-gallery`.
- Raak alleen de 3 bestanden uit de tabel op de taakkaart aan; maak zelf geen mappen op schijf aan; gebruik `// CUSTOM: T-03` bij elke wijziging in Aves-bestanden; geen nieuwe pakketten.
- Controleer indien mogelijk met `./flutterw analyze` (anders controleert de PR-build).
- Commit in het Nederlands (`T-03: ...`) en push de branch naar origin. Een PR openen hoeft niet, dat doet Claude.

Sluit je antwoord af met een terugmelding van maximaal 10 regels: wat er gedaan is, welke bestanden zijn aangepast/aangemaakt en eventuele twijfels (plak geen code terug).
```

---

## T-04: Verbergregel voor WhatsApp, LINE en Telegram

```text
Lees eerst AGENTS.md, docs/spelregels.md en docs/taken/T-04-verbergregel.md.

Voer docs/taken/T-04-verbergregel.md precies uit:
- Eerst: `git checkout my-gallery && git pull`. Werk daarna op een nieuwe branch `feat/T-04-verbergregel` vanaf `my-gallery`.
- Raak alleen de 3 bestanden uit de tabel op de taakkaart aan (`lib/custom/ltc_verbergregel.dart`, `lib/model/source/collection_source.dart`, `test/custom/ltc_verbergregel_test.dart`); gebruik `// CUSTOM: T-04` bij de wijziging in `collection_source.dart`; geen bestandsacties, geen wijzigingen aan metadata, geen nieuwe pakketten.
- Controleer indien mogelijk met `./flutterw analyze` en `./flutterw test test/custom/ltc_verbergregel_test.dart` (anders controleert de PR-build het analyseren/bouwen).
- Commit in het Nederlands (`T-04: ...`) en push de branch naar origin. Een PR openen hoeft niet, dat doet Claude.

Sluit je antwoord af met een terugmelding van maximaal 10 regels: wat er gedaan is, welke bestanden zijn aangepast/aangemaakt en eventuele twijfels (plak geen code terug).
```
