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
