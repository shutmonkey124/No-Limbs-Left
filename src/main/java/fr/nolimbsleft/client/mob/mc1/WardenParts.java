package fr.nolimbsleft.client.mob.mc1;

import fr.nolimbsleft.client.gore.BodyLooks;
import fr.nolimbsleft.client.gore.BodyShape;
import fr.nolimbsleft.client.gore.ModelShapes;
import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import fr.nolimbsleft.client.render.mc1.ModelGeometry;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.limb.LimbBuild;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.model.WardenModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Vanilla animates a bone with a torso and two legs. The head and arms are children of the torso.
 * Keep that tree for ordinary draws. Supply independent parts to the grab, cut and corpse code,
 * sharing vanilla cubes, UVs and detail children but never traversing an arm or head twice.
 */
public final class WardenParts {
    private static final Map<ModelPart, WardenParts> CACHE = new WeakHashMap<>();
    private final MobParts vanilla;
    private final MobParts flat;

    private WardenParts(ModelPart bone, ModelPart body) {
        vanilla = new MobParts(bone, body.getChild("head"), body, body.getChild("right_arm"), body.getChild("left_arm"),
                bone.getChild("right_leg"), bone.getChild("left_leg"), null, null);
        Map<String, ModelPart> torsoChildren = new LinkedHashMap<>(ModelGeometry.children(body));
        torsoChildren.keySet().removeAll(List.of("head", "right_arm", "left_arm"));
        ModelPart chest = copy(body, torsoChildren, bone);
        Map<String, ModelPart> siblings = new LinkedHashMap<>();
        siblings.put("body", chest);
        for (Limb limb : Limb.values()) {
            ModelPart part = vanilla.part(limb);
            siblings.put(limb.id(), copy(part, ModelGeometry.children(part), (!limb.isArm() && !limb.isHead()) ? bone : chest));
        }
        flat = new MobParts(new ModelPart(List.of(), siblings), siblings.get("head"), chest,
                siblings.get("right_arm"), siblings.get("left_arm"), siblings.get("right_leg"), siblings.get("left_leg"), null, null);
    }

    private static ModelPart copy(ModelPart source, Map<String, ModelPart> details, ModelPart parent) {
        ModelPart result = new ModelPart(ModelGeometry.cubes(source), details);
        PartPose origin = parent.getInitialPose();
        PartPose pose = source.getInitialPose();
        result.setInitialPose(PartPose.offsetAndRotation(origin.x + pose.x, origin.y + pose.y, origin.z + pose.z,
                pose.xRot, pose.yRot, pose.zRot));
        result.resetPose();
        return result;
    }

    @Nullable
    private static WardenParts of(ModelPart root) {
        if (!root.hasChild("bone")) return null;
        ModelPart bone = root.getChild("bone");
        if (!bone.hasChild("body") || !bone.hasChild("right_leg") || !bone.hasChild("left_leg")) return null;
        ModelPart body = bone.getChild("body");
        if (!body.hasChild("head") || !body.hasChild("left_arm") || !body.hasChild("right_arm")) return null;
        return CACHE.computeIfAbsent(root, unused -> new WardenParts(bone, body));
    }

    /** Called once after vanilla setupAnim. Only the flat view is ever reposed by the mod. */
    @Nullable
    static MobParts prepare(WardenModel<?> model, EntityFrame frame) {
        WardenParts view = of(model.root());
        if (view == null) return null;
        boolean posing = frame.body().isCorpse() || GrabPose.heldWeight(frame) > 0 || GrabPose.split(frame) != null;
        frame.mob().posedWarden = posing ? view : null;
        ModelPart chest = view.flat.body();
        chest.resetPose();
        chest.skipDraw = view.vanilla.body().skipDraw;
        if (!posing) compose(view.vanilla.root(), view.vanilla.body(), chest);
        for (Limb limb : Limb.values()) {
            ModelPart part = view.flat.part(limb);
            part.resetPose();
            part.skipDraw = view.vanilla.part(limb).skipDraw;
            if (!posing) {
                ModelPart source = view.vanilla.part(limb);
                compose((!limb.isArm() && !limb.isHead()) ? view.vanilla.root() : chest, source, part);
                // StumpRenderer adds the shoulder turn itself.
                if (limb.isArm()) part.setRotation(source.xRot, source.yRot, source.zRot);
            }
        }
        return view.flat;
    }

    private static void compose(ModelPart parent, ModelPart source, ModelPart target) {
        Quaternionf rotation = new Quaternionf().rotationZYX(parent.zRot, parent.yRot, parent.xRot);
        Vector3f at = rotation.transform(new Vector3f(source.x, source.y, source.z)).add(parent.x, parent.y, parent.z);
        Vector3f angles = rotation.rotateZYX(source.zRot, source.yRot, source.xRot).getEulerAnglesZYX(new Vector3f());
        target.setPos(at.x, at.y, at.z);
        target.setRotation(angles.x, angles.y, angles.z);
    }

    @Nullable
    static MobParts drawing(WardenModel<?> model) {
        WardenParts view = of(model.root());
        if (view == null) return null;
        EntityFrame frame = EntityFrame.current();
        return frame != null && frame.mob().posedWarden == view ? view.flat : view.vanilla;
    }

    /** Each of the five emissive passes selects different parts through skipDraw on the vanilla tree. */
    @Nullable
    public static ModelPart posedRoot(Object model, EntityFrame frame) {
        WardenParts view = frame.mob().posedWarden;
        if (view == null || !(model instanceof WardenModel<?> warden) || view != of(warden.root())) return null;
        view.flat.body().skipDraw = view.vanilla.body().skipDraw;
        for (Limb limb : Limb.values()) view.flat.part(limb).skipDraw = view.vanilla.part(limb).skipDraw;
        return view.flat.root();
    }

    /** A tracking client can see a severed entity after its original owner has disappeared. */
    public static void ensureLook(SeveredLimb severed) {
        if (severed.build() != LimbBuild.WARDEN || BodyLooks.drawnShape(severed.owner()) != null) return;
        BodyLooks.record(severed.owner(), Fallback.TEXTURE, Fallback.SHAPE);
    }

    private static final class Fallback {
        static final ResourceLocation TEXTURE = ResourceLocation.tryParse("minecraft:textures/entity/warden/warden.png");
        static final MobParts PARTS = of(WardenModel.createBodyLayer().bakeRoot()).flat;
        static final BodyShape SHAPE = ModelShapes.of(PARTS.body(), PARTS::part);
    }
}
