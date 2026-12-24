package fr.nolimbsleft.network;

import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

//? if >=1.20.5 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}

/**
 * Server -> client: the limbs a player (or a mob) is missing ({@link Limb#toMask}, 0 when whole), and whether those
 * newly missing were torn off just now ({@code torn}: the clients show the tear) rather than only synced.
 * Sent to that player and to the others who may see them, on each change, when another player starts
 * tracking them, when they join or respawn, and (whole) when a mob leaves its world ({@code server.EntityLimbs}).
 * Bodies are named by UUID, which outlives the entity: respawning or changing dimension makes a new entity
 * on the client.
 */
public record LimbStatePayload(UUID player, int missingMask, boolean torn)
        implements ModPayload
        //? if >=1.20.5
        , CustomPacketPayload
{

    public static final ResourceLocation ID = NoLimbsLeft.id("limb_state");

    public LimbStatePayload(UUID player, Set<Limb> missing, boolean torn) {
        this(player, Limb.toMask(missing), torn);
    }

    public EnumSet<Limb> missing() {
        return Limb.fromMask(missingMask);
    }

    @Override
    public ResourceLocation payloadId() {
        return ID;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(player);
        buf.writeByte(missingMask);
        buf.writeBoolean(torn);
    }

    public static LimbStatePayload read(FriendlyByteBuf buf) {
        return new LimbStatePayload(buf.readUUID(), buf.readUnsignedByte(), buf.readBoolean());
    }

    //? if >=1.20.5 {
    public static final Type<LimbStatePayload> TYPE = new Type<>(ID);
    public static final StreamCodec<RegistryFriendlyByteBuf, LimbStatePayload> STREAM_CODEC =
            CustomPacketPayload.codec(LimbStatePayload::write, LimbStatePayload::read);

    @Override
    public Type<LimbStatePayload> type() {
        return TYPE;
    }
    //?}
}
