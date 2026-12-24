package fr.nolimbsleft.client.gore.mc1;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.ClientConfig;
import fr.nolimbsleft.client.gore.BodyLooks;
import fr.nolimbsleft.client.gore.BodyShape;
import fr.nolimbsleft.client.gore.LimbTearRenderer;
import fr.nolimbsleft.client.gore.NeckTearRenderer;
import fr.nolimbsleft.client.gore.SplitRenderer;
import fr.nolimbsleft.client.gore.StumpRenderer;
import fr.nolimbsleft.client.grab.HeadTear;
import fr.nolimbsleft.client.grab.LimbTear;
import fr.nolimbsleft.client.grab.SplitPose;
import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.mob.mc1.MobLimbs;
import fr.nolimbsleft.client.mob.mc1.MobModels;
import fr.nolimbsleft.client.mob.mc1.MobParts;
import fr.nolimbsleft.client.pose.LimbPose;
import fr.nolimbsleft.client.pose.mc1.BentLimbs;
import fr.nolimbsleft.client.pose.mc1.LimbPoses;
import fr.nolimbsleft.client.render.DrawTarget;
import fr.nolimbsleft.client.render.mc1.BufferTarget;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import fr.nolimbsleft.limb.BodyKind;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.mixin.client.mc1.gore.AgeableListModelAccessor;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.PlayerModelPart;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

//? if >=1.20.2 {
import net.minecraft.client.resources.PlayerSkin;
//?}

/**
 * The stumps of a body's missing limbs (1.x), drawn by {@link StumpRenderer} from the body's
 * {@link EntityFrame}, into the entity's buffers ({@code mixin.client.mc1.LivingEntityRendererMixin}) once
 * vanilla has posed its model. Players ({@link #submit}), in the third person and in the first-person
 * body; mobs built like them ({@link #submitMob}), whose bone or wood shows no gore. A body being split in
 * half has its halves drawn instead ({@link SplitRenderer}), its stumps with them. Twin of {@code mc26.Stumps}.
 */
public final class Stumps {

    private Stumps() {}

    public static void submit(EntityFrame frame, PlayerModel<?> model, PoseStack poseStack, MultiBufferSource buffers, int light) {
        LimbPose pose = LimbPoses.of(frame);
        if (pose == null || frame.entity().isInvisible() || !(frame.entity() instanceof AbstractClientPlayer player)) return;
        SplitPose split = GrabPose.split(frame);
        if (split != null) {
            GrabPose.cut(frame, model);
            List<SplitRenderer.LimbPart> limbs = new ArrayList<>();
            for (Limb limb : Limb.LIMBS) {
                if (!pose.isPresent(limb)) continue;
                limbs.add(new SplitRenderer.LimbPart(limb, part(model, limb)));
                limbs.add(new SplitRenderer.LimbPart(limb, BentLimbs.outerLayer(model, limb)));
            }
            SplitRenderer.Body body = new SplitRenderer.Body(null, List.of(model.head, model.hat), List.of(model.body, model.jacket), limbs,
                    new SplitRenderer.Stumps(limb -> part(model, limb), pose::isPresent, BodyShape.player(slim(player)),
                            limb -> player.isModelPartShown(outerLayer(limb)), pose.variantSeed()),
                    texture(player), BodyKind.FLESH, ClientConfig.gore(), light, LivingEntityRenderer.getOverlayCoords(player, 0.0F));
            SplitRenderer.draw(body, split, player, poseStack, new BufferTarget(buffers));
            return;
        }
        BodyLooks.record(player.getUUID(), texture(player), BodyShape.player(slim(player)));
        StumpRenderer.Body body = new StumpRenderer.Body(null, model.body, limb -> part(model, limb), BodyShape.player(slim(player)), texture(player),
                limb -> player.isModelPartShown(outerLayer(limb)), ClientConfig.gore(), pose.variantSeed(), light,
                LivingEntityRenderer.getOverlayCoords(player, 0.0F), 1.0F, GrabPose.heldWeight(frame) > 0.0F,
                frame.body().lying());
        StumpRenderer.draw(body, pose.changesModel(), pose::isPresent, poseStack, new BufferTarget(buffers));
        tornLimb(frame, body, pose::isPresent, model, poseStack, new BufferTarget(buffers));
        tornNeck(frame, body, pose::isPresent, model, poseStack, new BufferTarget(buffers));
    }

