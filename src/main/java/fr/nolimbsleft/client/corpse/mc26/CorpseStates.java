package fr.nolimbsleft.client.corpse.mc26;

import fr.nolimbsleft.client.corpse.DrawnBody;
import fr.nolimbsleft.client.corpse.LeggedParts;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

/**
 * A corpse in its render state (26.x): what the game would show of its dying is taken out as the state is
 * extracted ({@link #begin}), and it is placed where it lies ({@link #place}). What each of its models does
 * is {@link DrawnBody}'s. In 1.x, {@code render.mc1.EntityFrame} does the same.
 */
public final class CorpseStates {

    private CorpseStates() {}

    public static DrawnBody of(LivingEntityRenderState state) {
        return ((DrawnBody.Holder) state).nolimbsleft$drawnBody();
    }

    /** {@code state} has just been extracted for {@code entity}, at {@code partialTick}; before the mod changes anything in it. */
    public static void begin(LivingEntity entity, LivingEntityRenderState state, float partialTick) {
        of(state).begin(entity, partialTick);
        if (!of(state).isCorpse()) return;
        // It topples its own way, red only as long as the last blow shows.
        state.deathTime = 0.0F;
        state.hasRedOverlay = entity.hurtTime > 0;
        state.nameTag = null;
        state.scoreText = null;
        if (state instanceof HumanoidRenderState humanoid) humanoid.isCrouching = false;
        if (state instanceof EndermanRenderState enderman) enderman.isCreepy = false;
    }

    /** Every place set: a corpse is drawn where it lies, any other body's place is noted. */
    public static void place(LivingEntityRenderState state) {
        DrawnBody body = of(state);
        if (!body.isCorpse()) {
            body.placed(state.x, state.y, state.z);
            return;
        }
        Vec3 place = body.place();
        state.x = place.x;
        state.y = place.y;
        state.z = place.z;
    }

    /** A model has just been posed by the game for {@code state}: a corpse's, as it lies. */
    public static void pose(Function<Limb, ModelPart> parts, ModelPart torso, LivingEntityRenderState state) {
        of(state).pose(parts, torso, part -> {});
    }

    /** The same for a trunk on legs. */
    public static void pose(LeggedParts parts, LivingEntityRenderState state) {
        of(state).pose(parts, part -> {});
    }
}
