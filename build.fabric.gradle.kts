import net.fabricmc.loom.LoomGradleExtension
import net.fabricmc.loom.configuration.providers.minecraft.library.LibraryProcessor
import net.fabricmc.loom.configuration.providers.minecraft.library.LibraryProcessorManager
import net.fabricmc.loom.configuration.providers.minecraft.library.processors.LWJGL3UpgradeLibraryProcessor

plugins {
    id("java-library")
    id("maven-publish")
    id("dev.kikugie.loom-back-compat")
}

fun prop(name: String): String = property(name) as String
fun propOrNull(name: String): String? = (findProperty(name) as String?)?.takeIf { it.isNotBlank() }

val mcVersion = stonecutter.current.version
apply(from = rootProject.file("gradle/mod/gemrender-local.gradle.kts"))
val localGemRender = extra.properties["golem.gemrender.local"]

// A node with no GemRender build compiles Core's GemRender entry points from src/gemrender-absent instead.
val gemrenderAbsent = rootProject.file("src/gemrender-absent/java")
if (localGemRender == null && (findProperty("deps.gemrender") as String?).isNullOrBlank()) {
    sourceSets["main"].java.srcDir(gemrenderAbsent)
    sourceSets["main"].java.exclude {
        !it.file.toPath().startsWith(gemrenderAbsent.toPath()) && it.relativePath.pathString.startsWith("dev/golem/core/gemrender/")
    }
}
val javaVersion = prop("java_version").toInt()
// The API era the tree's guards split at: 1.21.11 already has 26.1's shapes (only its obfuscation differs).
val modern = stonecutter.eval(mcVersion, ">=1.21.11")
val modelEra = if (modern) "modern" else "legacy"
val modelRoots = if (modelEra == "modern") listOf("models-modern")
    else listOf("models-legacy", "models-legacy-fabric")
val nativeRoots = modelRoots + if (modelEra == "modern") listOf("render-fabric", "client-gametest-fabric") else emptyList()
for (nativeRoot in nativeRoots) {
    val nativeSources = sourceSets.create(nativeRoot)
    sourceSets["main"].java.source(nativeSources.java)
}

// The dev-only probe mod (src/probe, golemprobe): content that exercises Core in dev runs and GameTests without a content
// mod. Modern nodes only, where Core's GameTests use vanilla's empty structure. Never part of a jar.
val probe = if (!modern) null else sourceSets.create("probe") {
    java.exclude("dev/golem/probe/platform/neoforge/**")
    compileClasspath += sourceSets["main"].output + sourceSets["main"].compileClasspath
    runtimeClasspath += sourceSets["main"].output + sourceSets["main"].runtimeClasspath
}


group = prop("mod.group")
version = "${prop("mod.version")}+$mcVersion"
base.archivesName = "${prop("mod.id")}-fabric"

java {
    toolchain.languageVersion = JavaLanguageVersion.of(javaVersion)
    withSourcesJar()
}

repositories {
    mavenCentral()
    maven("https://maven.blamejared.com") { name = "BlameJared" }
    // GemRender's CurseForge files (deps.gemrender) and Flywheel's API (deps.gemrender_flywheel).
    exclusiveContent {
        forRepository { maven("https://cursemaven.com") { name = "CurseMaven" } }
        filter { includeGroup("curse.maven") }
    }
    exclusiveContent {
        forRepository { maven("https://maven.createmod.net") { name = "CreateMod" } }
        filter { includeGroup("dev.engine-room.flywheel") }
    }
    maven("https://maven.squiddev.cc") {
        name = "SquidDev"
        content { includeGroup("cc.tweaked") }
    }
    exclusiveContent {
        forRepository { maven("https://maven.caffeinemc.net/releases") { name = "CaffeineMC" } }
        filter { includeGroup("net.caffeinemc") }
    }
    exclusiveContent {
        forRepository { maven("https://maven.ryanhcode.dev/releases") { name = "RyanHCode" } }
        filter {
            includeGroup("dev.ryanhcode.sable")
            includeGroup("dev.ryanhcode.sable-companion")
        }
    }
    // KubeJS and Rhino (the optional `kubejs` peer, see deps.kubejs).
    exclusiveContent {
        forRepository { maven("https://maven.latvian.dev/releases") { name = "LatvianDev" } }
        filter { includeGroup("dev.latvian.mods") }
    }
    // Jade (the optional `jade` peer, see deps.jade), published on Modrinth's maven.
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") { name = "Modrinth" } }
        filter { includeGroup("maven.modrinth") }
    }
    // REI and its Cloth Config / Architectury dependencies (the optional `rei` peer, see deps.rei).
    exclusiveContent {
        forRepository { maven("https://maven.shedaniel.me") { name = "Shedaniel" } }
        filter {
            includeGroup("me.shedaniel")
            includeGroup("me.shedaniel.cloth")
            includeGroup("dev.architectury")
        }
    }
}

