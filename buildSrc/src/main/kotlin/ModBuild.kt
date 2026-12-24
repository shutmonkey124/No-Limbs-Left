import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.plugins.BasePluginExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.language.jvm.tasks.ProcessResources

/** The loader APIs that have glue code in <group>.platform.<platform>. */
private val PLATFORMS = listOf("fabric", "neoforge", "forge")

/** Minecraft generations whose version glue is kept apart (see modCommon). */
private val GENERATIONS = listOf("mc1", "mc26")

/** Metadata files whose ${...} placeholders are filled in from the node's properties. */
private val TEMPLATES = listOf("fabric.mod.json", "META-INF/neoforge.mods.toml", "META-INF/mods.toml", "*.mixins.json")

/**
 * What the three build scripts (one per build chain) share, applied to one Stonecutter node:
 * version and jar name (`<id>-<version>+<mc>-<loader>.jar`), Java version, the loader glue to keep
 * (`<group>.platform.<platform>`, the others are left out), and the metadata templates.
 *
 * @param platform the loader API this node is built against
 * @param property reads one of the node's properties (`stonecutter.properties.toml`), null if absent
 */
fun Project.modCommon(platform: String, property: (String) -> String?) {
    require(platform in PLATFORMS) { "Unknown platform $platform" }
    fun prop(key: String): String = property(key) ?: error("Missing property $key for $name")

    val modId = prop("mod.id")
    val javaVersion = prop("mod.java").toInt()
    val packagePath = prop("mod.group").replace('.', '/')
    version = "${prop("mod.version")}+$name"
    group = prop("mod.group")
    extensions.getByType(BasePluginExtension::class.java).archivesName.set(modId)

    extensions.getByType(JavaPluginExtension::class.java).apply {
        toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
        sourceCompatibility = JavaVersion.toVersion(javaVersion)
        targetCompatibility = JavaVersion.toVersion(javaVersion)
    }

    // Version glue: code that differs too much between Minecraft generations to share a file lives in
    // `mc1` packages (1.20.1 to 1.21.x: MultiBufferSource rendering) or `mc26` ones (26.x: render
    // states and SubmitNodeCollector); each node compiles only its own generation.
    val generation = if (name.startsWith("1.")) "mc1" else "mc26"
    extensions.getByType(SourceSetContainer::class.java).named("main") {
        java.exclude(PLATFORMS.filter { it != platform }.map { "$packagePath/platform/$it/**" })
        java.exclude(GENERATIONS.filter { it != generation }.map { "$packagePath/**/$it/**" })
    }

    tasks.withType(JavaCompile::class.java).configureEach {
        options.encoding = "UTF-8"
    }

    // Plain values only below: the task must not capture the script (Gradle's configuration cache).
    val placeholders = mapOf(
        "id" to modId,
        "fork_icon" to if (rootProject.file("src/main/resources/assets/$modId/icon.png").isFile())
            "logoFile=\"assets/$modId/icon.png\"" else "",
        "name" to prop("mod.name"),
        "version" to prop("mod.version"),
        "license" to prop("mod.license"),
        "homepage" to prop("mod.homepage"),
        "sources" to prop("mod.sources"),
        "issues" to prop("mod.issues"),
        "mc_compat" to prop("mod.mc_compat"),
        "loader_compat" to (property("mod.loader_compat") ?: ""),
        "java" to javaVersion.toString(),
        "generation" to generation,
        // Before 1.20.5 a mob's jump has no attribute to modify: the mixin config adds a mixin of its own.
        "jump_attribute" to !isBefore(name.substringBefore('-'), "1.20.5"),
        "vertex_ended_by_next" to !isBefore(name.substringBefore('-'), "1.21"),
    )
    tasks.named("processResources", ProcessResources::class.java) {
        inputs.properties(placeholders)
        filesMatching(TEMPLATES) { expand(placeholders) }
        // The mixins of the version glue: <id>-<generation>.mixins.json, next to the common <id>.mixins.json.
        exclude(GENERATIONS.filter { it != generation }.map { "$modId-$it.mixins.json" })
        // The licenses and the notice travel with every jar, at its root.
        from(rootProject.layout.projectDirectory.files("LICENSE", "COPYING", "NOTICE"))
    }
}

/** Whether Minecraft version `mc` comes before `other` (numbers compared one by one). */
private fun isBefore(mc: String, other: String): Boolean {
    val a = mc.split('.').map { it.toInt() }
    val b = other.split('.').map { it.toInt() }
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x < y
    }
    return false
}
