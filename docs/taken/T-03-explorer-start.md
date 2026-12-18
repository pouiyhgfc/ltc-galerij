# T-03: Explorer als startscherm op Fotobibliotheek

**Fase:** 2 · **Bouwer:** Gemini (Jules/Antigravity) · **Branch:** `feat/T-03-explorer-start` · **PR naar:** `my-gallery`

## Doel
De app opent standaard op de mappenboom (**Explorer**) in `/storage/emulated/0/Pictures/Fotobibliotheek`. Bestaat die map niet, dan valt de Explorer zonder crash veilig terug op de root van de interne opslag. Terug navigeren naar de root blijft altijd mogelijk (via terugknop en kruimelpad), en een door de gebruiker zelf gekozen startmap (`homeCustomExplorerPath`) blijft werken.

## Bestanden
| Bestand | Wat te doen |
|---|---|
| `lib/custom/ltc_explorer.dart` | **nieuw**: constante `standaardPad` en crash-veilige functie `bepaalStartpad(...)` |
| `lib/model/settings/defaults.dart` | regel 39: standaard `homePage` van `HomePageSetting.collection` naar `HomePageSetting.explorer`, met `// CUSTOM: T-03` |
| `lib/widgets/explorer/page.dart` | regels 49–57 (`initState`) en regels 151–181 (`_updateContents`): startpad via `LtcExplorer.bepaalStartpad` en veilige foutafhandeling, met `// CUSTOM: T-03` |

## Precies

### Hoe Aves het nu doet (geverifieerd in de code)
- `HomePageSetting` staat in `plugins/aves_model/lib/src/settings/enums.dart` (regel 17) en bevat al `explorer`.
- `SettingsDefaults.homePage` in `lib/model/settings/defaults.dart` (regel 39) staat nu op `HomePageSetting.collection`.
- `NavigationSettings.homeNavItem` (`lib/model/settings/modules/navigation.dart`, regels 30–41) en `HomePage._getRedirectRoute` (`lib/widgets/home/home_page.dart`, regels 425 en 454–456) leiden bij `HomePageSetting.explorer` door naar `ExplorerPage(path: _initialExplorerPath ?? settings.homeCustomExplorerPath)`.
- In `ExplorerPage._ExplorerPageState.initState` (`lib/widgets/explorer/page.dart`, regels 49–57) controleert Aves nu alleen `androidFileUtils.getStorageVolume(path) != null` (een string-prefixcheck) en **niet** of de map echt bestaat. Als een map niet bestaat, roept `_updateContents()` (regel 159) `Directory(dirPath).list().listen(...)` aan zonder `onError`, wat een onafgevangen `PathNotFoundException` geeft.
- Terug navigeren naar de root werkt standaard al via `AvesPopScope` (`lib/widgets/explorer/page.dart`, regels 85–96: gaat bij elke terug-actie via `pContext.dirname(path)` omhoog tot `relativeDir.isEmpty`) en via het kruimelpad `ExplorerCrumbLine` (`lib/widgets/explorer/crumb_line.dart`, regels 24–42).

### 1. `lib/custom/ltc_explorer.dart` (nieuw, precies zo)
```dart
import 'dart:io';

/// LTC Galerij: standaard startpad voor de Explorer, met veilige terugval naar de root.
class LtcExplorer {
  static const standaardPad = '/storage/emulated/0/Pictures/Fotobibliotheek';

  static bool _bestaatMap(String pad) {
    try {
      return Directory(pad).existsSync();
    } catch (_) {
      return false;
    }
  }

  /// Kiest het startpad voor Explorer:
  /// 1. Expliciet gevraagd pad (bijv. homeCustomExplorerPath of intent), mits op bekend volume en bestaand.
  /// 2. Als geen pad is meegegeven: standaardPad, mits op bekend volume en bestaand.
  /// 3. Anders: veilige terugval naar primaireRoot.
  static String? bepaalStartpad({
    required String? gevraagdPad,
    required String? primaireRoot,
    required bool Function(String pad) heeftVolume,
  }) {
    if (gevraagdPad != null && heeftVolume(gevraagdPad) && _bestaatMap(gevraagdPad)) {
      return gevraagdPad;
    }
    if (gevraagdPad == null && heeftVolume(standaardPad) && _bestaatMap(standaardPad)) {
      return standaardPad;
    }
    return primaireRoot;
  }
}
```

### 2. `lib/model/settings/defaults.dart` (regel 39)
`static const homePage = HomePageSetting.collection;` wordt:
`static const homePage = HomePageSetting.explorer; // CUSTOM: T-03`

### 3. `lib/widgets/explorer/page.dart`
- Bovenaan (alfabetisch) toevoegen: `import 'package:aves/custom/ltc_explorer.dart';`
- In `initState`, vervang regels 49–57:
```dart
    // CUSTOM: T-03 — open op gekozen pad, anders Fotobibliotheek, met veilige terugval naar root
    final primaryVolume = _volumes.firstWhereOrNull((v) => v.isPrimary);
    final startPath = LtcExplorer.bepaalStartpad(
      gevraagdPad: widget.path,
      primaireRoot: primaryVolume?.path,
      heeftVolume: (pad) => androidFileUtils.getStorageVolume(pad) != null,
    );
    if (startPath != null) {
      _goToPath(startPath);
    }
```
  *(Let op: geen type op closure-parameter `(pad)` i.v.m. lintregel `avoid_types_on_closure_parameters: true` in `analysis_options.yaml`.)*
- In `_updateContents()` (regels 159–180): vang ontbrekende of onleesbare mappen veilig op zonder crash:
  - Controleer vóór `Directory(dirPath).list()` of `Directory(dirPath).existsSync()` `true` is (in een `try/catch`); zo niet, zet `_contentsNotifier.value = []; _contentsDirectoryNotifier.value = directory; return;`.
  - Voeg aan `.listen(...)` een `onError: (error) { _contentsNotifier.value = []; _contentsDirectoryNotifier.value = directory; }` toe, gemarkeerd met `// CUSTOM: T-03`.

## Niet doen
- `lib/widgets/home/home_page.dart`, `lib/model/settings/modules/navigation.dart`, `lib/widgets/explorer/crumb_line.dart` en `plugins/aves_model/` niet aanpassen.
- Geen mappen automatisch aanmaken op de telefoon (`Directory.create` is verboden).
- Geen nieuwe pakketten en niets wijzigen buiten de 3 bestanden in de tabel.

## Klaar als
- [ ] De PR-build ("Bouwen") is groen, inclusief `./flutterw analyze`
- [ ] De diff raakt alleen de 3 bestanden in de tabel
- [ ] Op de telefoon (bij nieuwe installatie, of via Instellingen → Navigatie → Startpagina → Verkenner): de app opent in `/storage/emulated/0/Pictures/Fotobibliotheek`
- [ ] Terugknop en kruimelpad laten je zonder problemen omhoog naar `Pictures` en naar de root (`/storage/emulated/0`)
- [ ] Als `/storage/emulated/0/Pictures/Fotobibliotheek` of een eerder gekozen startmap niet (meer) bestaat, valt de Explorer zonder crash terug op de root van de interne opslag
- [ ] Een zelf ingestelde startmap via het Explorer-menu ("Instellen als startpagina" → `homeCustomExplorerPath`) blijft werken