// Sable (moving block sub-levels), an optional peer on the nodes that declare it: the shared integration in
// src/sable plus this loader's entry points in src/sable-fabric, added only here and listed in fabric.mod.json only
// here (appended to its entrypoints and mixins by processResources). Compiled against, never shipped or required.
val sableMc = (findProperty("deps.sable_mc") as String?)?.takeIf { it.isNotBlank() }
val sableVer = (findProperty("deps.sable") as String?)?.takeIf { it.isNotBlank() }
val sableCompanionVer = (findProperty("deps.sable_companion") as String?)?.takeIf { it.isNotBlank() }
val hasSable = sableMc != null && sableVer != null && sableCompanionVer != null
if (hasSable) {
    sourceSets["main"].java.srcDir(rootProject.file("src/sable/java"))
    sourceSets["main"].java.srcDir(rootProject.file("src/sable-fabric/java"))
    sourceSets["main"].resources.srcDir(rootProject.file("src/sable/resources"))
}

// Loom's configurations are referenced by name rather than through generated accessors: Kotlin DSL
// does not emit type-safe accessors for a build script that Stonecutter assigns under a non-default
// file name (build.fabric.gradle.kts).
//
// Which configuration to use depends on whether the target is obfuscated:
//   - 26.1+ ships unobfuscated, so Loom runs with remapping off and never creates the `mod*`
//     configurations at all. Plain `implementation` is correct, and no `mappings` layer is needed.
//   - <=1.21.11 is obfuscated, so dependencies must go through `modImplementation` to be remapped,
//     and Mojmap must be layered in explicitly.
// Mojmap is the single name namespace across every target, which is why obfuscation never becomes a
// porting problem here — only a build-wiring one.
// Note this is an ordinary Kotlin conditional, not a Stonecutter `//?` comment: Stonecutter only
// preprocesses files under src/, never build scripts.
val obfuscated = mcVersion.substringBefore('.').toInt() < 26
// Loom validates every widened member against the node's jar, so 1.21.1 (which has VehicleEntity to widen)
// and 1.20.1 (which does not) need separate legacy files.
val accessWidenerName = if (modern) "golemcore.accesswidener"
    else if (mcVersion.startsWith("1.21")) "golemcore.legacy-1.21.accesswidener"
    else "golemcore.legacy.accesswidener"
val allAccessWideners = listOf("golemcore.accesswidener", "golemcore.legacy.accesswidener", "golemcore.legacy-1.21.accesswidener")
// 1.21.11 widens 26.1's members, but Loom reads an obfuscated node's widener in the named namespace.
val namedModernWidener = modern && obfuscated
// The widener as the source tree holds it, carried from the active node to this one by the widener rules
// (stonecutter.gradle.kts): the tree is in the active node's form, and Loom reads it before Stonecutter rewrites it.
fun nodeWidener(): String {
    @Suppress("UNCHECKED_CAST")
    val rules = gradle.extra["golem.widenerRules"] as List<Pair<String, List<Pair<String, String>>>>
    val active = rootProject.file("stonecutter.gradle.kts").readLines().first { it.startsWith("stonecutter active ") }
        .substringAfter('"').substringBeforeLast('-')
    var text = file("../../src/main/resources/$accessWidenerName").readText().replace("\r\n", "\n")
    for ((since, pairs) in rules.reversed()) {
        if (stonecutter.eval(active, ">=$since") && !stonecutter.eval(mcVersion, ">=$since"))
            for ((from, to) in pairs.reversed()) text = text.replace(to, from)
    }
    for ((since, pairs) in rules) {
        if (!stonecutter.eval(active, ">=$since") && stonecutter.eval(mcVersion, ">=$since"))
            for ((from, to) in pairs) text = text.replace(from, to)
    }
    return text
}
val accessWidenerFile = if (!modern) file("../../src/main/resources/$accessWidenerName")
    else if (!namedModernWidener) layout.buildDirectory.file("golemcore-aw/$accessWidenerName").get().asFile.also {
        it.parentFile.mkdirs()
        it.writeText(nodeWidener())
    }
    else layout.buildDirectory.file("golemcore-aw/$accessWidenerName").get().asFile.also {
        it.parentFile.mkdirs()
        // The 1.21.11 spellings the replacement rules give the shipped widener are applied to this copy as well.
        var text = nodeWidener()
            .replaceFirst("accessWidener v2 official", "accessWidener v2 named")
            .replace("net/minecraft/client/gui/GuiGraphicsExtractor ", "net/minecraft/client/gui/GuiGraphics ")
            .replace("GuiGraphicsExtractor\$ScissorStack", "GuiGraphics\$ScissorStack")
            .replace("net/minecraft/client/renderer/state/gui/GuiRenderState", "net/minecraft/client/gui/render/state/GuiRenderState")
            .replace("freeBuffers Ljava/util/concurrent/ArrayBlockingQueue;", "freeBuffers Ljava/util/Queue;")
        text = text.lines().joinToString("\n") {
            if (it.startsWith("accessible field net/minecraft/resources/RegistryLoadTask ")) "accessible class net/minecraft/resources/RegistryDataLoader\$Loader" else it
        }
        it.writeText(text)
    }

