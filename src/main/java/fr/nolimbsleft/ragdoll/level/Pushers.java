package fr.nolimbsleft.ragdoll.level;

import fr.nolimbsleft.ragdoll.Pusher;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** The players walking about, as the ragdolls feel them ({@link Pusher}). */
public final class Pushers {

    private Pushers() {}

    /** Those in {@code region} (world) of {@code level}, moving as they have since the last tick. */
    public static List<Pusher> in(Level level, AABB region) {
        List<Pusher> pushers = new ArrayList<>();
        for (Player player : level.players()) {
            if (player.isSpectator() || !player.isAlive() || player.isPassenger() || !player.getBoundingBox().intersects(region)) continue;
            AABB box = player.getBoundingBox();
            pushers.add(new Pusher(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ,
                    player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo));
        }
        return pushers;
    }
}
