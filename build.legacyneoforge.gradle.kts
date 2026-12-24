// NeoForge 1.20.1 (ModDevGradle Legacy: Forge's build chain, SRG names in the built jar).
import java.util.zip.ZipFile
import dev.kikugie.stonecutter.controller.task.StonecutterTaskMutexService

plugins {
    id("net.neoforged.moddev.legacyforge")
}

// Version, jar name, Java, metadata templates, and the loader glue kept: <group>.platform.forge
// (NeoForge 47.1 keeps Forge's API; see buildSrc/src/main/kotlin/ModBuild.kt).
modCommon(platform = "forge") { key -> sc.properties.getOrNull(key)?.toString() }
val modId = sc.properties["mod.id"]
val mixinExtras = sc.properties["deps.mixinextras"]

legacyForge {
    enable {
        neoForgeVersion = sc.properties["deps.neoforge"]
    }
    validateAccessTransformers = true
    // In SRG names, which Forge 1.20.1 runs with.
    accessTransformers.from(rootProject.file("src/loader-files/accesstransformer-1.20.1.cfg"))

    parchment {
        minecraftVersion = sc.properties["deps.parchment_mc"]
        mappingsVersion = sc.properties["deps.parchment"]
    }

    runs {
        register("client") {
            client()
            gameDirectory = rootProject.file("run-${project.name}")
            programArguments.addAll("--username", "Sh4de")
        }
        // Second client to test multiplayer sync (open the world to LAN from "client").
        register("client2") {
            client()
            gameDirectory = rootProject.file("run-client2-${project.name}")
            programArguments.addAll("--username", "Temoin")
        }
        // Automatic visual test (same as on NeoForge 1.21), screenshots in run-<node>/screenshots.
        register("autotest") {
            client()
            gameDirectory = rootProject.file("run-${project.name}")
            programArguments.addAll("--username", "Sh4de")
            systemProperty("$modId.autotest", "true")
        }
        register("server") {
            server()
            gameDirectory = rootProject.file("run-server/${project.name}")
            programArgument("--nogui")
        }
        configureEach {
            logLevel = org.slf4j.event.Level.INFO
        }
    }

    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }
}

dependencies {
    // Provided by the user's horror mods. Never jar-in-jar GeckoLib or the mob mods.
    compileOnly(files(rootProject.file("libs/geckolib-forge-1.20.1-4.8.6.jar")))
    // Mixin refmap (development names -> SRG names), which Forge needs at run time.
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
    // MixinExtras (@WrapOperation): NeoForge 1.21 and Fabric Loader ship it, Forge 47 does not, so it
    // is embedded in the jar (jar-in-jar; the newest copy present wins at run time).
    annotationProcessor("io.github.llamalad7:mixinextras-common:$mixinExtras")
    compileOnly("io.github.llamalad7:mixinextras-common:$mixinExtras")
    implementation("io.github.llamalad7:mixinextras-forge:$mixinExtras")
    jarJar("io.github.llamalad7:mixinextras-forge:$mixinExtras")
}

// The common mixins and those of the version glue (1.20.1 is in the mc1 generation).
val mixinConfigs = listOf("nolimbsleft.knocker.mixins.json", "$modId.mixins.json", "$modId-mc1.mixins.json")

mixin {
    add(sourceSets.main.get(), "$modId.refmap.json")
    mixinConfigs.forEach { config(it) }
}

tasks {
    named("createMinecraftArtifacts") {
        dependsOn("stonecutterGenerate")
        usesService(StonecutterTaskMutexService.create(gradle, name))
    }
    jar {
        archiveFileName.set("nolimbsleft-0.4.0-1.20.1-forge.jar")
        // A missing SRG selector crashes the client during renderer registration.
        val packed = archiveFile
        val refmapPath = "$modId.refmap.json"
        doLast {
            ZipFile(packed.get().asFile).use { zip ->
                val refs = zip.getInputStream(zip.getEntry(refmapPath)).bufferedReader().use { it.readText() }
                val swirl = refs.substringAfter("fr/nolimbsleft/mixin/client/mc1/mob/EnergySwirlLayerMixin", "").substringBefore("}")
                check(swirl.contains("EnergySwirlLayer;m_6494_(") && swirl.contains("EntityModel;m_6973_(")) {
                    "Forge 1.20.1 requires both EnergySwirlLayer.render and EntityModel.setupAnim mappings"
                }
            }
        }
        manifest.attributes(mapOf("MixinConfigs" to mixinConfigs.joinToString(",")))
    }
    // Mixin's annotation processor only writes the refmap's mappings when a mixin needs one, and
    // reobfJar requires the file: until then, it starts from empty mappings.
    named("reobfJar") {
        val mappings = layout.buildDirectory.file("mixin/$modId.refmap.json.mappings.tsrg")
        doFirst {
            val file = mappings.get().asFile
            if (!file.exists()) {
                file.parentFile.mkdirs()
                file.writeText("")
            }
        }
    }
    processResources {
        exclude("fabric.mod.json", "*.accesswidener", "META-INF/neoforge.mods.toml")
        // Forge 1.20.1 runs with SRG names: the mixins need the refmap the annotation processor writes.
        // (Local values only: the filter must not capture the script, for Gradle's configuration cache.)
        val configs = mixinConfigs
        val refmapEntry = "\"refmap\": \"$modId.refmap.json\",\n  \"package\":"
        filesMatching(configs) {
            filter { line -> line.replace("\"package\":", refmapEntry) }
        }
        from(rootProject.file("src/loader-files/accesstransformer-1.20.1.cfg")) {
            into("META-INF")
            rename { "accesstransformer.cfg" }
        }
        // Forge 1.20.1 only loads a mod's resources (its texts) if they have a pack.mcmeta.
        from(rootProject.file("src/loader-files/pack-1.20.1.mcmeta")) {
            rename { "pack.mcmeta" }
        }
    }
}