dependencies {
    "minecraft"("com.mojang:minecraft:${prop("deps.minecraft")}")
    val cfg = if (obfuscated) "modImplementation" else "implementation"
    if (obfuscated) "mappings"(loom.officialMojangMappings())
    cfg("net.fabricmc:fabric-loader:${prop("deps.fabric_loader")}")
    cfg("net.fabricmc.fabric-api:fabric-api:${prop("deps.fabric_api")}")
    // Team Reborn Energy: an optional peer for EnergyCompat/EnergyExposure (RebornEnergy), compiled against,
    // never shipped or required. Published on the Fabric maven Loom already adds.
    if (hasSable && obfuscated) {
        // Sable's fabric jar carries its common classes; Companion and Sodium's API are their own small jars.
        "modCompileOnly"("dev.ryanhcode.sable:sable-fabric-$sableMc:$sableVer") { isTransitive = false }
        "modCompileOnly"("dev.ryanhcode.sable-companion:sable-companion-fabric-$sableMc:$sableCompanionVer") { isTransitive = false }
        (findProperty("deps.sodium_api") as String?)?.takeIf { it.isNotBlank() }?.let {
            "modCompileOnly"("net.caffeinemc:sodium-fabric-api:$it") { isTransitive = false }
        }
    }
    if (project.hasProperty("deps.tr_energy")) {
        (if (obfuscated) "modCompileOnly" else "compileOnly")("teamreborn:energy:${prop("deps.tr_energy")}") {
            isTransitive = false
        }
    }
}

// Loom 1.16's LWJGL 3 upgrade check cannot parse 26.4's "3.4.3-mojang" and fails setup; 26.4 ships a current
// LWJGL, so the step has nothing to do there. Loom 1.19 parses it but needs Gradle on Java 25.
if (stonecutter.eval(mcVersion, ">=26.4")) {
    (loom as LoomGradleExtension).libraryProcessors.set(LibraryProcessorManager.DEFAULT_LIBRARY_PROCESSORS.map { factory ->
        LibraryProcessorManager.LibraryProcessorFactory { platform, context ->
            val processor = factory.apply(platform, context)
            if (processor !is LWJGL3UpgradeLibraryProcessor) processor
            else object : LibraryProcessor(platform, context) {
                override fun getApplicationResult() = ApplicationResult.DONT_APPLY
            }
        }
    })
}

loom {
    accessWidenerPath = accessWidenerFile
    if (probe != null) mods {
        register(prop("mod.id")) { sourceSet(sourceSets["main"]) }
        register("golemprobe") { sourceSet(probe) }
    }
    runs {
        named("client") {
            client()
            configName = "Fabric Client ($mcVersion)"
            ideConfigGenerated(true)
            runDir = "runs/client"
            if (probe != null) source(probe)
        }
        named("server") {
            server()
            configName = "Fabric Server ($mcVersion)"
            ideConfigGenerated(true)
            runDir = "runs/server"
            if (probe != null) source(probe)
        }
        // Headless GameTests through Fabric API's runner: `gradlew :<node>-fabric:runGametest` (the probe's tests).
        if (probe != null) register("gametest") {
            server()
            configName = "Fabric GameTest ($mcVersion)"
            ideConfigGenerated(false)
            runDir = "runs/gametest"
            source(probe)
            vmArg("-Dfabric-api.gametest")
            vmArg("-Dfabric-api.gametest.report-file=${project.file("runs/gametest/report.xml").absolutePath}")
        }
    }
}

tasks.matching { it.name == "runGametest" }.configureEach {
    doFirst { delete(layout.projectDirectory.dir("runs/gametest/world")) }
}

if (probe != null) {
    tasks.named<ProcessResources>("processProbeResources") {
        val probeProps = mapOf("mod_version" to prop("mod.version"))
        inputs.properties(probeProps)
        filesMatching("fabric.mod.json") { expand(probeProps) }
        exclude("META-INF/neoforge.mods.toml")
        // 26.3 already reads entity_floatable; below 26.4 Core declares neither tag, so the probe must not either.
        if (!stonecutter.eval(mcVersion, ">=26.4")) exclude("data/minecraft/tags/fluid/entity_floatable.json", "data/golemcore/tags/fluid/lava_like.json")
        // Only NeoForge 26.4 unseats riders by this tag.
        exclude("data/neoforge/tags/fluid/dismounts_entities.json")
        dependsOn(tasks.named("stonecutterGenerate"))
    }
    tasks.named<JavaCompile>("compileProbeJava") {
        dependsOn(tasks.named("stonecutterGenerate"))
        options.release = javaVersion
    }
}

