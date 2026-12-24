package fr.nolimbsleft.client.mob.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.nolimbsleft.client.corpse.LeggedParts;
import fr.nolimbsleft.client.corpse.mc26.CorpseStates;
import fr.nolimbsleft.client.gore.BodyLooks;
import fr.nolimbsleft.client.gore.BodyShape;
import fr.nolimbsleft.client.gore.ModelShapes;
import fr.nolimbsleft.client.gore.NeckPlaces;
import fr.nolimbsleft.client.gore.SplitRenderer;
import fr.nolimbsleft.client.gore.mc26.Stumps;
import fr.nolimbsleft.client.grab.SplitPose;
import fr.nolimbsleft.client.grab.mc26.GrabPose;
import fr.nolimbsleft.client.mob.ModelChanges;
import fr.nolimbsleft.client.mob.SpiderParts;
import fr.nolimbsleft.client.mob.VillagerClothes;
import fr.nolimbsleft.client.pose.BodyBends;
import fr.nolimbsleft.client.render.Poses;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A mob that can lose its limbs, through its renderer's steps (26.x), called by the mixins of
 * {@code mixin.client.mc26.mob} and {@code mixin.client.mc26.gore.LivingEntityRendererMixin}: its limbs
 * and its grab taken once its state is extracted ({@link #extract}); laid down to crawl without legs
 * ({@link #lieDown}); posed held and its stumps submitted once vanilla posed its model ({@link #submit});
 * and, each time a model is drawn for it (its own, its armour's, its outer layers'), posed held again
 * and without its missing parts ({@link #draw}). The models are shared by every mob of a kind: a part
 * hidden for one is shown again right after it is drawn.
 */
public final class MobModels {

    /** The model's origin above its feet (model pixels). */
    private static final float MODEL_ORIGIN = 1.501F * 16.0F;

    /** How high a body lies that crawls, face down (model blocks); a robed one is thicker, its nose longer. */
    private static final float CRAWL_LIFT = 0.3F;
    private static final float ROBE_LIFT = 0.1F;
    /** From an arm's pivot to its hand, where an item is held (model pixels). */
    private static final float HAND_DOWN = 9.0F;
    private static final float HAND_FORWARD = -3.0F;

    private MobModels() {}

    /** {@code state} has just been extracted for {@code entity} (not a player), at {@code partialTick}. */
    public static void extract(LivingEntity entity, LivingEntityRenderState state, float partialTick) {
        CorpseStates.begin(entity, state, partialTick);
        MobLimbs.extract(entity, state, partialTick);
        if (MobLimbs.of(state).isActive()) GrabPose.extract(entity, state, partialTick);
        CorpseStates.place(state);
    }

    /**
     * After vanilla turned the model by its body's yaw: a mob without legs lies on its front, as a player
     * crawling does ({@code AvatarRenderer.setupRotations}), at its own size.
     */
    public static void lieDown(LivingEntityRenderState state, PoseStack poseStack) {
        SpiderModels.stand(state, poseStack);
        MobLimbs limbs = MobLimbs.of(state);
        if (GrabPose.heldFrame(state) == null) limbs.golemStance().lean(poseStack);
        if (!limbs.isCrawling()) return;
        poseStack.rotateDegrees(Axis.XP, -90.0F);
        float lift = state instanceof HumanoidRenderState ? CRAWL_LIFT : CRAWL_LIFT + ROBE_LIFT;
        poseStack.translate(0.0F, -1.0F * limbs.drawScale(), lift * limbs.drawScale());
    }

    /**
     * Vanilla has just posed {@code renderer}'s model for {@code state}: a held mob's limbs dangle, its
     * look is kept for the parts torn off it ({@link BodyLooks}), and its stumps are submitted. A baby
     * has a model of its own (a zombie's: its pixels as big as a grown one's, fewer of them) or a grown
     * one's parts shrunk (a small armour stand's): either way its gore is cut from its shape grown to a
     * grown body's size and drawn as small as the baby ({@code ageScale}), as its 1.x twin does.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void submit(LivingEntityRenderer renderer, LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        MobLimbs limbs = MobLimbs.of(state);
        if (!limbs.isActive()) return;
        Model<?> model = renderer.getModel();
        SpiderParts spider = SpiderParts.of(model);
        if (spider != null) SpiderModels.submit(renderer, spider, state, poseStack, collector);
        MobParts parts = MobParts.of(model);
        if (parts == null) return;
        float neck = parts.head().y;
        if (!CorpseStates.of(state).isCorpse()) limbs.golemStance().pose(parts::part);
        GrabPose.poseHeld(parts::part, state);
        LeggedParts legged = LeggedModels.of(model);
        if (legged != null) {
            CorpseStates.pose(legged, state);
            CorpseStates.of(state).posed(legged);
        } else {
            CorpseStates.pose(parts::part, parts.body(), state);
            CorpseStates.of(state).posed(parts::part, parts.body());
        }
        GrabPose.cut(state, model);
        BodyShape shape = ModelShapes.of(parts.body(), parts::part);
        if (shape == null) return;
        shape = shape.of(limbs.kind());
        float scale = state.ageScale;
        shape = shape.scaled(parts.body().xScale / scale, parts.head().xScale / scale);
        Identifier texture = renderer.getTextureLocation(state);
        if (state instanceof VillagerRenderState villager) texture = VillagerClothes.over(texture, villager.villagerData, villager.isBaby, renderer);
        BodyLooks.record(limbs.owner(), texture, shape);
        // A baby's pixels are as big as a grown body's: its neck's height, in a body's as small as it.
        NeckPlaces.record(limbs.owner(), MODEL_ORIGIN - (MODEL_ORIGIN - neck) / scale, shape.head().minY(), shape.crown());
        Stumps.submitMob(state, limbs, model, parts, shape, texture, scale, poseStack, collector);
    }

    /**
     * {@code model} is about to be drawn for {@code state}, vanilla's pose set: held, its limbs dangle;
     * its missing parts are hidden, and an illager missing an arm uncrosses its arms (the one left hangs
     * at its side). Returns what to {@link ModelChanges#undo} once it is drawn, or null if nothing changed.
     */
    @Nullable
    public static ModelChanges draw(Model<?> model, LivingEntityRenderState state) {
        MobLimbs limbs = MobLimbs.of(state);
        if (!limbs.isActive()) return null;
        SpiderParts spider = SpiderParts.of(model);
        if (spider != null) return SpiderModels.draw(spider, state);
        MobParts parts = MobParts.of(model);
        if (parts == null) return null;
        if (!CorpseStates.of(state).isCorpse()) limbs.golemStance().pose(parts::part);
        GrabPose.poseHeld(parts::part, state);
        LeggedParts legged = LeggedModels.of(model);
        if (legged != null) CorpseStates.pose(legged, state);
        else CorpseStates.pose(parts::part, parts.body(), state);
        // Split in half, the head and torso are drawn cut apart by the mod.
        ModelChanges changes = GrabPose.hideSplit(state, parts.head(), parts.body());
        if (uncrossesArms(state)) changes = uncross(limbs, parts, changes);
        changes = GrabPose.hideTorn(state, model, parts::part, changes);
        if (!limbs.changesModel()) return changes;
        if (changes == null) changes = new ModelChanges();
        for (Limb limb : Limb.values()) if (!limbs.isPresent(limb)) changes.hide(parts.part(limb));
        return changes;
    }

    /**
     * Whether the body of {@code state} has its arms apart, if it crosses them: held, they thrash like anyone's; dead, they lie as they
     * fell; crawling, they drag it along; and one alone cannot be crossed.
     */
    private static boolean uncrossesArms(LivingEntityRenderState state) {
        MobLimbs limbs = MobLimbs.of(state);
        return GrabPose.heldFrame(state) != null || CorpseStates.of(state).isCorpse() || limbs.isCrawling() || !limbs.isPresent(Limb.RIGHT_ARM) || !limbs.isPresent(Limb.LEFT_ARM);
    }

    /**
     * What a body that crosses its arms holds is drawn between them. With its arms apart, moves {@code poseStack}, in the space of
     * {@code model}'s body, to the hand of its right arm, or of the left one if that is gone, the item upright there as on the ground.
     * Returns whether the arms are apart.
     */
    public static boolean toHand(LivingEntityRenderState state, Model<?> model, PoseStack poseStack) {
        MobParts parts = uncrossesArms(state) ? MobParts.of(model) : null;
        if (parts == null || parts.crossedArms() == null) return false;
        Limb arm = MobLimbs.of(state).isPresent(Limb.RIGHT_ARM) ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
        if (parts.root() != null) parts.root().translateAndRotate(poseStack);
        parts.part(arm).translateAndRotate(poseStack);
        BodyBends bends = CorpseStates.of(state).bends();
        if (bends != null) bends.toForearm(arm, poseStack);
        poseStack.translate((arm.isRight() ? -1.0F : 1.0F) / 16.0F, HAND_DOWN / 16.0F, HAND_FORWARD / 16.0F);
        Poses.rotateDegrees(poseStack, Axis.XP, 180.0F);
        return true;
    }

    /** Shows an illager's own two arms in place of its crossed ones, if they are, adding to {@code changes}. */
    @Nullable
    public static ModelChanges uncross(MobLimbs limbs, MobParts parts, @Nullable ModelChanges changes) {
        ModelPart crossed = parts.crossedArms();
        if (crossed == null || !crossed.visible) return changes;
        if (changes == null) changes = new ModelChanges();
        changes.hide(crossed);
        for (Limb arm : new Limb[] {Limb.RIGHT_ARM, Limb.LEFT_ARM}) if (limbs.isPresent(arm)) changes.show(parts.part(arm));
        return changes;
    }

    /** {@code model} has just been drawn: if it is something a mob being split in half wears, its head and torso, left out, are drawn cut apart. */
    public static void drawWorn(Model<?> model, LivingEntityRenderState state, @Nullable RenderType type, PoseStack poseStack, VertexConsumer buffer,
                                int light, int overlay, int color) {
        MobLimbs limbs = MobLimbs.of(state);
        SplitPose split = limbs.isActive() ? GrabPose.splitWorn(state, model) : null;
        MobParts parts = split == null ? null : MobParts.of(model);
        if (parts == null) return;
        List<SplitRenderer.LimbPart> limbParts = new ArrayList<>();
        for (Limb limb : Limb.LIMBS) if (limbs.isPresent(limb)) limbParts.add(new SplitRenderer.LimbPart(limb, parts.part(limb)));
        SplitRenderer.drawLayer(new SplitRenderer.Layer(parts.root(), List.of(parts.head()), List.of(parts.body()), limbParts), split,
                Stumps.entity(limbs.entityId()), type, poseStack, buffer, light, overlay, color);
    }
}
