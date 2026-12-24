// NeoForge 1.21.1 and 26.x (ModDevGradle).
import dev.kikugie.stonecutter.controller.task.StonecutterTaskMutexService

plugins {
    id("net.neoforged.moddev")
}

// Version, jar name, Java, metadata templates, and the loader glue kept: <group>.platform.neoforge
// (see buildSrc/src/main/kotlin/ModBuild.kt).
modCommon(platform = "neoforge") { key -> sc.properties.getOrNull(key)?.toString() }
val modId = sc.properties["mod.id"]
// Access transformers in the names the game runs with (mojmap on 1.21.1, the game's own names since 26.1).
val accessTransformer = rootProject.file("src/loader-files/accesstransformer-${sc.current.version}.cfg")

neoForge {
    version = sc.properties["deps.neoforge"]
    validateAccessTransformers = true
    accessTransformers.from(accessTransformer)

    // Parameter names for versions that still need them (none since 26.1, which is not obfuscated).
    sc.properties.getOrNull("deps.parchment")?.let { parchmentVersion ->
        parchment {
            minecraftVersion = sc.properties["deps.parchment_mc"]
            mappingsVersion = parchmentVersion.toString()
        }
    }

    // Game folders: the node the sources are written in (1.21.1 NeoForge) uses run/ and run-client2/,
    // every other node its own (run-<node>/...), worlds and options not being shared across versions.
    fun gameDir(name: String) = rootProject.file(if (project.name == "1.21.1-neoforge") name else "$name-${project.name}")

    runs {
        register("client") {
            client()
            gameDirectory = gameDir("run")
            programArguments.addAll("--username", "Sh4de")
        }
        // Second client to test multiplayer sync (open the world to LAN from "client").
        register("client2") {
            client()
            gameDirectory = gameDir("run-client2")
            programArguments.addAll("--username", "Temoin")
        }
        // Automatic visual test: creates a world, runs the steps, takes screenshots, quits.
        register("autotest") {
            client()
            gameDirectory = gameDir("run")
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

tasks {
    processResources {
        exclude("fabric.mod.json", "*.accesswidener", "META-INF/mods.toml")
        from(accessTransformer) {
            into("META-INF")
            rename { "accesstransformer.cfg" }
        }
    }

    named("createMinecraftArtifacts") {
        dependsOn("stonecutterGenerate")
        usesService(StonecutterTaskMutexService.create(gradle, name))
    }
}
