plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "1.21.1-neoforge"

// Conditions usable in the sources: `//? if fabric {`, `//? if forge && >=1.21 {`...
stonecutter parameters {
    val loader = current.project.substringAfter('-')
    properties {
        tags(current.version, loader)
    }
    // One constant per loader API, as in fr.nolimbsleft.platform.<api>: `neoforge` is NeoForge's own API
    // (1.21 and 26.x), `forge` Forge's (net.minecraftforge), which NeoForge 1.20.1 still has.
    val api = if (loader == "neoforge" && current.parsed < "1.20.2") "forge" else loader
    constants {
        match(api, "fabric", "neoforge", "forge")
    }
    // Pure renames of a version are applied to the whole source here rather than with a comment block
    // at every use. Anything that changes more than a name goes into a method or a version glue class.
    replacements {
        val mc26 = current.parsed >= "26.1"
        string(mc26) { replace("ResourceLocation", "Identifier") }
        string(mc26) { replace("net.minecraft.world.entity.vehicle.Boat;", "net.minecraft.world.entity.vehicle.boat.Boat;") }
        string(mc26) { replace("import net.minecraft.client.renderer.RenderType;", "import net.minecraft.client.renderer.rendertype.RenderType;") }
        string(mc26) { replace("import net.minecraft.Util;", "import net.minecraft.util.Util;") }
        string(mc26) { replace("Direction.getNearest(", "Direction.getApproximateNearest(") }
        string(mc26) { replace(".getMainCamera()", ".mainCamera()") }
        string(mc26) { replace("camera.getPosition()", "camera.position()") }
        string(mc26) { replace("camera.getEntity()", "camera.entity()") }
        string(mc26) { replace("InputConstants.Type.KEYSYM", "InputConstants.Type.KEYBOARD") }
        string(mc26) { replace("mc.gui.setOverlayMessage(", "mc.gui.hud.setOverlayMessage(") }
        string(mc26) { replace("minecraft.setScreen(", "minecraft.gui.setScreen(") }
        string(mc26) { replace("FMLEnvironment.dist", "FMLEnvironment.getDist()") }
        // Fabric API 26.x: key bindings are key mappings, payload registries are named by direction.
        string(mc26) { replace("net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper", "net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper") }
        string(mc26) { replace("KeyBindingHelper.registerKeyBinding(", "KeyMappingHelper.registerKeyMapping(") }
        string(mc26) { replace("PayloadTypeRegistry.playC2S()", "PayloadTypeRegistry.serverboundPlay()") }
        string(mc26) { replace("PayloadTypeRegistry.playS2C()", "PayloadTypeRegistry.clientboundPlay()") }
        string(mc26) { replace("PacketDistributor.sendToServer(", "net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(") }
        string(mc26) { replace("import net.minecraft.world.level.BlockAndTintGetter;", "import net.minecraft.client.renderer.block.BlockAndTintGetter;") }
        // Mobs moved into packages of their own (and the enderman lost its capital M).
        string(mc26) { replace("import net.minecraft.world.entity.animal.Chicken;", "import net.minecraft.world.entity.animal.chicken.Chicken;") }
        string(mc26) { replace("import net.minecraft.world.entity.animal.IronGolem;", "import net.minecraft.world.entity.animal.golem.IronGolem;") }
        string(mc26) { replace("import net.minecraft.client.model.IronGolemModel;", "import net.minecraft.client.model.animal.golem.IronGolemModel;") }
        string(mc26) { replace("import net.minecraft.world.entity.animal.horse.AbstractHorse;", "import net.minecraft.world.entity.animal.equine.AbstractHorse;") }
        string(mc26) { replace("import net.minecraft.world.entity.npc.AbstractVillager;", "import net.minecraft.world.entity.npc.villager.AbstractVillager;") }
        string(mc26) { replace("import net.minecraft.world.entity.npc.VillagerData;", "import net.minecraft.world.entity.npc.villager.VillagerData;") }
        string(mc26) { replace("import net.minecraft.world.entity.npc.Villager;", "import net.minecraft.world.entity.npc.villager.Villager;") }
        string(mc26) { replace("import net.minecraft.world.entity.npc.WanderingTrader;", "import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;") }
        string(mc26) { replace("import net.minecraft.world.entity.monster.EnderMan;", "import net.minecraft.world.entity.monster.Enderman;") }
        string(mc26) { replace("instanceof EnderMan)", "instanceof Enderman)") }
        string(mc26) { replace("import net.minecraft.world.entity.monster.Zombie;", "import net.minecraft.world.entity.monster.zombie.Zombie;") }
        string(mc26) { replace("import net.minecraft.world.entity.monster.Husk;", "import net.minecraft.world.entity.monster.zombie.Husk;") }
        string(mc26) { replace("import net.minecraft.world.entity.monster.AbstractSkeleton;", "import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;") }
        string(mc26) { replace("import net.minecraft.world.entity.monster.AbstractIllager;", "import net.minecraft.world.entity.monster.illager.AbstractIllager;") }
        string(mc26) { replace("import net.minecraft.world.entity.monster.Spider;", "import net.minecraft.world.entity.monster.spider.Spider;") }
        string(mc26) { replace("import net.minecraft.world.entity.monster.CaveSpider;", "import net.minecraft.world.entity.monster.spider.CaveSpider;") }
        string(mc26) { replace("import net.minecraft.client.model.SpiderModel;", "import net.minecraft.client.model.monster.spider.SpiderModel;") }
        // Projectiles moved into packages of their own; effects renamed.
        string(mc26) { replace("import net.minecraft.world.entity.projectile.SmallFireball;", "import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;") }
        string(mc26) { replace("import net.minecraft.world.entity.projectile.LargeFireball;", "import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;") }
        string(mc26) { replace("import net.minecraft.world.entity.projectile.WitherSkull;", "import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;") }
        string(mc26) { replace("import net.minecraft.world.entity.projectile.windcharge.WindCharge;", "import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;") }
        string(mc26) { replace("import net.minecraft.world.entity.projectile.AbstractArrow;", "import net.minecraft.world.entity.projectile.arrow.AbstractArrow;") }
        string(mc26) { replace("import net.minecraft.world.entity.projectile.Arrow;", "import net.minecraft.world.entity.projectile.arrow.Arrow;") }
        string(mc26) { replace("import net.minecraft.world.entity.projectile.ThrownTrident;", "import net.minecraft.world.entity.projectile.arrow.ThrownTrident;") }
        string(mc26) { replace("import net.minecraft.world.entity.projectile.Snowball;", "import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;") }
        string(mc26) { replace("import net.minecraft.world.entity.animal.Pufferfish;", "import net.minecraft.world.entity.animal.fish.Pufferfish;") }
        string(mc26) { replace("EntityType.LLAMA_SPIT", "net.minecraft.world.entity.EntityTypes.LLAMA_SPIT") }
        string(mc26) { replace("MobEffects.MOVEMENT_SLOWDOWN", "MobEffects.SLOWNESS") }
        string(mc26) { replace("MobEffects.DIG_SLOWDOWN", "MobEffects.MINING_FATIGUE") }
        string(mc26) { replace(".hurtMarked = true", ".needsSync = true") }
        // GUI drawing: the GuiGraphics passed to the HUD only describes the frame since 26.1.
        string(mc26) { replace("GuiGraphics", "GuiGraphicsExtractor") }
        string(mc26) { replace("FMLEnvironment.production", "FMLEnvironment.isProduction()") }
        // Drawing: entity render types and light coordinates moved, the camera's angles and two models renamed.
        string(mc26) { replace("RenderType.entityTranslucent(", "net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(") }
        // 26.x's entityCutout draws both sides, as entityCutoutNoCull did (entityCutout culled before).
        string(mc26) { replace("RenderType.entityCutoutNoCull(", "net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(") }
        string(mc26) { replace("LevelRenderer.getLightColor(", "net.minecraft.util.LightCoordsUtil.getLightCoords(") }
        string(mc26) { replace("camera.getXRot()", "camera.xRot()") }
        string(mc26) { replace("camera.getYRot()", "camera.yRot()") }
        string(mc26) { replace("import net.minecraft.client.model.PlayerModel;", "import net.minecraft.client.model.player.PlayerModel;") }
        string(mc26) { replace("import net.minecraft.client.model.IllagerModel;", "import net.minecraft.client.model.monster.illager.IllagerModel;") }
        string(mc26) { replace("import net.minecraft.client.model.VillagerModel;", "import net.minecraft.client.model.npc.VillagerModel;") }
        string(mc26) { replace("import net.minecraft.client.model.WitchModel;", "import net.minecraft.client.model.monster.witch.WitchModel;") }
    }
}