    /**
     * {@code model}, something a body being split in half wears (its armour, a mob's outer clothes), has just
     * been drawn for {@code frame} without its head and torso: they are drawn cut apart like the body.
     */
    public static void submitWorn(EntityFrame frame, HumanoidModel<?> model, PoseStack poseStack, VertexConsumer buffer, int light, int overlay,
                                  int color) {
        SplitPose split = GrabPose.splitWorn(frame, model);
        if (split == null) return;
        LimbPose pose = LimbPoses.of(frame);
        List<SplitRenderer.LimbPart> limbs = new ArrayList<>();
        for (Limb limb : Limb.LIMBS) {
            if (pose != null ? !pose.isPresent(limb) : !frame.mob().isPresent(limb)) continue;
            limbs.add(new SplitRenderer.LimbPart(limb, part(model, limb)));
        }
        SplitRenderer.drawLayer(new SplitRenderer.Layer(null, List.of(model.head, model.hat), List.of(model.body), limbs), split, frame.entity(),
                frame.layerType, poseStack, buffer, light, overlay, color);
    }

    /**
     * A limb being torn off the held body, drawn in two pieces once its joint opens, in place of
     * {@code model}'s own, which is left out then ({@link GrabPose#hideTorn}).
     */
    private static void tornLimb(EntityFrame frame, StumpRenderer.Body body, Predicate<Limb> present, Object model, PoseStack poseStack, DrawTarget target) {
        LimbTear tear = GrabPose.limbTear(frame);
        if (tear == null || !tear.isOpen()) return;
        LimbTearRenderer.draw(body, tear, present.test(tear.limb()), GrabPose.heldWeight(frame), poseStack, target);
        GrabPose.drawnTorn(frame, model);
    }

    /** The neck of a head being torn off the held body, up to {@code model}'s own head, or what is left of it just after. */
    private static void tornNeck(EntityFrame frame, StumpRenderer.Body body, Predicate<Limb> present, Object model, PoseStack poseStack, DrawTarget target) {
        HeadTear tear = GrabPose.headTear(frame);
        if (tear == null) return;
        GrabPose.drawnNeck(frame, model);
        NeckTearRenderer.draw(body, tear, present.test(Limb.HEAD), GrabPose.headPull(frame), poseStack, target);
    }

