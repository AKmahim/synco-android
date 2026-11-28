# Synco uses org.json and platform APIs only; no reflection-based serialization.

# ML Kit / Play services code scanner (Scan QR Code).
# ML Kit discovers its components by reflection (MlKitInitProvider -> ComponentDiscovery
# instantiates every *Registrar via its no-arg constructor). R8 full mode strips those
# constructors, ML Kit never initialises, and startScan() crashes with a NullPointerException.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keep class com.google.mlkit.**.*Registrar { <init>(); }
-keep class com.google.mlkit.common.internal.MlKitComponentDiscoveryService { *; }
