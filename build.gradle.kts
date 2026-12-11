plugins {
    java
    id("gg.essential.loom") version "0.10.0.5"
    id("dev.architectury.architectury-pack200") version "0.1.3"
}

group = "xyz.daikirai"
version = "1.0.0"

java { toolchain.languageVersion.set(JavaLanguageVersion.of(8)) }

loom {
    forge {
        pack200Provider.set(dev.architectury.pack200.java.Pack200Adapter())
        mixinConfig("clickgui.mixins.json")
    }
    mixin { defaultRefmapName.set("clickgui.refmap.json") }
    runConfigs {
        "client" {
            isIdeConfigGenerated = true
            programArgs("--tweakClass", "org.spongepowered.asm.launch.MixinTweaker", "--mixin", "clickgui.mixins.json")
        }
    }
}

repositories {
    mavenCentral()
    maven("https://repo.spongepowered.org/repository/maven-public/")
}

val embed: Configuration by configurations.creating
configurations.implementation.get().extendsFrom(embed)

dependencies {
    minecraft("com.mojang:minecraft:1.8.9")
    mappings("de.oceanlabs.mcp:mcp_stable:22-1.8.9")
    forge("net.minecraftforge:forge:1.8.9-11.15.1.2318-1.8.9")
    embed(files("libs/mixin-0.7.11-SNAPSHOT.jar"))
    // JLayer MP3 decoder (LGPL), embedded so the music player can decode NetEase streams on
    // Java 8; both jars go through the same zipTree() embed path as the mixin loader.
    embed(files("libs/jlayer.jar"))
    // ZXing core: the NetEase QR login code is generated client-side from the login URL.
    embed(files("libs/zxing-core-3.5.3.jar"))
    embed("org.joml:joml:1.10.5")
    // JNA powers the optional Windows IME composition-message bridge.
    embed("net.java.dev.jna:jna:5.12.1")
    embed("net.java.dev.jna:jna-platform:5.12.1")
    // JNA powers the Windows IME window-message bridge used by the optional in-game composition UI.
    embed("net.java.dev.jna:jna:5.12.1")
    embed("net.java.dev.jna:jna-platform:5.12.1")
    // Pinned Java 8 runtime: ViaVersion/Backwards 5.12.3, Rewind 4.2.0, Legacy 3.1.0,
    // AprilFools 4.2.4 and jvmdowngrader API 2.0.1. Rebuild: tools/build_via_runtime.py
    embed(files("libs/via-protocol-java8-26.3.jar"))
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("mcmod.info") { expand("version" to project.version) }
}
tasks.withType<JavaCompile> { options.encoding = "UTF-8" }

tasks.jar {
    // JNA and jna-platform ship identical META-INF license entries.
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(embed.map { if (it.isDirectory) it else zipTree(it) }) {
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/MANIFEST.MF", "LICENSE.txt")
        exclude("META-INF/services/javax.annotation.processing.Processor")
        // Built from source; exclude the duplicate embedded codec.
        exclude("com/viaversion/viaversion/api/type/types/LongArrayType.class")
    }
    manifest.attributes(
        "TweakClass" to "org.spongepowered.asm.launch.MixinTweaker",
        "TweakOrder" to "0",
        "MixinConfigs" to "clickgui.mixins.json",
        "FMLCorePluginContainsFMLMod" to "true",
        "ForceLoadAsMod" to "true"
    )
}

tasks.named<org.gradle.jvm.tasks.Jar>("remapJar") { archiveFileName.set("RavenB4.jar") }

val localizationCheck by tasks.registering(JavaExec::class) {
    dependsOn(tasks.testClasses)
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("xyz.daikirai.client.UiLanguageCheck")
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(8)) })
}
tasks.check { dependsOn(localizationCheck) }
