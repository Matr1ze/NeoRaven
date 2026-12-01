# Java 8 VIA runtime

`via-protocol-java8-26.3.jar` is assembled from these pinned, JVM-downgraded
upstream components:

- ViaVersion common 5.12.3
- ViaBackwards common 5.12.3
- ViaRewind common 4.2.0
- ViaLegacy 3.1.0
- ViaAprilFools common 4.2.4
- JVMDowngrader Java API 2.0.1, downgraded-8 classifier
- ViaLegacy's required SeedFinding libraries: mc_biome 1.171.1,
  mc_noise 1.171.1, mc_seed 1.171.2, mc_math 1.171.0, mc_core 1.210.0

It contains no Boop application classes, Minecraft, Netty, ASM, Guava or Gson
host copies. All included classes target class-file version 52 or earlier.
Service descriptors are merged; the mapping resources and upstream notices
are retained. The adjacent JSON records input and output SHA-256 digests.

Rebuild with a Java 8+ compiler and the pinned downgraded inputs in your local
Gradle cache:

```powershell
python tools/build_via_runtime.py --javac path/to/javac
```

`--input-dir` can point at a directory containing the eleven pinned input jar
filenames. `--cache` changes the Gradle cache location; its Netty 4.0.23.Final
and Guava 17.0 artifacts are used only while compiling the source override.

The native Java 8 `LongArrayType` implementation is compiled from
`src/main/java/com/viaversion/viaversion/api/type/types/LongArrayType.java` and
replaces the upstream class in this runtime. It avoids the unsupported Java 9
byte-buffer VarHandle factory. The same source is built into the mod, and the
Gradle embed step excludes the duplicate library entry.

The older `via-protocol-java8.jar` and `ViaPacketFix-viaforge189.jar` are kept
as original project files; the build embeds only the new 26.3 runtime.
