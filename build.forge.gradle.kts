// Forge 1.21.1 (ForgeGradle 7). Since 1.20.6 Forge runs with Mojang's names: no reobfuscation, no refmap.
import net.minecraftforge.gradle.SlimeLauncherOptions

plugins {
    java
    id("net.minecraftforge.gradle")
    id("net.minecraftforge.jarjar")
}

// Version, jar name, Java, metadata templates, and the loader glue kept: <group>.platform.forge
// (see buildSrc/src/main/kotlin/ModBuild.kt).
modCommon(platform = "forge") { key -> sc.properties.getOrNull(key)?.toString() }
val modId = sc.properties["mod.id"]
val mixinExtras = sc.properties["deps.mixinextras"]
// Access transformer in the names the game runs with (mojmap, as on NeoForge 1.21.1). Not named
// `accessTransformer`: inside `minecraft {}` that name is the extension's own file collection.
val accessTransformerFile = rootProject.file("src/loader-files/accesstransformer-${sc.current.version}.cfg")
// The common mixins and those of the version glue (1.21.1 is in the mc1 generation).
val mixinConfigs = listOf("$modId.mixins.json", "$modId-mc1.mixins.json")

minecraft {
    mappings("parchment", "${sc.properties["deps.parchment"]}-${sc.properties["deps.parchment_mc"]}")
    setAccessTransformers(files(accessTransformerFile))

    runs {
        // Game folders of their own (run-<node>/...), as for every node but 1.21.1 NeoForge.
        fun gameDir(name: String) = rootProject.layout.projectDirectory.dir("$name-${project.name}")
        // Forge's run configurations are only inherited by name (client, server...): another client
        // repeats what Forge's "client" says.
        fun SlimeLauncherOptions.anotherClient() {
            mainClass.set("net.minecraftforge.bootstrap.ForgeBootstrap")
            args("--launchTarget", "forge_userdev_client", "--version", "MOD_DEV",
                "--assetIndex", "{asset_index}", "--assetsDir", "{assets_root}", "--gameDir", ".")
            environment("MCP_MAPPINGS", "{mcp_mappings}")
        }
        configureEach {
            // In development the mixins are not read from a jar's manifest.
            args(mixinConfigs.map { "--mixin.config=$it" })
        }
        register("client") {
            workingDir.set(gameDir("run"))
            args("--username", "Sh4de")
        }
        // Second client to test multiplayer sync (open the world to LAN from "client").
        register("client2") {
            anotherClient()
            workingDir.set(gameDir("run-client2"))
            args("--username", "Temoin")
        }
        // Automatic visual test: creates a world, runs the steps, takes screenshots, quits.
        register("autotest") {
            anotherClient()
            workingDir.set(gameDir("run"))
            args("--username", "Sh4de")
            systemProperty("$modId.autotest", "true")
        }
        register("server") {
            workingDir.set(rootProject.layout.projectDirectory.dir("run-server/${project.name}"))
            args("--nogui")
        }
    }
}

repositories {
    minecraft.mavenizer(this)
    maven(fg.forgeMaven)
    maven(fg.minecraftLibsMaven)
    mavenCentral()
}

// The jar with MixinExtras inside is the mod's jar (no classifier); the one without it is "slim".
jarJar.register {
    archiveClassifier.set("")
}

dependencies {
    implementation(minecraft.dependency("net.minecraftforge:forge:${sc.properties["deps.forge"]}"))
    // MixinExtras (@WrapOperation): NeoForge 1.21 and Fabric Loader ship it, Forge does not, so it is
    // embedded in the jar (jar-in-jar; the newest copy present wins at run time).
    annotationProcessor("io.github.llamalad7:mixinextras-common:$mixinExtras")
    compileOnly("io.github.llamalad7:mixinextras-common:$mixinExtras")
    implementation("io.github.llamalad7:mixinextras-forge:$mixinExtras")
    "jarJar"("io.github.llamalad7:mixinextras-forge:$mixinExtras")
}

tasks {
    jar {
        archiveClassifier.set("slim")
        manifest.attributes(mapOf("MixinConfigs" to mixinConfigs.joinToString(",")))
    }
    processResources {
        exclude("fabric.mod.json", "*.accesswidener", "META-INF/neoforge.mods.toml")
        from(accessTransformerFile) {
            into("META-INF")
            rename { "accesstransformer.cfg" }
        }
        // Forge only loads a mod's resources (its texts) if they have a pack.mcmeta.
        from(rootProject.file("src/loader-files/pack-${sc.current.version}.mcmeta")) {
            rename { "pack.mcmeta" }
        }
    }
}
