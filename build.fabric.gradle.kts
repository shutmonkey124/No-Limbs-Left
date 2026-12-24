// Fabric (Fabric Loom, through loom-back-compat which picks the right Loom for the Minecraft version).
plugins {
    id("dev.kikugie.loom-back-compat")
}

// Version, jar name, Java, metadata templates, and the loader glue kept: <group>.platform.fabric
// (see buildSrc/src/main/kotlin/ModBuild.kt).
modCommon(platform = "fabric") { key -> sc.properties.getOrNull(key)?.toString() }
val modId = sc.properties["mod.id"]

repositories {
    maven("https://maven.parchmentmc.org") { name = "ParchmentMC" }
    maven("https://maven.terraformersmc.com/releases/") { name = "TerraformersMC" }
}

// Since 26.1 the game is not obfuscated: no mappings, and Loom's variant without remapping (no mod* configurations).
val obfuscated = sc.current.parsed < "26.1"
// Access widener in the names the game runs with: mojmap ("named") before 26.1, the game's own ("official") since.
val accessWidener = if (obfuscated) rootProject.file("src/main/resources/$modId.accesswidener")
    else rootProject.file("src/loader-files/$modId-${sc.current.version}.accesswidener")

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    if (obfuscated) {
        "mappings"(loom.layered {
            officialMojangMappings()
            parchment("org.parchmentmc.data:parchment-${sc.properties["deps.parchment_mc"]}:${sc.properties["deps.parchment"]}@zip")
        })
    }
    val loaderApi = if (obfuscated) "modImplementation" else "implementation"
    loaderApi("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
    loaderApi("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")
    // Mod Menu, optional: its Config button opens the settings screen. In the dev game, not required by the jar.
    val modMenu = "com.terraformersmc:modmenu:${sc.properties["deps.modmenu"]}"
    if (obfuscated) {
        "modCompileOnly"(modMenu)
        "modLocalRuntime"(modMenu)
    } else {
        "compileOnly"(modMenu)
        "localRuntime"(modMenu)
    }
}

loom {
    accessWidenerPath = accessWidener

    runConfigs.all {
        ideConfigGenerated(false)
        // The second client has a game folder (and options) of its own, and its own name.
        val second = name == "client2"
        runDir = if (second) "../../run-client2-${project.name}" else "../../run-${project.name}"
        if (name != "server") programArgs("--username", if (second) "Temoin" else "Sh4de")
    }
    runConfigs.named("server") {
        runDir = "../../run-server/${project.name}"
    }
    // Second client to test multiplayer sync (open the world to LAN from "client"), as on NeoForge.
    runs.register("client2") {
        client()
    }
    // Automatic visual test (same as on NeoForge), screenshots in run-<node>/screenshots.
    runs.register("autotest") {
        client()
        vmArg("-D$modId.autotest=true")
    }
}

tasks {
    if (project.name == "1.20.1-fabric") named<net.fabricmc.loom.task.RemapJarTask>("remapJar") {
        archiveBaseName.set("nolimbsleft")
        archiveVersion.set("0.4.0-1.20.1-fabric")
    }
    processResources {

        exclude("META-INF/neoforge.mods.toml", "META-INF/mods.toml")
        // Since 26.1 the access widener of the version replaces the one in the resources (the exclusion
        // would also drop a file of the same name added here: only done when the names differ).
        if (!obfuscated) {
            // A local copy: a lambda that read the script's own value could not be stored in the configuration cache.
            val accessWidenerName = "$modId.accesswidener"
            exclude(accessWidenerName)
            from(accessWidener) { rename { accessWidenerName } }
        }
    }
}
