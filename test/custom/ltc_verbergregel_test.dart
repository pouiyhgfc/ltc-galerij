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