    /** A mob's stumps, {@code model}'s parts {@code parts}, its look {@code shape} and {@code texture}. */
    public static void submitMob(EntityFrame frame, MobLimbs limbs, Object model, MobParts parts, BodyShape shape, ResourceLocation texture,
                                 PoseStack poseStack, MultiBufferSource buffers, int light) {
        if (frame.entity().isInvisible()) return;
        SplitPose split = GrabPose.split(frame);
        if (split != null) {
            List<ModelPart> head = new ArrayList<>(List.of(parts.head()));
            if (parts.outerLayer(Limb.HEAD) != parts.head()) head.add(parts.outerLayer(Limb.HEAD));
            // An illager's own arms, each with its half, not its crossed ones.
            ModelChanges uncrossed = MobModels.uncross(limbs, parts, null);
            List<SplitRenderer.LimbPart> limbParts = new ArrayList<>();
            for (Limb limb : Limb.LIMBS) {
                if (!limbs.isPresent(limb)) continue;
                limbParts.add(new SplitRenderer.LimbPart(limb, parts.part(limb)));
                if (parts.outerLayer(limb) != parts.part(limb)) limbParts.add(new SplitRenderer.LimbPart(limb, parts.outerLayer(limb)));
            }
            SplitRenderer.Body body = new SplitRenderer.Body(parts.root(), head, List.of(parts.body()), limbParts,
                    new SplitRenderer.Stumps(parts::part, limbs::isPresent, shape, limb -> false, limbs.variantSeed()), texture, limbs.kind(),
                    ClientConfig.gore(), light,
                    LivingEntityRenderer.getOverlayCoords(frame.entity(), 0.0F));
            SplitRenderer.draw(body, split, frame.entity(), poseStack, new BufferTarget(buffers));
            if (uncrossed != null) uncrossed.undo();
            return;
        }
        StumpRenderer.Body body = new StumpRenderer.Body(parts.root(), parts.body(), parts::part, shape, texture, limb -> false,
                ClientConfig.gore() && limbs.kind().bleeds(), limbs.variantSeed(), light, LivingEntityRenderer.getOverlayCoords(frame.entity(), 0.0F), 1.0F,
                GrabPose.heldWeight(frame) > 0.0F, frame.body().lying());
        poseStack.pushPose();
        if (parts.humanoid() != null && parts.humanoid().young) babyBody(parts.humanoid(), poseStack);
        StumpRenderer.draw(body, limbs.changesModel(), limbs::isPresent, poseStack, new BufferTarget(buffers));
        tornLimb(frame, body, limbs::isPresent, model, poseStack, new BufferTarget(buffers));
        tornNeck(frame, body, limbs::isPresent, model, poseStack, new BufferTarget(buffers));
        poseStack.popPose();
    }

    /**
     * The shape of {@code parts}' mob as its model draws it: a young model's head is shrunk less than its
     * body ({@code AgeableListModel.renderToBuffer}), so its severed head is grown to match.
     */
    public static BodyShape babyShape(MobParts parts, BodyShape shape) {
        HumanoidModel<?> model = parts.humanoid();
        if (model == null || !model.young) return shape;
        AgeableListModelAccessor baby = (AgeableListModelAccessor) model;
        float head = baby.nolimbsleft$scaleHead() ? 1.5F / baby.nolimbsleft$babyHeadScale() : 1.0F;
        return shape.scaled(1.0F, head * baby.nolimbsleft$babyBodyScale());
    }

    /** A young model's body is drawn smaller and lower ({@code AgeableListModel.renderToBuffer}): its stumps, and what the mod draws of it, with it. */
    public static void babyBody(HumanoidModel<?> model, PoseStack poseStack) {
        AgeableListModelAccessor baby = (AgeableListModelAccessor) model;
        float scale = 1.0F / baby.nolimbsleft$babyBodyScale();
        poseStack.scale(scale, scale, scale);
        poseStack.translate(0.0F, baby.nolimbsleft$bodyYOffset() / 16.0F, 0.0F);
    }

    private static ResourceLocation texture(AbstractClientPlayer player) {
        //? if >=1.20.2 {
        return player.getSkin().texture();
        //?} else {
        /*return player.getSkinTextureLocation();
        *///?}
    }

    private static boolean slim(AbstractClientPlayer player) {
        //? if >=1.20.2 {
        return player.getSkin().model() == PlayerSkin.Model.SLIM;
        //?} else {
        /*return "slim".equals(player.getModelName());
        *///?}
    }

    private static PlayerModelPart outerLayer(Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> PlayerModelPart.RIGHT_SLEEVE;
            case LEFT_ARM -> PlayerModelPart.LEFT_SLEEVE;
            case RIGHT_LEG -> PlayerModelPart.RIGHT_PANTS_LEG;
            case LEFT_LEG -> PlayerModelPart.LEFT_PANTS_LEG;
            case HEAD -> PlayerModelPart.HAT;
        };
    }

    private static ModelPart part(HumanoidModel<?> model, Limb limb) {
        return switch (limb) {
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
            case HEAD -> model.head;
        };
    }
}