tasks.processResources {
    val props = mapOf(
        "mod_id" to prop("mod.id"),
        "mod_name" to prop("mod.name"),
        "mod_version" to prop("mod.version"),
        "mod_author" to prop("mod.author"),
        "mod_license" to prop("mod.license"),
        "mod_description" to prop("mod.description").replace("\n", "\\n"),
        "minecraft_range" to prop("deps.minecraft_range"),
        "fabric_loader" to prop("deps.fabric_loader"),
        "java_version" to javaVersion.toString(),
        "mixin_compatibility" to if (javaVersion <= 17) "JAVA_17" else "JAVA_21",
        // Sounds.setCategoryGain: 1.21.11 added SoundEngine's per-category gain; older nodes get it from these.
        "sound_gain_mixins" to if (!modern) ", \"MixinLegacySoundGain\", \"SoundManagerAccess\"" else "",
        "legacy_item_owner_mixins" to if (!modern)
            ", \"MixinItemRenderer\", \"MixinItemModelShaper\"" else "",
        // EntityTicks: NeoForge's EntityTickEvent.Post has no Fabric or Forge counterpart.
        "entity_tick_mixins" to ", \"MixinEntityTicks\"",
        // Respawns: 1.20.1 picks the point in PlayerList.respawn, 1.21+ in ServerPlayer (MixinRespawnSelection).
        "legacy_respawn_mixins" to if (stonecutter.eval(mcVersion, "<1.21")) ", \"MixinPlayerListRespawns\"" else "",
        // The 1.20.5 physics attributes, backported on 1.20.1 only (dev.golem.core.world.Physics).
        "physics_mixins" to if (mcVersion.startsWith("1.20.")) ", \"MixinLegacyAttributeSupplier\", \"MixinLegacyLivingPhysics\", \"MixinLegacyFabricGravity\""
            else if (stonecutter.eval(mcVersion, ">=26.4")) ", \"MixinEntityFluidAir\", \"MixinEntityLavaLike\"" else "",
        // Chunks.loadEntityTicking before 26.1 (EntitySectionsAccess).
        "entity_load_mixins" to if (!modern) ", \"EntitySectionsAccess\"" else "",
        // dev.golem.core.gametest.TestChunks: a 26.1 test waits until its whole plot is entity-ticking.
        "gametest_mixins" to if (modern) ", \"MixinGameTestChunks\"" else "",
        // Fabric API has no minecart events, so every Fabric node calls the rail hooks through a mixin.
        "rail_mixins" to ", \"MixinMinecartRails\"",
        // 1.21.1 only: the world-exit unload spin (MixinChunkMapUnloadDrain).
        "unload_mixins" to if (mcVersion == "1.21.1") ", \"MixinChunkMapUnloadDrain\"" else "",
        // Gliders: fabric-api's EntityElytraEvents.CUSTOM grants the flight; only the wings mixins (always listed) apply.
        "glider_mixins" to "",
        "glider_client_mixins" to "",
        // 26.4 slots are widgets: CompatContainerScreen.extractSlotCompat dispatches from them.
        "slot_widget_mixins" to if (stonecutter.eval(mcVersion, ">=26.4")) ", \"MixinSlotWidgetDispatch\", \"SlotWidgetAccess\"" else "",
        // SlotSync: from 26.1 the client echoes server slot pushes from the creative screen.
        "creative_echo_mixins" to if (modern) ", \"MixinCreativeEchoPush\", \"MixinCreativeEchoListener\"" else "",
        // Equipment and client-load seams: 1.21.11 hooks EntityEquipment and the accept-player-load packet; older nodes hook Player.setItemSlot.
        "stack_template_mixins" to if (stonecutter.eval(mcVersion, ">=26.1")) ", \"MixinStackScratchTemplate\"" else "",
        "camera_roll_mixins" to if (stonecutter.eval(mcVersion, "<1.21.1")) ", \"MixinLegacyCameraRoll\"" else "",
        "event_mixins" to if (modern) ", \"MixinEquipmentStore\", \"MixinClientLoaded\"" else ", \"MixinEquipmentPlayerSlot\"",
        // 26.3 has neither the GL encoder hook nor Iris.
        "frame_start_mixins" to "",
        "offscreen_gui_mixins" to if (modern) ", \"MixinOffscreenGui\", \"GameRendererAccess\"" else "",
        "world_effect_mixins" to if (!modern) "" else if (stonecutter.eval(mcVersion, ">=26.3")) ", \"MixinWorldEffects\""
            else ", \"MixinWorldEffects\", \"MixinNativeWorldTarget\"",
        // Dev-only, listed in the harness mixin config that releaseJar strips.
        "client_gametest_mixins" to if (modern) ", \"MixinClientTestTimeout\"" else "",
        "render_validation_mixins" to if (modern) ", \"MixinGlValidation\"" else "",
        // 1.21 paces the server through its tick-rate manager.
        "harness_clock_mixins" to if (stonecutter.eval(mcVersion, "<1.21")) ", \"MixinHarnessServerClock\"" else "",
        // Skies.Modifier: 26.1 appends environment-attribute layers; older nodes wrap the sky darkening and the
        // client colour getters (the mixin classes are empty stubs on the other era).
        "sky_mixins" to if (modern) ", \"MixinEnvironmentSkyLayers\"" else ", \"MixinLevelSkyDarken\"",
        "sky_client_mixins" to if (modern) "" else
            ", \"MixinClientLevelSky\", \"MixinDimensionEffectsSky\", \"MixinOverworldFogColor\"",
        // Older replacements use DimensionRenderingRegistry; additions append after the native renderer on both eras.
        "cloud_mixins" to (if (modern) ", \"MixinCloudRender\", \"MixinWeatherRender\"" else ", \"MixinLegacyCloudRender\"") +
            (if (stonecutter.eval(mcVersion, ">=26.1")) ", \"MixinRainColumns\"" else ""),
        // Fabric has no debug-screen entry registry, so the F3 lines are appended by a mixin there.
        "debug_line_mixins" to if (modern) ", \"MixinDebugScreenLines\"" else "",
        // Stencil: Forge's and NeoForge's render target stencil, which vanilla's OpenGL targets lack.
        "stencil_mixins" to if (!modern) ", \"MixinRenderTargetStencil\", \"MixinPostChainStencil\", \"MixinMainTargetStencil\"" else "",
        "legacy_shield_mixins" to if (stonecutter.eval(mcVersion, "<1.21.11")) ", \"MixinShieldWear\"" else "",
        // 1.20.1 has no pre-removal explosion hook for blocks (1.21 added onExplosionHit); see CompatBlock.
        // MixinLegacyStackLimit: no per-stack stack size before the 1.20.5 component; see ItemStacks.setMaxStackSize.
        "legacy_explosion_mixins" to if (mcVersion.startsWith("1.20.")) ", \"MixinExplosionBlockHook\", \"MixinLegacyStackLimit\", \"MixinLegacySlotMerge\"" else "",
        // MixinFabricGameTestModInitializer is not listed here: Fabric's GameTest module exists only in dev runs, so
        // dev.golem.core.gametest.GameTestMixinPlugin adds it when its target is present (a listed mixin with a missing
        // target fails the required config and crashed players' clients).
        "legacy_client_mixins" to ", \"MixinMouseInput\"" +
            (if (!modern) ", \"MixinLegacySharedKeys\"" else "") +
            (if (!modern) ", \"MixinLegacyCrosshair\"" else "") +
            // VanillaHud: Fabric API before 26.1 has no named HUD elements to suppress hearts/armour by.
            (if (!modern) ", \"MixinLegacyHudRows\"" else ""),
        "pack_format" to prop("pack_format"),
        "pack_format_entry" to if (modern)
            "\"min_format\": ${prop("pack_format")}, \"max_format\": ${prop("pack_format")}"
        else
            "\"pack_format\": ${prop("pack_format")}",
    )
    inputs.properties(props)
    // The Jade entrypoint below depends on it, so a changed deps.jade must rerun this task.
    inputs.property("jade", propOrNull("deps.jade") ?: "")
    val viewerPlugins = listOf("jei" to "jei_mod_plugin" to "dev.golem.core.jei.ScreensJeiPlugin",
            "rei" to "rei_client" to "dev.golem.core.rei.ScreensReiPlugin",
            "emi" to "emi" to "dev.golem.core.emi.ScreensEmiPlugin")
        .filter { propOrNull("deps.${it.first.first}") != null }
    inputs.property("viewers", viewerPlugins.joinToString { it.first.first })
    // 1.21.11's one pack.mcmeta cannot be valid for both its data format (needs supported_formats) and its
    // resource format (forbids it); without the file the loader describes the mod's pack itself.
    if (!(findProperty("pack_format_data") as String?).isNullOrBlank()) exclude("pack.mcmeta")
    filesMatching(listOf("fabric.mod.json", "pack.mcmeta", "*.mixins.json")) { expand(props) }
    // Only Forge generates a refmap; naming an absent one leaves the jar pointing at a file it lacks.
    filesMatching("*.mixins.json") { filter { if (it.trimStart().startsWith("\"refmap\"")) null else it } }
    filesMatching("fabric.mod.json") {
        filter { line -> if (line.trim() == "{")
            "{\n  \"accessWidener\": \"$accessWidenerName\"," else line }
    }
    // The Sable integration's entry points and mixin config, only on nodes that declare Sable. Appended by line rather
    // than templated, so the source fabric.mod.json stays valid JSON (Loom parses it at configuration).
    if (hasSable) {
        val sableLines = mapOf(
            "\"dev.golem.core.platform.FabricEntrypoint\"" to "\"dev.golem.core.sable.SableFabric\"",
            "\"dev.golem.core.harness.HarnessFabricClient\"" to "\"dev.golem.core.sable.SableFabricClient\"",
            "\"golemcore.harness.mixins.json\"" to "\"golemcore.sable.mixins.json\"",
        )
        filesMatching("fabric.mod.json") {
            filter { line -> sableLines[line.trim()]?.let { "$line, $it" } ?: line }
        }
    }
    // Jade's plugin entrypoint, only where the adapter is compiled. Appended by line, like Sable's.
    if (!(findProperty("deps.jade") as String?).isNullOrBlank()) {
        filesMatching("fabric.mod.json") {
            filter { line -> if (line.trim() == "\"entrypoints\": {")
                "$line\n        \"jade\": [\"dev.golem.core.jade.JadePlugin\"]," else line }
        }
    }
    // Core's screen plugin for each recipe viewer, only where its adapter is compiled (EMI only to 1.21.1).
    if (viewerPlugins.isNotEmpty()) {
        filesMatching("fabric.mod.json") {
            filter { line -> if (line.trim() == "\"entrypoints\": {")
                line + viewerPlugins.joinToString("") { "\n        \"${it.first.second}\": [\"${it.second}\"]," } else line }
        }
    }
    allAccessWideners.filter { it != accessWidenerName }.forEach { exclude(it) }
    if (namedModernWidener) filesMatching(accessWidenerName) {
        filter { if (it == "accessWidener v2 official") "accessWidener v2 named" else it }
    }
    exclude(
        "META-INF/accesstransformer.cfg",
        "META-INF/golemcore.neoforge.accesstransformer.cfg",
        "META-INF/golemcore.forge.accesstransformer.cfg",
    )
    // The golem_* shaders use 26.1's pipeline format; older nodes draw the same effects with *_legacy shaders.
    if (!modern) {
        exclude("assets/golemcore/shaders/core/golem_*")
    }
    // 26.3 compiles every shader to SPIR-V: its copies (explicit locations, #include) replace the shared ones.
    if (stonecutter.eval(mcVersion, ">=26.3")) {
        val shaders263 = rootProject.file("src/shaders-26.3")
        exclude { !it.file.toPath().startsWith(shaders263.toPath()) && File(shaders263, it.relativePath.pathString).isFile }
        from(shaders263)
    }
    exclude("META-INF/neoforge.mods.toml", "META-INF/mods.toml")
    // Below 1.21 the item tag folder is plural.
    if (mcVersion.split('.').let { it[0] == "1" && it[1].toInt() < 21 }) {
        filesMatching("data/*/tags/item/**") { path = path.replace("/tags/item/", "/tags/items/") }
    }
    // Golem Core's KubeJS plugin list names classes that exist only where the `kubejs` constant holds.
    if ((findProperty("deps.kubejs") as String?).isNullOrBlank()) exclude("kubejs.plugins.txt")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = "${base.archivesName.get()}-$mcVersion"
            from(components["java"])
        }
    }
}
apply(from = rootProject.file("gradle/mod/maven.gradle.kts"))

