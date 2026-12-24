pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/") { name = "FabricMC" }
        maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
        maven("https://maven.minecraftforge.net/") { name = "MinecraftForge" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
        maven("https://maven.kikugie.dev/snapshots") { name = "KikuGie Snapshots" }
    }
    plugins {
        // One version for both ModDevGradle plugins (they come from the same artifact).
        id("net.neoforged.moddev") version "2.0.148"
        id("net.neoforged.moddev.legacyforge") version "2.0.148"
        // Forge since 1.20.6 (Mojang's names at run time): ForgeGradle 7, and Forge's jar-in-jar.
        id("net.minecraftforge.gradle") version "7.0.42"
        id("net.minecraftforge.jarjar") version "0.2.3"
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10"
    // Applies the right Fabric Loom variant for each Minecraft version.
    id("dev.kikugie.loom-back-compat") version "0.4.3"
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

stonecutter {
    create(rootProject) {
        // One node per Minecraft version and loader: versions/<mc>-<loader>, built by build.<script>.gradle.kts.
        fun node(mc: String, loader: String, script: String = loader) =
            version("$mc-$loader", mc).buildscript("build.$script.gradle.kts")

        node("26.3", "neoforge")
        node("26.3", "fabric")
        node("1.21.1", "neoforge")
        node("1.21.1", "fabric")
        node("1.21.1", "forge")
        // NeoForge for 1.20.1 still has Forge's API and build chain (SRG names): ModDevGradle Legacy.
        node("1.20.1", "neoforge", "legacyneoforge")
        node("1.20.1", "fabric")
        // The sources as committed are those of this node.
        vcsVersion = "1.21.1-neoforge"
    }
}

rootProject.name = "nolimbsleft"
