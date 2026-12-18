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
