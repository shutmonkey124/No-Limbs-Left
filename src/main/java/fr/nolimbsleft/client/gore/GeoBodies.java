package fr.nolimbsleft.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.gore.mc1.Stumps;
import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.mob.mc1.MobParts;
import fr.nolimbsleft.client.render.ComposedCube;
import fr.nolimbsleft.client.render.ModelFace;
import fr.nolimbsleft.client.render.mc1.BufferTarget;
import fr.nolimbsleft.client.render.mc1.EntityFrame;
import fr.nolimbsleft.limb.HostileRig;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtils;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Client-only bridge. The shared GeckoLib skeleton is never edited. Keep a rest-pose
 * copy for grabs, corpses, split meshes and drops, while the original runs its own animations. */
public final class GeoBodies {
    private static final Map<HostileRig, GeoBodies> CACHE = new EnumMap<>(HostileRig.class);
    private final WeakReference<GeoBone> source;
    private final HostileRig rig;
    private final Map<Limb,List<ModelPart.Cube>> boxes = new EnumMap<>(Limb.class);
    private final List<ModelPart.Cube> torso = new ArrayList<>();
    private final Map<Limb,List<TornMesh.Quad>> skin = new EnumMap<>(Limb.class);
    private final MobParts parts;
    private final List<TornMesh.Quad> chest;
    private BodyShape shape;

    private GeoBodies(HostileRig rig, GeoBone root) {
        this.rig = rig;
        source = new WeakReference<>(root);
        for (Limb limb : Limb.values()) boxes.put(limb, new ArrayList<>());
        collect(root, null, new PoseStack());
        parts = new MobParts(null, part(Limb.HEAD), make(torso, new Vector3f()), part(Limb.RIGHT_ARM),
                part(Limb.LEFT_ARM), part(Limb.RIGHT_LEG), part(Limb.LEFT_LEG), null, null);
        chest = ModelShapes.quads(parts.body());
        for (Limb limb : Limb.values()) skin.put(limb, ModelShapes.quads(parts.part(limb)));
    }

    private ModelPart part(Limb limb) {
        return make(boxes.get(limb), rig.pivot(limb));
    }

    private static ModelPart make(List<ModelPart.Cube> cubes, Vector3fc pivot) {
        ModelPart part = new ModelPart(cubes, Map.of());
        part.setInitialPose(PartPose.offset(pivot.x(), pivot.y(), pivot.z()));
        part.resetPose();
        return part;
    }

    private void collect(GeoBone bone, Limb parent, PoseStack stack) {
        Limb limb = rig.branch(bone.getName());
        if (limb == null) limb = parent;
        stack.pushPose();
        var rest = bone.getInitialSnapshot();
        if (rest != null) {
            RenderUtils.translateToPivotPoint(stack, bone);
            stack.mulPose(new org.joml.Quaternionf().rotationZYX(rest.getRotZ(),rest.getRotY(),rest.getRotX()));
            RenderUtils.translateAwayFromPivotPoint(stack, bone);
        }
        for (GeoCube cube : bone.getCubes()) {
            stack.pushPose();
            RenderUtils.translateToPivotPoint(stack, cube);
            RenderUtils.rotateMatrixAroundCube(stack, cube);
            RenderUtils.translateAwayFromPivotPoint(stack, cube);
            ComposedCube mapped = convert(stack.last().pose(), cube, limb == null ? new Vector3f() : rig.pivot(limb));
            if (mapped != null) {
                List<ModelPart.Cube> group = limb == null ? torso : boxes.get(limb);
                // Shoulder armour may precede the arm in the model. The first cube defines the wound.
                String name = bone.getName();
                if (name.equals("left_arm") || name.equals("right_arm") || name.equals("left_arm2") || name.equals("h_head")) {
                    if (cube == bone.getCubes().get(0)) group.add(0, mapped);
                    else group.add(mapped);
                } else group.add(mapped);
            }
            stack.popPose();
        }
        for (GeoBone child : bone.getChildBones()) collect(child, limb, stack);
        stack.popPose();
    }

