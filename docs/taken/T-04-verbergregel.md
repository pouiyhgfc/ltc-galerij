# T-04: Verbergregel voor WhatsApp, LINE en Telegram

**Fase:** 2 · **Bouwer:** Gemini (Jules/Antigravity) (PR-review door Claude) · **Branch:** `feat/T-04-verbergregel` · **PR naar:** `my-gallery`

## Doel
Alle mappen waarvan een padsegment `WhatsApp`, `LINE` of `Telegram` is (hoofdletterongevoelig, inclusief varianten zoals `WhatsApp Images`, `com.whatsapp`, `LINE_MOVIE`, `Telegram Images`), worden overal in de app verborgen — **behalve** alles onder `/storage/emulated/0/Pictures/Fotobibliotheek/`, dat altijd zichtbaar blijft. Het gaat alleen om de weergave: bestanden blijven volledig onaangeroerd.

## Bestanden
| Bestand | Wat te doen |
|---|---|
| `lib/custom/ltc_verbergregel.dart` | **nieuw**: constante uitzondering voor Fotobibliotheek, pure padfunctie en `CollectionFilter`-singleton |
| `lib/model/source/collection_source.dart` | regel ~156 (`_getAppHiddenFilters`): één regel toevoegen (`LtcVerbergRegel.filter, // CUSTOM: T-04`) plus import |
| `test/custom/ltc_verbergregel_test.dart` | **nieuw**: unit-test voor de pure functie `LtcVerbergRegel.isVerborgenPad` (zonder Flutter-widgets) |

## Precies

### Waarom dit ene punt (`_getAppHiddenFilters`) alles dekt
In `lib/model/source/collection_source.dart` (regels 154–170) staat `_getAppHiddenFilters()`, dat `settings.hiddenFilters` en vergrendelde kluizen (`vaults`) samenvoegt. Het wordt aangeroepen door zowel `_applyHiddenFilters()` (regel 162 → `visibleEntries`, `sortedEntriesByDate`, en `addDirectories` in `addEntries()` op regel 225) als `_applyTrashFilter()` (regel 168 → `trashedEntries` op regel 135).

Daardoor dekt één aanroep op deze ene plek alle 7 onderdelen van de app:
1. **Collectie:** `CollectionLens._applyFilters()` (`lib/model/source/collection_lens.dart`, regel 194) leest `source.visibleEntries` (en `source.trashedEntries` voor de prullenbak).
2. **Albums:** `AlbumMixin.updateDirectories()` (`lib/model/source/album.dart`, regel 73) en `CollectionSource.addEntries()` (`collection_source.dart`, regel 225) bouwen `source.rawAlbums` op uit `visibleEntries` en `_applyHiddenFilters(entries)`.
3. **Explorer:** `ExplorerPage._updateContents()` (`lib/widgets/explorer/page.dart`, regels 158–166) toont uitsluitend mappen die in `source.rawAlbums` staan of daar een bovenliggende map van zijn. Verborgen mappen komen niet in `rawAlbums` en verdwijnen dus ook uit de Explorer.
4. **Kaart:** `MapPage` gebruikt een `CollectionLens` (`lib/widgets/home/home_page.dart`, regel 441; `entry_set_action_delegate.dart`) en `LocationMixin` (`lib/model/source/location/location.dart`, regels 145 en 222) leest `visibleEntries`.
5. **Zoeken:** `CollectionSearchDelegate` (`lib/widgets/search/collection_search_delegate.dart`, regels 243–300) bouwt suggesties op uit `source.rawAlbums`, `sortedCountries`, `sortedStates`, `sortedPlaces` en `sortedTags` (allemaal afgeleid van `visibleEntries`) en opent resultaten via `CollectionLens`.
6. **Statistieken:** `StatsPage` (`lib/widgets/stats/stats_page.dart`, regel 60) rekent met `entries` uit de actieve `CollectionLens` (`visibleEntries`).
7. **Tellingen:** `AlbumMixin._computeStoredAlbumSummaries()` (`album.dart`, regel 174), `CollectionSource.computeFilterSummary()` (`collection_source.dart`, regel 585) en de tellers in het zijmenu (`lib/widgets/navigation/drawer/app_drawer.dart`, regels 376–390) gebruiken uitsluitend `sortedEntriesByDate`, `visibleEntries` en `rawAlbums`.

Doordat `LtcVerbergRegel.filter` **niet** in `settings.hiddenFilters` zit, wordt de regel niet in `SharedPreferences` opgeslagen en hoeven `CollectionFilter.fromJson` (`lib/model/filters/filters.dart`) en `HiddenItemsPage` niet aangepast te worden.

### 1. `lib/custom/ltc_verbergregel.dart` (nieuw, precies zo)
```dart
import 'package:aves/model/entry/entry.dart';
import 'package:aves/model/filters/filters.dart';

/// LTC Galerij: verbergt mappen van WhatsApp, LINE en Telegram buiten Fotobibliotheek.
/// Alleen weergavefilter — bestanden blijven onaangeroerd.
class LtcVerbergRegel {
  /// Alles onder deze map blijft altijd zichtbaar, ook als een submap WhatsApp, LINE of Telegram heet.
  static const uitzonderingPrefix = '/storage/emulated/0/Pictures/Fotobibliotheek';
  static final _uitzonderingLower = uitzonderingPrefix.toLowerCase();

  // whatsapp en telegram als eigen woordstart/segment; line strikt begrensd zodat Skyline/Online zichtbaar blijven.
  static final _segmentPatroon = RegExp(
    r'(^|[^a-z0-9])(whatsapp|telegram)|(^|[^a-z0-9])line([^a-z0-9]|$)',
    caseSensitive: false,
  );

  static bool isVerborgen(AvesEntry entry) => isVerborgenPad(entry.directory);

  static bool isVerborgenPad(String? directory) {
    if (directory == null || directory.isEmpty) return false;
    final genormaliseerd = directory.toLowerCase();
    if (genormaliseerd == _uitzonderingLower || genormaliseerd.startsWith('$_uitzonderingLower/')) {
      return false;
    }
    return directory.split('/').any(_segmentPatroon.hasMatch);
  }

  static const CollectionFilter filter = _LtcVerbergFilter._private();
}

class _LtcVerbergFilter extends DummyCollectionFilter {
  const new _private() : super(reversed: false);

  @override
  List<Object?> get props => const [];

  @override
  EntryPredicate get positiveTest => LtcVerbergRegel.isVerborgen;
}
```
*(Opmerking: `const new _private() : super(reversed: false);` volgt de Dart 3.14 primary-constructor lintregel `unnecessary_type_name_in_constructor: true` uit `analysis_options.yaml`, net als `TrashFilter` in `lib/model/filters/trash.dart` regel 17.)*