// Stonecutter rewrites the shared src/ tree in place for the active node. Both compilation and
// resource processing must wait for that rewrite, or they consume the previous node's source state.
tasks.compileJava {
    dependsOn(tasks.named("stonecutterGenerate"))
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "2000"))
}
tasks.processResources { dependsOn(tasks.named("stonecutterGenerate")) }

// On modern nodes, `-Ppeers.run=true` puts the node's optional peers (JEI, REI with Cloth Config and Architectury, Jade,
// CC: Tweaked) in the dev runs, beside the probe's content for them: on the classpath where Minecraft is unobfuscated,
// else in the run's mods folder, which Fabric Loader remaps itself (Loom here cannot remap jars a newer Loom built). A
// run without the flag empties that folder again. Never compiled against from here, shipped or required.
val peerMods: Configuration by configurations.creating
// `-Ppeers.skip=cc,rei` leaves named peers out (jei, rei, jade, cc, ae2): two peers whose own builds clash, say.
val skippedPeers = propOrNull("peers.skip")?.split(',')?.map { it.trim() }.orEmpty()
if (modern && propOrNull("peers.run") == "true") dependencies {
    val run = if (obfuscated) peerMods.name else "localRuntime"
    val jeiMc = propOrNull("deps.jei_mc")
    if ("jei" !in skippedPeers) propOrNull("deps.jei")?.takeIf { jeiMc != null }?.let { run("mezz.jei:jei-$jeiMc-fabric:$it") { isTransitive = false } }
    if ("jei" !in skippedPeers) propOrNull("deps.jei_config")?.takeIf { jeiMc != null }?.let { run("net.mezzdev.config:mezz_config-$jeiMc-fabric:$it") { isTransitive = false } }
    if ("jei" !in skippedPeers) propOrNull("deps.jei_config_gui")?.takeIf { jeiMc != null }?.let { run("net.mezzdev.config:mezz_config_gui-$jeiMc-fabric:$it") { isTransitive = false } }
    if ("rei" !in skippedPeers) propOrNull("deps.rei")?.let { run("me.shedaniel:RoughlyEnoughItems-fabric:$it") { isTransitive = false } }
    if ("rei" !in skippedPeers) propOrNull("deps.rei_cloth")?.let { run("me.shedaniel.cloth:cloth-config-fabric:$it") { isTransitive = false } }
    if ("rei" !in skippedPeers) propOrNull("deps.rei_architectury")?.let { run("dev.architectury:architectury-fabric:$it") { isTransitive = false } }
    if ("jade" !in skippedPeers) propOrNull("deps.jade")?.let { run("maven.modrinth:jade:$it") { isTransitive = false } }
    val ccMc = propOrNull("deps.cc_mc")
    if ("cc" !in skippedPeers) propOrNull("deps.cc")?.takeIf { ccMc != null }?.let { run("cc.tweaked:cc-tweaked-$ccMc-fabric:$it") { isTransitive = false } }
}
// `-Pgemrender.run=true` adds GemRender to the client run alone: the gemrender.dir jar, else the deps.gemrender file.
// Fabric Loader remaps it there, and loads the Flywheel it nests.
val gemRenderMods: Configuration by configurations.creating { isTransitive = false }
if (modern && propOrNull("gemrender.run") == "true") {
    val gemRender = localGemRender ?: propOrNull("deps.gemrender")?.let { "curse.maven:gemrender-1735539:$it" }
    if (gemRender != null) dependencies { add(gemRenderMods.name, gemRender) }
    else logger.warn("gemrender.run: no GemRender jar for ${project.name}, set gemrender.dir and gemrender.version")
}
if (modern) for (run in listOf("client", "server")) {
    val modsDir = layout.projectDirectory.dir("runs/$run/mods")
    val mods = if (run == "client") files(peerMods, gemRenderMods) else files(peerMods)
    val sync = tasks.register("syncPeerMods${run.replaceFirstChar { it.uppercase() }}") {
        inputs.files(mods)
        outputs.dir(modsDir)
        doLast { project.sync { from(mods); into(modsDir) } }
    }
    tasks.matching { it.name == "run${run.replaceFirstChar { it.uppercase() }}" }.configureEach { dependsOn(sync) }
}

