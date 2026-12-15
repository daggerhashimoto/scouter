# ML Kit discovers registrars by name from manifest metadata and calls their
# no-argument constructors reflectively. The library rule only keeps the class.
-keep class com.google.mlkit.** implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
}
