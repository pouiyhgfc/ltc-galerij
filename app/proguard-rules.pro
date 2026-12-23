# Kleiner en sneller maken mag, namen veranderen niet: dan blijven foutmeldingen leesbaar.
-dontobfuscate

# Deze worden vanuit C++ of via hun naam aangeroepen
-keep class org.maplibre.** { *; }
-keep class com.github.luben.zstd.** { *; }
-keep class ai.onnxruntime.** { *; }
# Tijdzones: leest een ingepakt bestand met gegenereerde klassen
-keep class net.iakovlev.timeshape.** { *; }
-keep class com.esri.core.** { *; }

# Onderdelen van die bibliotheken die op Android niet bestaan en niet gebruikt worden
-dontwarn com.fasterxml.jackson.**
-dontwarn org.codehaus.jackson.**
-dontwarn org.json.**
-dontwarn org.apache.**
-dontwarn org.slf4j.**
-dontwarn org.osgi.**
-dontwarn java.awt.**
-dontwarn javax.**
-dontwarn aQute.bnd.**
-dontwarn edu.umd.cs.findbugs.**
-dontwarn com.google.errorprone.**
