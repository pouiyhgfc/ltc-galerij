# T-01: Thema zwart met zacht oranje

**Fase:** 1 · **Bouwer:** Gemini (Jules/Antigravity) · **Branch:** `feat/T-01-thema` · **PR naar:** `my-gallery`

## Doel
De app is standaard **zwart**, met **zacht oranje** als accent (knoppen, selectie, schakelaars). De vlakken zijn neutraal donkergrijs, zonder oranje of blauwe zweem. De gekleurde labels (albums, tags) zijn **gedempt**, niet fel neon.

## Bestanden
| Bestand | Wat te doen |
|---|---|
| `lib/custom/ltc_kleuren.dart` | **nieuw** (zie hieronder) |
| `lib/theme/colors.dart` | `defaultAccent` (regel 57) en `_NeonOnDark` (regel 182; `fromHue` op regel 187, `fromBrandColor` op regel 190) laten verwijzen naar `LtcKleuren` |
| `lib/theme/themes.dart` | in `blackTheme` (regels 286–291, `copyWith` op regels 287–289) de vlakken neutraal maken |
| `lib/model/settings/defaults.dart` | standaard `themeBrightness` → `black` (regel 29) |

## Precies

### 1. `lib/custom/ltc_kleuren.dart` (nieuw, precies zo)
```dart
import 'package:flutter/painting.dart';

/// LTC Galerij: eigen kleuren. Zwart met zacht oranje, rustige neutrale vlakken.
class LtcKleuren {
  static const accent = Color(0xFFE8925A); // zacht oranje

  // neutrale vlakken (zwart thema), van donker naar licht
  static const vlak0 = Color(0xFF000000);
  static const vlak1 = Color(0xFF0B0B0C);
  static const vlak2 = Color(0xFF121214);
  static const vlak3 = Color(0xFF1A1A1D);
  static const vlak4 = Color(0xFF222226);
  static const lijn = Color(0xFF2C2C30);
  static const neutraal = Color(0xFF8A8A8F);

  /// gedempte kleur voor labels (in plaats van fel neon)
  static Color zachtVanTint(double hue) => HSLColor.fromAHSL(1.0, hue, .35, .65).toColor();

  /// merkkleuren (bijv. app-iconen) half naar neutraal trekken
  static Color? zachtVanMerk(Color? kleur) => kleur == null ? null : Color.lerp(kleur, neutraal, .5);
}
```

### 2. `lib/theme/colors.dart`
- Bovenaan (alfabetisch, regel 1): `import 'package:aves/custom/ltc_kleuren.dart';`
- In `AvesColorsData` (regel 57): `static const defaultAccent = Colors.indigoAccent;` wordt
  `static const defaultAccent = LtcKleuren.accent; // CUSTOM: T-01`
- In `class _NeonOnDark` (regel 182):
  - Regel 187: `Color fromHue(double hue) => LtcKleuren.zachtVanTint(hue); // CUSTOM: T-01`
  - Regel 190: `Color? fromBrandColor(Color? color) => LtcKleuren.zachtVanMerk(color); // CUSTOM: T-01`
- `_PastelOnLight` en `_Monochrome*` blijven zoals ze zijn.

### 3. `lib/theme/themes.dart`, `blackTheme`
- Bovenaan (alfabetisch, regel 1): `import 'package:aves/custom/ltc_kleuren.dart';`
- Vervang in `blackTheme` (regels 287–289) `final colors = _darkColorScheme(accentColor).copyWith(surface: Colors.black,);` door:
```dart
    // CUSTOM: T-01 — neutrale vlakken zonder kleurzweem
    final colors = _darkColorScheme(accentColor).copyWith(
      surface: LtcKleuren.vlak0,
      surfaceContainerLowest: LtcKleuren.vlak0,
      surfaceContainerLow: LtcKleuren.vlak1,
      surfaceContainer: LtcKleuren.vlak2,
      surfaceContainerHigh: LtcKleuren.vlak3,
      surfaceContainerHighest: LtcKleuren.vlak4,
      surfaceTint: LtcKleuren.neutraal,
      outlineVariant: LtcKleuren.lijn,
    );
```
(`_isDarkTheme` op regel 25 blijft kloppen omdat `LtcKleuren.vlak0 == Colors.black`.) `lightTheme` en `darkTheme` blijven ongewijzigd.

### 4. `lib/model/settings/defaults.dart`
- Regel 29: `static const themeBrightness = AvesThemeBrightness.system;` wordt
  `static const themeBrightness = AvesThemeBrightness.black; // CUSTOM: T-01`
- (`themeColorMode` op regel 30 is al `polychrome` en `enableDynamicColor` op regel 31 is al `false`.)

## Niet doen
- Niets aan de licht-thema's, aan layouts of aan andere bestanden.
- Geen nieuwe pakketten.
- Geen andere kleuren dan die in `LtcKleuren`.

## Klaar als
- [ ] De PR-build ("Bouwen") is groen, inclusief `flutter analyze`
- [ ] De diff raakt alleen de 4 bestanden hierboven
- [ ] Op de telefoon (na Instellingen → Weergave → Thema = **Zwart**, als die al op iets anders stond): zwarte achtergrond, oranje accent, grijze vlakken zonder zweem, rustige labelkleuren
