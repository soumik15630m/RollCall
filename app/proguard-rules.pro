# ---- kotlinx.serialization ----
# Keep the generated serializers and the serializer() accessors R8 would otherwise strip.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}
# App models (backup DTOs, etc.) are (de)serialized reflectively by name.
-keep,includedescriptorclasses class com.rollcall.app.**$$serializer { *; }
-keepclassmembers class com.rollcall.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.rollcall.app.** { *; }

# ---- Kotlin metadata used by reflection-based libraries ----
-keepclassmembers class kotlin.Metadata { *; }

# Room, Hilt, Glance, and Navigation ship their own consumer R8 rules, so no manual keeps
# are needed for them. Manifest-declared components (Activity, widgets, services, receivers)
# are kept automatically by AGP.

# ---- osmdroid (map picker) ----
# Keep osmdroid classes/resources; its tile provider and default marker icon are resolved at
# runtime, so resource shrinking must not drop them.
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