    /** GeckoLib uses blocks and Y up. NoLimbsLeft uses pixels, X and Y flipped. */
    private static ComposedCube convert(Matrix4f matrix, GeoCube cube, Vector3fc pivot) {
        List<ModelFace> faces = new ArrayList<>(6);
        Vector3f lo = new Vector3f(Float.MAX_VALUE), hi = new Vector3f(-Float.MAX_VALUE);
        for (GeoQuad q : cube.quads()) {
            if (q == null || q.vertices().length != 4) continue;
            float[][] corners = new float[4][];
            for (int i=0; i<4; i++) {
                GeoVertex vertex = q.vertices()[i];
                Vector3f p = matrix.transformPosition(new Vector3f(vertex.position())).mul(-16,-16,16).add(0,24,0).sub(pivot);
                lo.min(p);
                hi.max(p);
                corners[i] = new float[]{p.x,p.y,p.z,vertex.texU(),vertex.texV()};
            }
            Vector3f normal = matrix.transformDirection(new Vector3f(q.normal())).mul(-1,-1,1);
            if (normal.lengthSquared() > 0) faces.add(new ModelFace(corners, normal.normalize()));
        }
        if (faces.isEmpty()) return null;
        return new ComposedCube(lo.x,lo.y,lo.z,hi.x-lo.x,hi.y-lo.y,hi.z-lo.z,faces);
    }

    /** Keep all children (fingers, claws, hammer, etc.). Cut only the shoulder or hip box.
     * Interpolate UVs at each new edge and triangulate polygons as degenerate quads. */
    private List<TornMesh.Quad> detached(Limb limb) {
        List<TornMesh.Quad> result = new ArrayList<>();
        float cut = shape.limb(limb).tearY(limb);
        int primary = ((ComposedCube)boxes.get(limb).get(0)).faces().size();
        for (TornMesh.Quad face : skin.get(limb)) {
            if (primary-- <= 0) {
                result.add(face);
                continue;
            }
            List<float[]> poly = new ArrayList<>(5);
            float[] a = face.corners()[3];
            for (float[] b : face.corners()) {
                if ((a[1] >= cut) != (b[1] >= cut)) {
                    float t = (cut-a[1])/(b[1]-a[1]);
                    float[] edge = new float[5];
                    for (int i=0; i<5; i++) edge[i] = a[i] + (b[i]-a[i])*t;
                    poly.add(edge);
                }
                if (b[1] >= cut) poly.add(b);
                a = b;
            }
            if (poly.size() == 4) result.add(new TornMesh.Quad(poly.toArray(float[][]::new),face.normal(),-1));
            else for (int i=2; i<poly.size(); i++) result.add(new TornMesh.Quad(
                    new float[][]{poly.get(0),poly.get(i-1),poly.get(i),poly.get(i)},face.normal(),-1));
        }
        return List.copyOf(result);
    }