dependencies {
    // Nullness annotations. NeoForge ships jspecify transitively on 26.1 but not on older versions,
    // so declare it explicitly: it is an annotations-only jar with no runtime component, safe on every
    // target, and keeps @Nullable usable in shared code across the whole matrix.
    compileOnly("org.jspecify:jspecify:1.0.0")

    // JEI, compile-only and per-node optional: the facade in dev.golem.core.jei exists to hide the
    // 19.x/29.x API split from consumers, so this library has to see whichever line the node targets.
    // A node that declares no coordinates compiles the facade out entirely (the `jei` constant).
    val jeiMc = (findProperty("deps.jei_mc") as String?)?.takeIf { it.isNotBlank() }
    val jeiVer = (findProperty("deps.jei") as String?)?.takeIf { it.isNotBlank() }
    if (jeiMc != null && jeiVer != null) compileOnly("mezz.jei:jei-$jeiMc-common-api:$jeiVer")

    // GemRender, an optional client peer: dev.golem.core.gemrender instances gem-declared machines through the
    // Flywheel it carries. CurseForge jars are compiled against, never shipped.
    val gemConfig = if (obfuscated) "modCompileOnly" else "compileOnly"
    if (localGemRender != null) gemConfig(localGemRender)
    else (findProperty("deps.gemrender") as String?)?.takeIf { it.isNotBlank() }?.let {
        gemConfig("curse.maven:gemrender-1735539:$it")
    }
    (findProperty("deps.gemrender_flywheel") as String?)?.takeIf { it.isNotBlank() }?.let {
        (if (obfuscated) "modCompileOnly" else "compileOnly")(it)
    }

    // REI, compile-only and per-node optional, like JEI: the adapter in dev.golem.core.rei feeds a mod's neutral
    // viewer declarations (dev.golem.core.viewer) to REI 12/16/26. Fabric REI jars are intermediary-mapped below 26.1.
    // Its POM's Fabric Loader / Fabric API are left out: the node declares its own.
    (findProperty("deps.rei") as String?)?.takeIf { it.isNotBlank() }?.let { rei ->
        (if (obfuscated) "modCompileOnly" else "compileOnly")("me.shedaniel:RoughlyEnoughItems-api-fabric:$rei") {
            exclude(group = "net.fabricmc")
            exclude(group = "net.fabricmc.fabric-api")
        }
        // REI 26's Fabric POM lists Cloth Config and Architectury at runtime scope; REI's API types name theirs
        // (Point, Rectangle, FluidStack), so the compile classpath needs them as well.
        for (dep in listOfNotNull(
            (findProperty("deps.rei_cloth") as String?)?.takeIf { it.isNotBlank() }?.let { "me.shedaniel.cloth:cloth-config-fabric:$it" },
            (findProperty("deps.rei_architectury") as String?)?.takeIf { it.isNotBlank() }?.let { "dev.architectury:architectury-fabric:$it" },
        )) (if (obfuscated) "modCompileOnly" else "compileOnly")(dep) {
            exclude(group = "net.fabricmc")
            exclude(group = "net.fabricmc.fabric-api")
        }
    }

    // EMI, compile-only and per-node optional (see the NeoForge buildscript); intermediary-mapped.
    (findProperty("deps.emi") as String?)?.takeIf { it.isNotBlank() }?.let {
        (if (obfuscated) "modCompileOnly" else "compileOnly")("maven.modrinth:emi:$it") { isTransitive = false }
    }

    // Jade, compile-only and per-node optional (see the NeoForge buildscript); intermediary-mapped below 26.1.
    (findProperty("deps.jade") as String?)?.takeIf { it.isNotBlank() }?.let {
        (if (obfuscated) "modCompileOnly" else "compileOnly")("maven.modrinth:jade:$it") { isTransitive = false }
    }

    // Applied Energistics 2, compile-only and per-node optional (see the NeoForge buildscript); 1.20.1 only.
    (findProperty("deps.ae2") as String?)?.takeIf { it.isNotBlank() }?.let {
        (if (obfuscated) "modCompileOnly" else "compileOnly")("maven.modrinth:ae2:$it") { isTransitive = false }
    }

    // KubeJS 6, compile-only and per-node optional (see the NeoForge buildscript); intermediary-mapped below 26.1.
    // KubeJS 6's API names Rhino's and Architectury's types; the node declares its own Fabric Loader / Fabric API.
    (findProperty("deps.kubejs") as String?)?.takeIf { it.isNotBlank() }?.let { kubejs ->
        for (dep in listOfNotNull(
            "dev.latvian.mods:kubejs-fabric:$kubejs",
            "dev.latvian.mods:rhino-fabric:${prop("deps.kubejs_rhino")}",
            (findProperty("deps.kubejs_architectury") as String?)?.takeIf { it.isNotBlank() }?.let { "dev.architectury:architectury-fabric:$it" },
        )) (if (obfuscated) "modCompileOnly" else "compileOnly")(dep) { isTransitive = false }
    }

    // CC: Tweaked, compile-only and per-node optional: dev.golem.core.computer registers peripherals with the
    // loader's lookup (NeoForge capability, Forge provider, Fabric BlockApiLookup). The peripheral API itself
    // (core-api) is the same on every node. A node without coordinates compiles the facade out.
    val ccMc = (findProperty("deps.cc_mc") as String?)?.takeIf { it.isNotBlank() }
    val ccVer = (findProperty("deps.cc") as String?)?.takeIf { it.isNotBlank() }
    if (ccMc != null && ccVer != null) {
        // core-api names no Minecraft type, so it needs no remapping; FabricPeripherals reaches CC's lookup by its
        // id rather than through the fabric-api jar, which Loom 1.16 refuses to remap on 1.20.1/1.21.1 (that jar
        // was built with Loom 1.17).
        compileOnly("cc.tweaked:cc-tweaked-$ccMc-core-api:$ccVer") { isTransitive = false }
    }
}

