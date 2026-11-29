import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

plugins {
    java
    kotlin("jvm") version "1.9.22"
    id("org.jetbrains.compose") version "1.5.12"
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
    exclusiveContent {
        forRepository {
            mavenCentral {
                // The desktop POMs identify the JVM artifacts directly. The multiplatform
                // metadata also exposes Android variants that this legacy JVM build cannot use.
                metadataSources {
                    mavenPom()
                    ignoreGradleMetadataRedirection()
                }
            }
        }
        filter {
            includeGroupByRegex("org\\.jetbrains(\\..*)?")
        }
    }
    maven("https://repo.spongepowered.org/repository/maven-public/")
}

val embed: Configuration by configurations.creating
configurations.implementation.get().extendsFrom(embed)
val composeRuntime: Configuration by configurations.creating
composeRuntime.exclude(group = "org.jetbrains.skiko", module = "skiko-awt")
configurations.implementation.get().extendsFrom(composeRuntime)
val composeNatives: Configuration by configurations.creating
configurations.runtimeOnly.get().extendsFrom(composeNatives)
val skikoDesktop: Configuration by configurations.creating
val skikoVersion = "0.7.85.4"
val composeVersion = "1.5.12"

val skikoJava8Jar = layout.buildDirectory.file("compose/skiko-awt-java8.jar")
val patchSkikoForJava8 by tasks.registering {
    inputs.files(skikoDesktop)
    outputs.file(skikoJava8Jar)
    doLast {
        val output = skikoJava8Jar.get().asFile
        output.parentFile.mkdirs()
        var replaced = 0
        ZipFile(skikoDesktop.singleFile).use { original ->
            ZipOutputStream(output.outputStream().buffered()).use { patched ->
                for (entry in original.entries().asSequence()) {
                    if (entry.isDirectory) continue
                    val bytes = original.getInputStream(entry).use { it.readBytes() }
                    patched.putNextEntry(ZipEntry(entry.name))
                    if (entry.name.endsWith(".class")) {
                        val before = replaced
                        val reader = ClassReader(bytes)
                        val writer = ClassWriter(reader, 0)
                        reader.accept(object : ClassVisitor(Opcodes.ASM9, writer) {
                            override fun visitMethod(access: Int, name: String, descriptor: String,
                                                     signature: String?, exceptions: Array<out String>?): MethodVisitor {
                                val method = super.visitMethod(access, name, descriptor, signature, exceptions)
                                return object : MethodVisitor(Opcodes.ASM9, method) {
                                    override fun visitMethodInsn(opcode: Int, owner: String, name: String,
                                                                 descriptor: String, isInterface: Boolean) {
                                        val isFence = opcode == Opcodes.INVOKESTATIC &&
                                            (owner == "java/lang/ref/Reference" || owner == "java/lang/ref/PhantomReference") &&
                                            name == "reachabilityFence" && descriptor == "(Ljava/lang/Object;)V"
                                        if (isFence) {
                                            replaced++
                                            super.visitMethodInsn(opcode, "xyz/daikirai/gui/compose/Java8Reachability",
                                                name, descriptor, false)
                                        } else {
                                            super.visitMethodInsn(opcode, owner, name, descriptor, isInterface)
                                        }
                                    }
                                }
                            }
                        }, 0)
                        patched.write(if (before == replaced) bytes else writer.toByteArray())
                    } else {
                        patched.write(bytes)
                    }
                    patched.closeEntry()
                }
            }
        }
        check(replaced > 0) { "Expected Skiko's Java 9 reachability fence calls" }
    }
}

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
    // Java 8 backport of ViaVersion, ViaBackwards and ViaRewind, with their runtime stubs.
    embed(files("libs/via-protocol-java8.jar"))

    // Desktop variants of Jetpack Compose, including Skia's software rasterizer.
    composeRuntime(kotlin("stdlib", "1.9.22"))
    composeRuntime("org.jetbrains.compose.material3:material3-desktop:$composeVersion")
    composeRuntime("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.7.3")
    skikoDesktop("org.jetbrains.skiko:skiko-awt:$skikoVersion") { isTransitive = false }
    implementation(files(skikoJava8Jar).builtBy(patchSkikoForJava8))
    for (platform in listOf("windows-x64", "linux-x64", "linux-arm64", "macos-x64", "macos-arm64")) {
        composeNatives("org.jetbrains.skiko:skiko-awt-runtime-$platform:$skikoVersion") {
            isTransitive = false
        }
    }
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("mcmod.info") { expand("version" to project.version) }
}
tasks.withType<JavaCompile> { options.encoding = "UTF-8" }
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    kotlinOptions.jvmTarget = "1.8"
}

tasks.jar {
    from(embed.map { if (it.isDirectory) it else zipTree(it) }) {
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/MANIFEST.MF", "LICENSE.txt")
        exclude("META-INF/services/javax.annotation.processing.Processor")
    }
    from({ (composeRuntime + composeNatives + files(skikoJava8Jar)).map { zipTree(it) } }) {
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
        // Forge 1.8.9 scans base-version classes with ASM 5.
        exclude("META-INF/versions/**", "module-info.class", "META-INF/INDEX.LIST")
        exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/MANIFEST.MF")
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
