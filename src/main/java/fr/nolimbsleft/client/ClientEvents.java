package fr.nolimbsleft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.body.BodyView;
import fr.nolimbsleft.client.camera.Quake;
import fr.nolimbsleft.client.camera.VictimCamera;
import fr.nolimbsleft.client.config.SettingsScreen;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.mob.GolemStance;
import fr.nolimbsleft.client.mob.SpiderStance;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.client.gore.BloodRenderer;
import fr.nolimbsleft.client.gore.BodyLooks;
import fr.nolimbsleft.client.gore.Decapitations;
import fr.nolimbsleft.client.gore.HeadRenderer;
import fr.nolimbsleft.client.gore.PowderSpill;
import fr.nolimbsleft.client.gore.SplitRemains;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.client.dev.DevAutoTest;
import net.minecraft.client.Minecraft;

//? if >=26.1 {
/*import fr.nolimbsleft.client.render.ClientTime;
import fr.nolimbsleft.client.render.mc26.SubmitTarget;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;
*///?} else {
import fr.nolimbsleft.client.render.WorldView;
import fr.nolimbsleft.client.render.mc1.WorldTarget;
import net.minecraft.client.Camera;
import org.jetbrains.annotations.Nullable;
//?}

/**
 * Every client hook of the mod, whatever the loader: ticks, world rendering, logout. Called by the
 * loader's glue ({@code fr.nolimbsleft.platform.<loader>}) and by the client mixins
 * ({@code fr.nolimbsleft.mixin.client}). It only dispatches to the other classes.
 *
 * <p>The rendering hooks differ by generation: before 26.1 the game draws as it goes (into
 * {@code MultiBufferSource}s), since it first describes the frame to a {@code SubmitNodeCollector} and
 * draws it afterwards. Each generation has its own entry point, thin, that hands the common code what
 * it draws into (a {@code DrawTarget}).
 */
public final class ClientEvents {

    //? if <26.1 {
    private static final WorldTarget WORLD = new WorldTarget();
    //?}

    private ClientEvents() {}

    // --- Ticks ---

    public static void onClientTickStart() {
        GrabClient.tickInput(Minecraft.getInstance());
        BodyView.tick(Minecraft.getInstance());
        SettingsScreen.openOnKey(Minecraft.getInstance());
    }

    public static void onClientTickEnd() {
        GolemStance.tick(Minecraft.getInstance());
        GrabClient.tick(Minecraft.getInstance());
        Quake.tick(Minecraft.getInstance());
        VictimCamera.tick(Minecraft.getInstance());
        Corpses.tick(Minecraft.getInstance());
        Decapitations.tick(Minecraft.getInstance());
        Blood.tick(Minecraft.getInstance());
        PowderSpill.tick(Minecraft.getInstance());
        SplitRemains.tick(Minecraft.getInstance());
        DevAutoTest.tick();
    }

    // --- World rendering ---

    //? if >=26.1 {
    /*// The world's entities have been submitted (mc26.LevelRendererMixin): what the mod draws in the
    // world is submitted now, to the same collector, in world - camera coordinates.
    public static void onWorldEntitiesSubmitted(SubmitNodeCollector collector, PoseStack poseStack) {
        SubmitTarget target = new SubmitTarget(collector);
        Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        float partialTick = ClientTime.partialTick();
        HeadRenderer.draw(target, poseStack, camera, partialTick);
        SplitRemains.draw(target, poseStack, camera, partialTick);
        BloodRenderer.draw(target, poseStack, camera, partialTick);
    }
    *///?} else {
    /**
     * The world's entities have been rendered: what the mod draws in the world is drawn now, in world -
     * camera coordinates. The camera's rotation is in RenderSystem's model-view since 1.20.5, before only
     * in {@code levelPose}, the level's PoseStack.
     */
    public static void onAfterEntities(Camera camera, float partialTick, @Nullable PoseStack levelPose) {
        PoseStack view = WorldView.newPoseStack(levelPose);
        HeadRenderer.draw(WORLD, view, camera.getPosition(), partialTick);
        SplitRemains.draw(WORLD, view, camera.getPosition(), partialTick);
        BloodRenderer.draw(WORLD, view, camera.getPosition(), partialTick);
        WORLD.flush();
    }
    //?}

    // --- Connection ---

    public static void onLoggingOut() {
        LimbPresence.clear();
        Corpses.clear();
        Blood.clear();
        PowderSpill.clear();
        Decapitations.clear();
        SplitRemains.clear();
        TearEffects.clear();
        GrabClient.clear();
        GolemStance.clear();
        VictimCamera.clear();
        BodyLooks.clear();
        SpiderStance.clear();
    }
}
