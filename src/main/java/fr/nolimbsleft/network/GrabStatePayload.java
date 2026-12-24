package fr.nolimbsleft.network;

import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.grab.GrabGeometry;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

//? if >=1.20.5 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}

/**
 * Server -> client: what player {@code grabber} (an entity id) holds now: {@code held}, or nobody (-1),
 * and the limb being torn off the held player, if any, with the grabber's hand that tears it. A tear is
 * sent once, when it starts: each client animates it from the moment it receives it, and the limb goes
 * at the snap ({@link LimbStatePayload}, sent {@code grab.GrabTuning.snapTick} ticks later, so
 * arriving as late). Sent to every player who may see the grabber, and to a player who starts seeing
 * them ({@code server.Grabs}).
 *
 * The split in half is sent the same way, once, when it starts ({@code split}): each client plays it all
 * from then on, and the server lets go and kills at {@code grab.GrabTuning.SPLIT_KILL_TICK}.
 *
 * @param fresh    whether this is the moment of the grab, the tear or the split (false: a player catching up)
 * @param longArms the server's setting {@code grab_long_arms}
 * @param split    whether the grabber is splitting the held body in half
 */
public record GrabStatePayload(int grabber, int held, @Nullable Limb tearing, @Nullable Limb hand, boolean fresh, boolean longArms,
                               boolean split)
        implements ModPayload
        //? if >=1.20.5
        , CustomPacketPayload
{

    public static final ResourceLocation ID = NoLimbsLeft.id("grab_state");

    public static GrabStatePayload released(int grabber) {
        return new GrabStatePayload(grabber, -1, null, null, true, GrabGeometry.longArms(), false);
    }

    public boolean holds() {
        return held >= 0;
    }

    @Override
    public ResourceLocation payloadId() {
        return ID;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(grabber);
        buf.writeVarInt(held + 1);
        buf.writeByte(tearing == null ? -1 : tearing.ordinal());
        buf.writeByte(hand == null ? -1 : hand.ordinal());
        buf.writeBoolean(fresh);
        buf.writeBoolean(longArms);
        buf.writeBoolean(split);
    }

    public static GrabStatePayload read(FriendlyByteBuf buf) {
        return new GrabStatePayload(buf.readVarInt(), buf.readVarInt() - 1, limb(buf.readByte()), limb(buf.readByte()), buf.readBoolean(), buf.readBoolean(),
                buf.readBoolean());
    }

    @Nullable
    private static Limb limb(int ordinal) {
        return ordinal >= 0 && ordinal < Limb.values().length ? Limb.values()[ordinal] : null;
    }

    //? if >=1.20.5 {
    public static final Type<GrabStatePayload> TYPE = new Type<>(ID);
    public static final StreamCodec<RegistryFriendlyByteBuf, GrabStatePayload> STREAM_CODEC =
            CustomPacketPayload.codec(GrabStatePayload::write, GrabStatePayload::read);

    @Override
    public Type<GrabStatePayload> type() {
        return TYPE;
    }
    //?}
}
