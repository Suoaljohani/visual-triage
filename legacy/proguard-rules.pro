# kotlinx.serialization ships its own consumer rules; keep the legacy record model readable for JSON.
-keep class lab.vtriage.legacy.Snap { *; }
-keepattributes *Annotation*, InnerClasses
