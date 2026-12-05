# Kotlin serialization discovers serializers through generated code.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

# Tink references this optional Error Prone static-analysis annotation.
# Match the narrow rule documented by Tink: https://github.com/tink-crypto/tink-java/issues/7
-dontwarn com.google.errorprone.annotations.Immutable

