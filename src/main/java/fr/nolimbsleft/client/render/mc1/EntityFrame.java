package fr.nolimbsleft.client.render.mc1;

import fr.nolimbsleft.client.corpse.DrawnBody;
import fr.nolimbsleft.client.grab.mc1.GrabPose;
import fr.nolimbsleft.client.mob.mc1.MobLimbs;
import fr.nolimbsleft.client.pose.LimbPose;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What the mod changes in one living entity's frame before 26.1, where 26.x keeps it in the entity's
 * render state: where its model is drawn and turned, its limbs' pose ({@link LimbPose}) or a mob's limbs
 * ({@link MobLimbs}), its grab ({@link GrabPose}), and what is left out (items of missing arms, what
 * sits on a missing head, the first-person body's head and arms). Filled when the game starts drawing
 * the entity ({@code mixin.client.mc1.EntityRenderDispatcherMixin}: {@link #begin}, the same steps as
 * 26.x's extraction), read by the mixins of {@code mixin.client.mc1} where 1.x reads the entity, and
 * dropped once it is drawn ({@link #end}). Frames nest (an entity drawn while another is), the innermost
 * is {@link #current}. Game thread only.
 */
public final class EntityFrame {

    /** The frames being drawn, innermost last; each kept for reuse once ended (its player pose, the largest part, with it). */
    private static final List<EntityFrame> FRAMES = new ArrayList<>();
    private static int depth;
    /** Whether the game is drawing the level's entities ({@code LevelRenderer.renderEntity}), not a screen's. */
    private static boolean inLevel;

    private final LimbPose limbPose = new LimbPose();
    private MobLimbs mobLimbs;
    private GrabPose grabPose;
    private DrawnBody drawnBody;
    private int deathTime;
    private final boolean[] hiddenItems = new boolean[2];

    private LivingEntity entity;
    private float partialTick;
    private boolean drawnInLevel;
    /** Where the model's feet are drawn (world). */
    public double x;
    public double y;
    public double z;
    /** The body's yaw as drawn (degrees), and the head's from it, as vanilla would compute them. */
    public float bodyRot;
    public float netHeadYaw;
    /** Whether {@link #bodyRot} and {@link #netHeadYaw} differ from vanilla's (a grab turns them). */
    public boolean turned;
    /** Whether the entity, a passenger, is drawn standing rather than sitting (held by a grab). */
    public boolean notSitting;
    /** Whether what sits on the head (worn block or skull, ears) is left out. */
    public boolean headGearHidden;
    /** How far the name floats lower than vanilla's (blocks): the head's height when it is missing. */
    public double nameDrop;
    /** Whether this is the local player's own body in first person (see {@code body.mc1.FirstPersonBody}). */
    public boolean firstPersonBody;
    /** What the last buffer a layer of this entity asked for draws with: for a layer to be drawn again on its own. */
    @Nullable
    public RenderType layerType;
    /** Which arms the first-person body leaves to the vanilla hands. */
    public boolean hideRightArm;
    public boolean hideLeftArm;

    private EntityFrame() {}

    /** The game starts drawing {@code entity} at {@code partialTick}: a new frame for it, with vanilla's place and turn. */
    public static EntityFrame begin(LivingEntity entity, float partialTick) {
        if (depth == FRAMES.size()) FRAMES.add(new EntityFrame());
        EntityFrame frame = FRAMES.get(depth++);
        frame.entity = entity;
        frame.partialTick = partialTick;
        frame.drawnInLevel = inLevel;
        // Not every entity takes them (a mob that cannot lose its limbs): none left from the frame's last use.
        frame.mobLimbs = new MobLimbs();
        frame.grabPose = new GrabPose();
        frame.drawnBody = new DrawnBody();
        frame.deathTime = entity.deathTime;
        if (inLevel) frame.drawnBody.begin(entity, partialTick);
        // A corpse topples its own way ({@link DrawnBody}), and is not red all the while.
        if (frame.drawnBody.isCorpse()) entity.deathTime = 0;
        frame.x = Mth.lerp(partialTick, entity.xOld, entity.getX());
        frame.y = Mth.lerp(partialTick, entity.yOld, entity.getY());
        frame.z = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        frame.vanillaTurn();
        frame.turned = false;
        frame.notSitting = false;
        frame.headGearHidden = false;
        frame.nameDrop = 0;
        frame.firstPersonBody = false;
        frame.layerType = null;
        frame.hideRightArm = false;
        frame.hideLeftArm = false;
        frame.hiddenItems[0] = false;
        frame.hiddenItems[1] = false;
        return frame;
    }

    /** The innermost frame is done. */
    public static void end() {
        EntityFrame frame = FRAMES.get(--depth);
        frame.entity.deathTime = frame.deathTime;
        frame.entity = null;
    }

    /** The frame of the entity being drawn, or null outside the drawing of a living entity. */
    @Nullable
    public static EntityFrame current() {
        return depth == 0 ? null : FRAMES.get(depth - 1);
    }

    /** The frame being drawn if it is {@code entity}'s, or null. */
    @Nullable
    public static EntityFrame of(Entity entity) {
        EntityFrame frame = current();
        return frame != null && frame.entity == entity ? frame : null;
    }

    /** The level's entities are being drawn (true) or no longer (false): only those frames are moved in the world. */
    public static void setInLevel(boolean drawingLevel) {
        inLevel = drawingLevel;
    }

    /**
     * The body's and head's yaw as {@code LivingEntityRenderer.render} computes them; a passenger of a
     * living mount turns with it, unless the mount is a player (only a grab mounts a body on a player,
     * which draws it standing: {@link #notSitting}).
     */
    private void vanillaTurn() {
        float body = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float head = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        float net = head - body;
        if (entity.isPassenger() && entity.getVehicle() instanceof LivingEntity vehicle && !(vehicle instanceof Player)) {
            body = Mth.rotLerp(partialTick, vehicle.yBodyRotO, vehicle.yBodyRot);
            net = head - body;
            float wrapped = Mth.clamp(Mth.wrapDegrees(net), -85.0F, 85.0F);
            body = head - wrapped;
            if (wrapped * wrapped > 2500.0F) body += wrapped * 0.2F;
            net = head - body;
        }
        bodyRot = body;
        netHeadYaw = net;
    }

    public LivingEntity entity() {
        return entity;
    }

    public float partialTick() {
        return partialTick;
    }

    /** Whether the entity is drawn in the level (not in a screen, as the inventory's player): only then is it moved. */
    public boolean inLevel() {
        return drawnInLevel;
    }

    /** A player's limbs as drawn, null for any other entity. */
    @Nullable
    public LimbPose limbs() {
        return entity instanceof Player ? limbPose : null;
    }

    /** A mob's limbs as drawn (inactive for players and bodies that cannot lose them). */
    public MobLimbs mob() {
        return mobLimbs;
    }

    public GrabPose grab() {
        return grabPose;
    }

    /** The body as a corpse, or as one it could become. */
    public DrawnBody body() {
        return drawnBody;
    }

    /** Every place set: a corpse is drawn where it lies, any other body's place is noted. */
    public void placeBody() {
        if (!drawnBody.isCorpse()) {
            drawnBody.placed(x, y, z);
            return;
        }
        Vec3 place = drawnBody.place();
        x = place.x;
        y = place.y;
        z = place.z;
    }

    /** Leaves out the item held in {@code arm}. */
    public void hideItem(HumanoidArm arm) {
        hiddenItems[arm.ordinal()] = true;
    }

    public boolean hidesItem(HumanoidArm arm) {
        return hiddenItems[arm.ordinal()];
    }
}
