package fr.nolimbsleft.client.gore.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.corpse.mc26.CorpseStates;
import fr.nolimbsleft.client.gore.BodyLooks;
import fr.nolimbsleft.client.gore.BodyShape;
import fr.nolimbsleft.client.gore.LimbTearRenderer;
import fr.nolimbsleft.client.gore.NeckTearRenderer;
import fr.nolimbsleft.client.gore.SplitRenderer;
import fr.nolimbsleft.client.gore.StumpRenderer;
import fr.nolimbsleft.client.grab.HeadTear;
import fr.nolimbsleft.client.grab.LimbTear;
import fr.nolimbsleft.client.grab.SplitPose;
import fr.nolimbsleft.client.grab.mc26.GrabPose;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.mob.mc26.MobLimbs;
import fr.nolimbsleft.client.mob.mc26.MobModels;
import fr.nolimbsleft.client.mob.mc26.MobParts;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.pose.mc26.LimbPoses;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.client.render.mc26.SubmitTarget;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerModelType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The stumps of a body's missing limbs (26.x), drawn by {@link StumpRenderer} from the body's render state,
 * submitted with the body's model ({@code mixin.client.mc26.gore.LivingEntityRendererMixin}) once vanilla
 * has posed it for its layers. Players and mannequins ({@link #submit}), in the third person and in the
 * first-person body; mobs built like them ({@link #submitMob}), whose bone or wood shows no gore. A body
 * being split in half has its halves drawn instead ({@link SplitRenderer}), its stumps with them.
 */
public final class Stumps {

    private Stumps() {}

    public static void submit(AvatarRenderState state, PlayerModel model, PoseStack poseStack, SubmitNodeCollector collector) {
        LimbPose pose = LimbPoses.of(state);
        if (state.isInvisible) return;
        SplitPose split = GrabPose.split(state);
        if (split != null) {
            GrabPose.cut(state, model);
            List<SplitRenderer.LimbPart> limbs = new ArrayList<>();
            for (Limb limb : Limb.LIMBS) if (pose.isPresent(limb)) limbs.add(new SplitRenderer.LimbPart(limb, part(model, limb)));
            SplitRenderer.Body body = new SplitRenderer.Body(model.root(), List.of(model.head), List.of(model.body), limbs,
                    new SplitRenderer.Stumps(limb -> part(model, limb), pose::isPresent, BodyShape.player(state.skin.model() == PlayerModelType.SLIM),
                            limb -> showsOuterLayer(state, limb), pose.variantSeed()),
                    state.skin.body().texturePath(),
                    BodyKind.FLESH, ClientConfig.gore(), state.lightCoords, LivingEntityRenderer.getOverlayCoords(state, 0.0F));
            SplitRenderer.draw(body, split, entity(state.id), poseStack, new SubmitTarget(collector));
            return;
        }
        BodyShape shape = BodyShape.player(state.skin.model() == PlayerModelType.SLIM);
        Entity player = entity(state.id);
        if (player != null) BodyLooks.record(player.getUUID(), state.skin.body().texturePath(), shape);
        StumpRenderer.Body body = new StumpRenderer.Body(model.root(), model.body, limb -> part(model, limb), shape, state.skin.body().texturePath(),
                limb -> showsOuterLayer(state, limb), ClientConfig.gore(), pose.variantSeed(), state.lightCoords,
                LivingEntityRenderer.getOverlayCoords(state, 0.0F), 1.0F, GrabPose.heldWeight(state) > 0.0F, CorpseStates.of(state).lying());
        StumpRenderer.draw(body, pose.changesModel(), pose::isPresent, poseStack, new SubmitTarget(collector));
        tornLimb(state, body, pose::isPresent, model, poseStack, new SubmitTarget(collector));
        tornNeck(state, body, pose::isPresent, model, poseStack, new SubmitTarget(collector));
    }

    /** {@code model}, something a player being split in half wears (armour, a cape), has just been drawn without its head and torso: cut apart like it. */
    public static void submitWorn(AvatarRenderState state, PlayerModel model, @Nullable RenderType type, PoseStack poseStack, VertexConsumer buffer,
                                  int light, int overlay, int color) {
        SplitPose split = GrabPose.splitWorn(state, model);
        if (split == null) return;
        LimbPose pose = LimbPoses.of(state);
        List<SplitRenderer.LimbPart> limbs = new ArrayList<>();
        for (Limb limb : Limb.LIMBS) if (pose.isPresent(limb)) limbs.add(new SplitRenderer.LimbPart(limb, part(model, limb)));
        SplitRenderer.drawLayer(new SplitRenderer.Layer(model.root(), List.of(model.head), List.of(model.body), limbs), split, entity(state.id), type,
                poseStack, buffer, light, overlay, color);
    }

    /**
     * A limb being torn off the held body, drawn in two pieces once its joint opens, in place of
     * {@code model}'s own, which is left out then ({@link GrabPose#hideTorn}).
     */
    private static void tornLimb(LivingEntityRenderState state, StumpRenderer.Body body, Predicate<Limb> present, Object model, PoseStack poseStack, DrawTarget target) {
        LimbTear tear = GrabPose.limbTear(state);
        if (tear == null || !tear.isOpen()) return;
        LimbTearRenderer.draw(body, tear, present.test(tear.limb()), GrabPose.heldWeight(state), poseStack, target);
        GrabPose.drawnTorn(state, model);
    }

    /** The neck of a head being torn off the held body, up to {@code model}'s own head, or what is left of it just after. */
    private static void tornNeck(LivingEntityRenderState state, StumpRenderer.Body body, Predicate<Limb> present, Object model, PoseStack poseStack, DrawTarget target) {
        HeadTear tear = GrabPose.headTear(state);
        if (tear == null) return;
        GrabPose.drawnNeck(state, model);
        NeckTearRenderer.draw(body, tear, present.test(Limb.HEAD), GrabPose.headPull(state), poseStack, target);
    }

    /**
     * A mob's stumps, {@code model}'s parts {@code parts}, its look {@code shape} and {@code texture}, its gore
     * drawn {@code scale} times its model's pixels (see {@code MobModels.submit}).
     */
    public static void submitMob(LivingEntityRenderState state, MobLimbs limbs, Model<?> model, MobParts parts, BodyShape shape, Identifier texture,
                                 float scale, PoseStack poseStack, SubmitNodeCollector collector) {
        if (state.isInvisible) return;
        SplitPose split = GrabPose.split(state);
        if (split != null) {
            // An illager's own arms, each with its half, not its crossed ones.
            ModelChanges uncrossed = MobModels.uncross(limbs, parts, null);
            List<SplitRenderer.LimbPart> limbParts = new ArrayList<>();
            for (Limb limb : Limb.LIMBS) if (limbs.isPresent(limb)) limbParts.add(new SplitRenderer.LimbPart(limb, parts.part(limb)));
            SplitRenderer.Body body = new SplitRenderer.Body(parts.root(), List.of(parts.head()), List.of(parts.body()), limbParts,
                    new SplitRenderer.Stumps(parts::part, limbs::isPresent, shape, limb -> false, limbs.variantSeed()), texture, limbs.kind(),
                    ClientConfig.gore(), state.lightCoords, LivingEntityRenderer.getOverlayCoords(state, 0.0F));
            SplitRenderer.draw(body, split, entity(limbs.entityId()), poseStack, new SubmitTarget(collector));
            if (uncrossed != null) uncrossed.undo();
            return;
        }
        StumpRenderer.Body body = new StumpRenderer.Body(parts.root(), parts.body(), parts::part, shape, texture, limb -> false,
                ClientConfig.gore() && limbs.kind().bleeds(), limbs.variantSeed(), state.lightCoords,
                LivingEntityRenderer.getOverlayCoords(state, 0.0F), scale, GrabPose.heldWeight(state) > 0.0F, CorpseStates.of(state).lying());
        StumpRenderer.draw(body, limbs.changesModel(), limbs::isPresent, poseStack, new SubmitTarget(collector));
        tornLimb(state, body, limbs::isPresent, model, poseStack, new SubmitTarget(collector));
        tornNeck(state, body, limbs::isPresent, model, poseStack, new SubmitTarget(collector));
    }

    /** This client's entity of {@code id}, if it has it. */
    @Nullable
    public static Entity entity(int id) {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? null : level.getEntity(id);
    }

    private static boolean showsOuterLayer(AvatarRenderState state, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> state.showRightSleeve;
            case LEFT_ARM -> state.showLeftSleeve;
            case RIGHT_LEG -> state.showRightPants;
            case LEFT_LEG -> state.showLeftPants;
            case HEAD -> state.showHat;
        };
    }

    private static ModelPart part(PlayerModel model, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
            case HEAD -> model.head;
        };
    }
}
