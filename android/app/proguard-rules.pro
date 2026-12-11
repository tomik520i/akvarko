# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class cz.opicebot.akvarko.**$$serializer { *; }
-keepclassmembers class cz.opicebot.akvarko.** { *** Companion; }
-keepclasseswithmembers class cz.opicebot.akvarko.** { kotlinx.serialization.KSerializer serializer(...); }
