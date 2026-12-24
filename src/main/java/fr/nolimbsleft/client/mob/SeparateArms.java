package fr.nolimbsleft.client.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.nolimbsleft.client.pose.LimbJoint;
import fr.nolimbsleft.client.render.ComposedCube;
import fr.nolimbsleft.client.render.ModelFace;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

//? if >=26.1 {
/*import fr.nolimbsleft.client.render.mc26.ModelGeometry;
*///?} else {
import fr.nolimbsleft.client.render.mc1.ModelGeometry;
//?}

/**
 * The two arms of a body vanilla only models with its arms crossed, in one block (a villager's, a wandering trader's, a witch's):
 * as an illager's, a sleeve ending in a hand, cut out of the texels its texture has. Hidden while the arms are crossed;
 * {@code MobModels} shows them instead otherwise. Held by the model itself ({@link Holder}, {@code mixin.client.VillagerModelMixin})
 * beside its own parts, and drawn by the mod after them ({@link #draw}).
 */
public final class SeparateArms {

    /** A model with such arms. */
    public interface Holder {
        SeparateArms nolimbsleft$separateArms();

        void nolimbsleft$setSeparateArms(SeparateArms arms);
    }

    /** What the hands are cut out of. */
    public enum Hands {
        /** The side of the head, by the jaw: bare skin no villager's clothes, hat or trade covers. */
        SKIN {
            @Override
            float[][] side(int index) {
                float left = index % 2 * 4.0F;
                return index < 2 ? rect(left, 14.0F, left + 4.0F, 18.0F) : rect(left == 0.0F ? 8.0F : 4.0F, 14.0F, left == 0.0F ? 4.0F : 0.0F, 18.0F);
            }

            @Override
            float[][] end() {
                return rect(0.0F, 14.0F, 4.0F, 18.0F);
            }
        },
        /** The crossed forearms, seen lengthwise: a wandering trader's cuffs, then its hands. */
        CUFFED {
            @Override
            float[][] side(int index) {
                boolean even = index % 2 == 0;
                float cuff = even ? 52.0F : 44.0F;
                float fingers = 48.0F;
                float left = even ? 46.0F : 42.0F;
                float right = even ? 42.0F : 46.0F;
                return new float[][] {{cuff, right}, {cuff, left}, {fingers, left}, {fingers, right}};
            }

            @Override
            float[][] end() {
                return rect(40.0F, 42.0F, 44.0F, 46.0F);
            }
        };

        /** The texels at the corners (as {@link #rect} orders them) of the hand's side {@code index}, going round from the outer one by the front. */
        abstract float[][] side(int index);

        /** The same of its end. */
        abstract float[][] end();
    }

    /** Arms 4 wide and 12 long, hung from an illager's shoulders. */
    private static final float SHOULDER_X = 5.0F;
    private static final float SHOULDER_Y = 2.0F;
    private static final float TOP = -2.0F;
    private static final float WIDTH = 4.0F;
    private static final float SLEEVE_LENGTH = 8.0F;
    private static final float HAND_LENGTH = 4.0F;
    private static final int SLEEVE_U = 44;
    private static final int SLEEVE_V = 22;
    private static final float TEXTURE_WIDTH = 64.0F;

    /** A baby's, since 26.x: 2 wide and 4 long, each sleeve with its own texels; its hands from its own head. */
    private static final float BABY_SHOULDER_X = 2.5F;
    private static final float BABY_SHOULDER_Y = 17.0F;
    private static final float BABY_TOP = -1.0F;
    private static final float BABY_WIDTH = 2.0F;
    private static final float BABY_SLEEVE_LENGTH = 3.0F;
    private static final float BABY_HAND_LENGTH = 1.0F;
    private static final int BABY_RIGHT_SLEEVE_U = 36;
    private static final int BABY_LEFT_SLEEVE_U = 16;
    private static final int BABY_SLEEVE_V = 15;
    private static final float BABY_HAND_V = 14.0F;

    /** How much an arm swings for its opposite leg's step, as an illager's. */
    private static final float ARM_SWING = 2.0F / 1.4F;
    /** Crawling, face down: the arms ahead, sweeping out by turns (radians), the head up. */
    private static final float CRAWL_REACH = -3.0F;
    private static final float CRAWL_IN = 0.2F;
    private static final float CRAWL_SWEEP = 0.8F;
    private static final float CRAWL_PACE = 0.6662F;
    private static final float CRAWL_HEAD = -Mth.PI / 4.0F;
    /** Drinking with one arm left: the hand at the mouth. */
    private static final float DRINK_RAISE = -1.9F;
    private static final float DRINK_IN = 0.45F;

    private final ModelPart right;
    private final ModelPart left;

    private SeparateArms(ModelPart right, ModelPart left) {
        this.right = right;
        this.left = left;
        for (ModelPart arm : List.of(right, left)) arm.visible = false;
    }

    /** A grown body's, in a texture {@code textureHeight} high. */
    public static SeparateArms grown(Hands hands, float textureHeight) {
        return new SeparateArms(grownArm(hands, textureHeight, true), grownArm(hands, textureHeight, false));
    }

    private static ModelPart grownArm(Hands hands, float textureHeight, boolean right) {
        float x = right ? 1.0F - WIDTH : -1.0F;
        float[][][] skin = {hands.end(), hands.side(0), hands.side(1), hands.side(2), hands.side(3)};
        return arm(x, TOP, WIDTH, SLEEVE_LENGTH, HAND_LENGTH, SLEEVE_U, SLEEVE_V, textureHeight, !right, skin,
                PartPose.offset(right ? -SHOULDER_X : SHOULDER_X, SHOULDER_Y, 0.0F));
    }

