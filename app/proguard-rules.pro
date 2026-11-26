# PDFBox (reflection-heavy)
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.gemalto.jp2.**
-dontwarn org.apache.commons.compress.**
-dontwarn org.tukaani.xz.**
-dontwarn org.slf4j.impl.StaticLoggerBinder
-keep class com.github.junrar.** { *; }

# ML Kit and Play Services ship their own consumer rules - broad keeps here
# would stop R8 from shrinking them, so none are needed.

# kotlinx.serialization
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class com.toolbox.utilities.**$$serializer { *; }
-keepclassmembers class com.toolbox.utilities.** { *** Companion; }
-keepclasseswithmembers class com.toolbox.utilities.** { kotlinx.serialization.KSerializer serializer(...); }
