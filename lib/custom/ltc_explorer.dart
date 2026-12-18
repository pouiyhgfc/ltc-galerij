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