### 2. `lib/model/source/collection_source.dart`
- Bovenaan (alfabetisch) toevoegen: `import 'package:aves/custom/ltc_verbergregel.dart';`
- In `_getAppHiddenFilters()` (regels 154–157):
```dart
  Set<CollectionFilter> _getAppHiddenFilters() => {
    ...settings.hiddenFilters,
    ...vaults.vaultDirectories.where(vaults.isLocked).map((v) => StoredAlbumFilter(v, null)),
    LtcVerbergRegel.filter, // CUSTOM: T-04
  };
```

### 3. `test/custom/ltc_verbergregel_test.dart` (nieuw, pure unit-test zonder widgets)
```dart
import 'package:aves/custom/ltc_verbergregel.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('LtcVerbergRegel.isVerborgenPad', () {
    test('verbergt WhatsApp-, LINE- en Telegram-mappen buiten Fotobibliotheek', () {
      const verborgenPaden = [
        '/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images',
        '/storage/emulated/0/Pictures/WhatsApp Images',
        '/storage/emulated/0/Pictures/whatsapp',
        '/storage/emulated/0/DCIM/LINE',
        '/storage/emulated/0/Pictures/LINE_MOVIE',
        '/storage/emulated/0/Android/media/jp.naver.line.android/files',
        '/storage/emulated/0/Pictures/Telegram',
        '/storage/emulated/0/Pictures/Telegram Images',
        '/storage/emulated/0/Android/media/org.telegram.messenger/Telegram/Telegram Video',
        '/storage/emulated/0/Pictures/FotobibliotheekBackup/WhatsApp',
      ];
      for (final pad in verborgenPaden) {
        expect(LtcVerbergRegel.isVerborgenPad(pad), isTrue, reason: 'Moet verborgen zijn: $pad');
      }
    });

    test('houdt Fotobibliotheek en overige mappen (incl. Skyline/Online) zichtbaar', () {
      const zichtbarePaden = [
        null,
        '',
        '/storage/emulated/0/DCIM/Camera',
        '/storage/emulated/0/Pictures/Skyline',
        '/storage/emulated/0/Pictures/Online',
        '/storage/emulated/0/Pictures/Coastline',
        '/storage/emulated/0/Pictures/Fotobibliotheek',
        '/storage/emulated/0/Pictures/Fotobibliotheek/2026/WhatsApp',
        '/storage/emulated/0/Pictures/Fotobibliotheek/2026/Maleisie/Gedeeld via WhatsApp',
        '/storage/emulated/0/Pictures/Fotobibliotheek/2026/LINE',
        '/storage/emulated/0/Pictures/Fotobibliotheek/2026/Telegram',
        '/storage/emulated/0/pictures/fotobibliotheek/2026/WhatsApp',
      ];
      for (final pad in zichtbarePaden) {
        expect(LtcVerbergRegel.isVerborgenPad(pad), isFalse, reason: 'Moet zichtbaar blijven: $pad');
      }
    });
  });
}
```

## Niet doen
- Geen bestanden wissen, verplaatsen, hernoemen of metadata in bestanden aanpassen.
- `settings.hiddenFilters`, `lib/model/filters/filters.dart` en `HiddenItemsPage` niet aanpassen.
- Geen Flutter-widgettests schrijven in `test/custom/ltc_verbergregel_test.dart`.
- Geen nieuwe pakketten en niets wijzigen buiten de 3 bestanden in de tabel.

## Klaar als
- [ ] De PR-build ("Bouwen") is groen, inclusief `./flutterw analyze`
- [ ] `./flutterw test test/custom/ltc_verbergregel_test.dart` slaagt (of lokaal gedraaid / gecontroleerd op alle testgevallen)
- [ ] De diff raakt alleen de 3 bestanden in de tabel
- [ ] Verborgen paden verdwijnen uit Collectie, Albums, Explorer, Kaart, Zoeken, Statistieken en tellingen:
  - `/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images`
  - `/storage/emulated/0/Pictures/WhatsApp Images`
  - `/storage/emulated/0/DCIM/LINE`
  - `/storage/emulated/0/Pictures/Telegram`
- [ ] Zichtbare paden blijven overal zichtbaar:
  - `/storage/emulated/0/DCIM/Camera`
  - `/storage/emulated/0/Pictures/Skyline`
  - `/storage/emulated/0/Pictures/Online`
  - `/storage/emulated/0/Pictures/Fotobibliotheek/2026/WhatsApp`
  - `/storage/emulated/0/Pictures/Fotobibliotheek/2026/<trip>/Gedeeld via WhatsApp`
- [ ] Bestanden op de telefoon blijven volledig onaangeroerd
