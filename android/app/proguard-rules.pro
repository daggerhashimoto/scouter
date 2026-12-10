# Scouter release (R8) rules.
#
# Library consumer rules already applied (see build/outputs/mapping/<variant>/configuration.txt):
#  - kotlinx-serialization-core: keeps Companion, serializer() and @Serializable annotations (R8 full mode).
#  - ktor-utils: atomic volatile fields, ServiceLoader engines.
#  - okhttp, coil-core: their own -dontwarn and keep rules.
#  - seeker-connect / mobile-wallet-adapter: no reflection (org.json + Binder), nothing needed.
# Manifest components (activities, PillService, ScouterAccessibilityService) are kept by AAPT2's
# generated rules; nothing here for them.

# Readable stack traces from the phone; retrace with build/outputs/mapping/<variant>/mapping.txt.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- kotlinx.serialization: defensive, package-wide for every DTO in the app ---
# Ktor's body<T>()/setBody() and serializer(KType) find a DTO's serializer at runtime through
# its `Companion` field and `Companion.serializer()`. The library rules cover this; these repeat it
# for trade.scouter.app.** so a new DTO (Spotted store, receipts, paper fills) can't be stripped.
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod
-keep,includedescriptorclasses class trade.scouter.app.**$$serializer { *; }
-keepclassmembers @kotlinx.serialization.Serializable class trade.scouter.app.** {
    static ** Companion;
    public static ** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class trade.scouter.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