// Plain-JVM unit tests. The data backends are pure logic over CompoundTag/NbtOps and need no game
// bootstrap, which makes them the one part of the compat layer that is cheaply testable off-thread.
dependencies {
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    dependsOn(tasks.named("stonecutterGenerateTest"))
    testLogging { events("passed", "failed", "skipped") }
}

// The uploaded copy of this node's jar, without the test harness.
apply(from = rootProject.file("gradle/release-jar.gradle.kts"))

// Identical inputs give byte-identical archives (no entry timestamps, a fixed entry order), so a node rebuilt from
// unchanged sources, from this checkout or any composite that includes it, leaves its jars as they were.
tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

apply(from = rootProject.file("gradle/gemrender-api.gradle.kts"))
apply(from = rootProject.file("gradle/mod/mixin-validation.gradle.kts"))
// Launch capture for the in-game harness (harness.json, harness/scenarios); inert without -Pharness.spec.
apply(from = rootProject.file("gradle/mod/harness-spec.gradle.kts"))

// Credits and links in the loader metadata, from the mod.* properties.
apply(from = rootProject.file("gradle/mod/mod-metadata.gradle.kts"))
// Modrinth + CurseForge upload of this node's jar; run every node with the root `publishAllMods`.
apply(from = rootProject.file("gradle/mod/publish.gradle.kts"))

tasks.jar {
    from(files(rootProject.file("LICENSE"), rootProject.file("LICENSE.LESSER"), rootProject.file("CREDITS.txt"))) { rename { "${it}_${prop("mod.id")}" } }
}