    /** A baby's model's own (26.x). */
    public static SeparateArms baby() {
        return new SeparateArms(babyArm(true), babyArm(false));
    }

    private static ModelPart babyArm(boolean right) {
        float x = right ? 0.5F - BABY_WIDTH : -0.5F;
        float v = BABY_HAND_V;
        float[][][] skin = {rect(0.0F, v - 1.0F, 2.0F, v + 1.0F), rect(0.0F, v, 2.0F, v + 1.0F), rect(2.0F, v, 4.0F, v + 1.0F),
                rect(4.0F, v, 2.0F, v + 1.0F), rect(2.0F, v, 0.0F, v + 1.0F)};
        return arm(x, BABY_TOP, BABY_WIDTH, BABY_SLEEVE_LENGTH, BABY_HAND_LENGTH, right ? BABY_RIGHT_SLEEVE_U : BABY_LEFT_SLEEVE_U, BABY_SLEEVE_V,
                TEXTURE_WIDTH, false, skin, PartPose.offset(right ? -BABY_SHOULDER_X : BABY_SHOULDER_X, BABY_SHOULDER_Y, 0.0F));
    }

    /**
     * One arm: a sleeve laid out in the texture as vanilla lays a box at ({@code u}, {@code v}), and under it a hand whose end
     * and four sides show the texels {@code skin}.
     */
    private static ModelPart arm(float x, float top, float width, float sleeveLength, float handLength, int u, int v, float textureHeight,
                                 boolean mirrored, float[][][] skin, PartPose shoulder) {
        float z = -width / 2.0F;
        List<ModelFace> faces = new ArrayList<>();
        // A vanilla box's faces: its top, its bottom, then its sides.
        List<ModelFace> sleeve = box(x, top, z, width, sleeveLength, u, v, textureHeight, mirrored);
        faces.add(sleeve.get(0));
        faces.addAll(sleeve.subList(2, sleeve.size()));
        List<ModelFace> hand = box(x, top + sleeveLength, z, width, handLength, u, v, textureHeight, mirrored);
        for (int i = 0; i < skin.length; i++) faces.add(textured(hand.get(i + 1), skin[i], textureHeight, mirrored));
        ModelPart arm = new ModelPart(List.of(new ComposedCube(x, top, z, width, sleeveLength + handLength, width, faces)), Map.of());
        arm.setInitialPose(shoulder);
        arm.loadPose(shoulder);
        return arm;
    }

    private static List<ModelFace> box(float x, float y, float z, float width, float height, int u, int v, float textureHeight, boolean mirrored) {
        return ModelGeometry.faces(new ModelPart.Cube(u, v, x, y, z, width, height, width, 0.0F, 0.0F, 0.0F, mirrored, TEXTURE_WIDTH, textureHeight,
                EnumSet.allOf(Direction.class)));
    }

    /** {@code face} showing {@code texels} instead of its own; a mirrored box has its corners the other way round. */
    private static ModelFace textured(ModelFace face, float[][] texels, float textureHeight, boolean mirrored) {
        float[][] corners = new float[4][];
        for (int i = 0; i < corners.length; i++) {
            float[] corner = face.corners()[i];
            float[] texel = texels[mirrored ? corners.length - 1 - i : i];
            corners[i] = new float[] {corner[0], corner[1], corner[2], texel[0] / TEXTURE_WIDTH, texel[1] / textureHeight};
        }
        return new ModelFace(corners, face.normal());
    }

    /** The texels at a vanilla face's corners, which start at its top right and go by its top left. */
    private static float[][] rect(float left, float top, float right, float bottom) {
        return new float[][] {{right, top}, {left, top}, {left, bottom}, {right, bottom}};
    }

    public ModelPart right() {
        return right;
    }

    public ModelPart left() {
        return left;
    }

    /** Vanilla has just posed the model: the arms hang, swinging with the opposite legs. */
    public void hang(ModelPart rightLeg, ModelPart leftLeg) {
        rest(right);
        rest(left);
        right.xRot = leftLeg.xRot * ARM_SWING;
        left.xRot = rightLeg.xRot * ARM_SWING;
    }

    /** Lying on its front without legs, the body drags itself along, {@code walked} as vanilla counts the steps. */
    public void crawl(ModelPart head, float walked) {
        rest(right);
        rest(left);
        head.xRot = CRAWL_HEAD;
        float sweep = Mth.sin(walked * CRAWL_PACE);
        right.xRot = CRAWL_REACH;
        left.xRot = CRAWL_REACH;
        right.zRot = -CRAWL_IN - CRAWL_SWEEP * (1.0F + sweep) / 2.0F;
        left.zRot = CRAWL_IN + CRAWL_SWEEP * (1.0F - sweep) / 2.0F;
    }

    /** The arm left ({@code rightHand}: which) lifts what it holds to the mouth. */
    public void drink(boolean rightHand) {
        ModelPart arm = rightHand ? right : left;
        arm.xRot = DRINK_RAISE;
        arm.yRot = rightHand ? -DRINK_IN : DRINK_IN;
    }

    private static void rest(ModelPart arm) {
        arm.loadPose(arm.getInitialPose());
    }

    /** The model hung from {@code root} has just been drawn: its separate arms with it, those shown. */
    public void draw(@Nullable ModelPart root, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color) {
        if (!right.visible && !left.visible) return;
        poseStack.pushPose();
        if (root != null) root.translateAndRotate(poseStack);
        LimbJoint.drawPart(right, poseStack, buffer, light, overlay, color);
        LimbJoint.drawPart(left, poseStack, buffer, light, overlay, color);
        poseStack.popPose();
    }
}