    public static boolean root(HostileRig rig, GeoBone root, EntityFrame frame, PoseStack stack,
                               MultiBufferSource buffers, boolean layer, int light, int overlay) {
        LivingEntity entity = frame.entity();
        if (SplitRemains.hides(entity)) return true;
        GeoBodies model = CACHE.get(rig);
        if (model == null || model.source.get() != root) {
            model = new GeoBodies(rig, root);
            CACHE.put(rig, model);
            BodyShape base = ModelShapes.of(model.parts.body(), model.parts::part);
            if (base != null) {
                model.shape = base.of(frame.mob().kind());
                for (Limb limb : Limb.LIMBS) model.shape.segments.put(limb, model.detached(limb));
            }
        }
        if (model.shape == null) return false;
        boolean held = GrabPose.heldFrame(frame) != null || frame.body().isCorpse();
        if (layer) return held;
        ResourceLocation texture = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity).getTextureLocation(entity);
        BodyLooks.record(entity.getUUID(), texture, model.shape);
        NeckPlaces.record(entity.getUUID(), model.parts.head().y, model.shape.head().minY(), model.shape.crown());
        if (!held || entity.isInvisible()) return false;
        model.draw(frame, stack, buffers, texture, light, overlay);
        return true;
    }

    /** Emit after the main pass so switching render types cannot interrupt GeckoLib's vertex buffer. */
    public static void wounds(HostileRig rig, GeoBone root, EntityFrame frame, PoseStack stack,
                              MultiBufferSource buffers, int light, int overlay) {
        GeoBodies model = CACHE.get(rig);
        if (model == null || model.shape == null || model.source.get() != root || GrabPose.heldFrame(frame) != null
                || SplitRemains.hides(frame.entity())) return;
        model.woundsAt(root, frame, stack, new BufferTarget(buffers), light, overlay);
    }

    private void woundsAt(GeoBone bone, EntityFrame frame, PoseStack stack, BufferTarget target, int light, int overlay) {
        Limb limb = rig.branch(bone.getName());
        if (limb != null && (frame.mob().isPresent(limb) || bone.getName().startsWith("armor_"))) return;
        stack.pushPose();
        try {
            RenderUtils.prepMatrixForBone(stack,bone);
            if (limb == null) {
                for (GeoBone child : bone.getChildBones()) woundsAt(child, frame, stack, target, light, overlay);
                return;
            }
            Vector3fc pivot = rig.pivot(limb);
            stack.translate(-pivot.x()/16f,(24-pivot.y())/16f,pivot.z()/16f);
            stack.scale(-1,-1,1);
            boolean gore = shape.kind().bleeds() && fr.nolimbsleft.client.ClientConfig.gore();
            TornMesh mesh = TornMesh.of(limb,shape,frame.mob().variantSeed(),TornMesh.Part.STUMP,gore);
            var texture = BodyLooks.of(frame.mob().owner()).texture();
            var wound = RenderType.entityCutoutNoCull(BloodLook.of(shape.kind()).gore());
            GoreQuads.drawClosed(target, stack, RenderType.entityTranslucent(texture), mesh.quads(TornMesh.Layer.SKIN), light, overlay);
            GoreQuads.drawClosed(target, stack, wound, mesh.quads(TornMesh.Layer.BREAK), light, overlay);
            if (gore) GoreQuads.drawClosed(target, stack, wound, mesh.quads(TornMesh.Layer.GORE), light, overlay);
        } finally {
            stack.popPose();
        }
    }

    private void draw(EntityFrame frame, PoseStack stack, MultiBufferSource buffers, ResourceLocation texture, int light, int overlay) {
        stack.pushPose();
        try {
            GrabPose.tilt(frame, stack);
            stack.translate(0,1.5,0);
            stack.scale(-1,-1,1);
            GrabPose.poseHeld(parts::part, frame);
            GrabPose.poseCorpse(parts::part, parts.body(), frame);
            frame.body().posed(parts::part, parts.body());
            Stumps.submitMob(frame, frame.mob(), parts, parts, shape, texture, stack, buffers, light);
            boolean split = GrabPose.split(frame) != null;
            if (SplitRemains.hides(frame.entity())) return;
            var target = new BufferTarget(buffers);
            RenderType type = RenderType.entityCutoutNoCull(texture);
            if (!split) drawPart(parts.body(), chest, stack, target, type, light, overlay);
            var tear = GrabPose.limbTear(frame);
            for (Limb limb : Limb.values()) {
                if (!frame.mob().isPresent(limb) || (split && limb.isHead())) continue;
                if (tear != null && tear.isOpen() && tear.limb() == limb) continue;
                drawPart(parts.part(limb), skin.get(limb), stack, target, type, light, overlay);
            }
        } finally {
            GrabPose.restore(frame);
            stack.popPose();
        }
    }

    private static void drawPart(ModelPart part, List<TornMesh.Quad> faces, PoseStack stack,
                                 BufferTarget target, RenderType type, int light, int overlay) {
        stack.pushPose();
        part.translateAndRotate(stack);
        GoreQuads.draw(target, stack, type, faces, light, overlay);
        stack.popPose();
    }
}
