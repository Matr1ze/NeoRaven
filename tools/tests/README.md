# NeoRaven VIA 26.3 checks

The Java checks in this directory were imported from the current Boop VIA
subsystem and repackaged to `xyz.daikirai.via.modern`. They are standalone
offline programs, not JUnit tests and not part of Gradle's source sets.
Run the relevant check individually with compiled NeoRaven main classes,
`src/main/resources`, `libs/via-protocol-java8-26.3.jar` and the mapped Forge
1.8.9 dependency classpath. Do not add a Boop application jar or another Via
runtime: that would mask missing classes in the port.

`ViaLongArrayJava8Check` is in the default package. Other checks generally use
`xyz.daikirai.via.modern`. Read each `main` for its input arguments; protocol
checks generally take a fresh configuration directory, and source/resource
checks may additionally take the NeoRaven repository root.

Useful groups:

- Runtime initialization: `ViaLongArrayJava8Check`,
  `ViaPackagedBootstrapCheck`, `ViaBootstrapMappingCheck`.
- Protocol and inventory: `ViaPearlCooldownCheck`,
  `ViaInventoryProtocolCheck`, `ViaOffhandCheck`,
  `ViaSmithingProtocolCheck`, `ViaSignUpdateProtocolCheck`.
- Visual assets: `ViaModernParticleAtlasCheck`, `ViaModernSoundCheck`,
  `ViaModernRenderCatalogCheck`, `ViaSpyglassVisualCheck`.
- Movement: `ViaMovementOrderCheck`, `ViaMovementPhysicsCheck`,
  `ViaFluidMovementCheck`, `ViaSwimmingStateCheck`, `ViaElytraCheck`.

`run_via_packaged_bootstrap.ps1` accepts an explicit development artifact,
classpath text file, mapped Minecraft jar, compiler and Java runtimes. This
checks the actual packaged classes rather than falling back to loose main
classes. `run_via_wind_sound.ps1` and `run_via_spyglass.ps1` also accept an
explicit dependency classpath text file. Use a Java 8 runtime for the Java 8
compatibility checks.

`upstream-reference/` contains Boop-specific combat/module replays. They are
retained for comparison and are not runnable NeoRaven tests. No Boop combat
modules or event bus were ported with the VIA subsystem.

The imported checks are a source-level regression collection. Only checks
reported as passed in the migration report have been executed against this
port; a successful compilation alone does not establish in-game behavior.
