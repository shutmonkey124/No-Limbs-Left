package fr.nolimbsleft.network;

import fr.nolimbsleft.ragdoll.Blow;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * What of a body someone struck, and how, as {@link BlowPayload} and {@link BlowSeenPayload} say it.
 *
 * @param limb  a torn-off limb's or head's entity id; -1 for the rest, which only the clients know
 * @param owner whose corpse or half it is
 * @param at    where it was struck (world)
 */
public record Struck(What what, int limb, UUID owner, Blow blow, Vec3 at) {

    public enum What { LIMB, CORPSE, LEFT_HALF, RIGHT_HALF }

    void write(FriendlyByteBuf buf) {
        buf.writeByte(what.ordinal());
        buf.writeVarInt(limb + 1);
        buf.writeUUID(owner);
        buf.writeByte(blow.box());
        for (double x : new double[] {blow.offX(), blow.offY(), blow.offZ(), blow.wayX(), blow.wayY(), blow.wayZ(), blow.strength()}) buf.writeFloat((float) x);
        buf.writeDouble(at.x);
        buf.writeDouble(at.y);
        buf.writeDouble(at.z);
    }

    static Struck read(FriendlyByteBuf buf) {
        What what = What.values()[Math.min(buf.readUnsignedByte(), What.values().length - 1)];
        int limb = buf.readVarInt() - 1;
        UUID owner = buf.readUUID();
        Blow blow = new Blow(buf.readUnsignedByte(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
        return new Struck(what, limb, owner, blow, new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
    }
}
