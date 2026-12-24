package fr.nolimbsleft;

import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import java.util.function.Supplier;

/**
 * What the mod registers, whatever the loader: its names and how each is built here, its registration in
 * the loader's glue ({@code fr.nolimbsleft.platform.<loader>}), which then {@link #bind}s the registered
 * objects so the common code can reach them.
 */
public final class ModContent {

    public static final String SEVERED_LIMB = "severed_limb";

    /** Chunks within which clients track a severed limb. */
    private static final int SEVERED_LIMB_TRACKING_RANGE = 8;
    /** Never on its own: it says itself where it is ({@link SeveredLimb}), and nothing while it lies still. */
    private static final int SEVERED_LIMB_UPDATE_INTERVAL = Integer.MAX_VALUE;

    private static Supplier<EntityType<SeveredLimb>> severedLimb;

    private ModContent() {}

    /** Called once by the loader's glue at registration. */
    public static void bind(Supplier<EntityType<SeveredLimb>> severedLimbType) {
        severedLimb = severedLimbType;
    }

    public static EntityType<SeveredLimb> severedLimb() {
        return severedLimb.get();
    }

    /** About a limb's thickness, a little longer: it lies on its side. Never saved. */
    public static EntityType.Builder<SeveredLimb> severedLimbType() {
        return EntityType.Builder.<SeveredLimb>of(SeveredLimb::new, MobCategory.MISC)
                .sized(0.3F, 0.25F)
                .noSave()
                .fireImmune()
                .clientTrackingRange(SEVERED_LIMB_TRACKING_RANGE)
                .updateInterval(SEVERED_LIMB_UPDATE_INTERVAL);
    }
}
