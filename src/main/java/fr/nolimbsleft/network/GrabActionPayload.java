package fr.nolimbsleft.network;

import fr.nolimbsleft.NoLimbsLeft;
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
 * Client -> server: the player asks to grab a player ({@code target}, an entity id), to let go of the one
 * they hold, to tear {@code limb} off them, or to split them in half. The server checks everything
 * ({@code server.Grabs}).
 */
public record GrabActionPayload(Action action, int target, @Nullable Limb limb)
        implements ModPayload
        //? if >=1.20.5
        , CustomPacketPayload
{

    public static final ResourceLocation ID = NoLimbsLeft.id("grab_action");

    public enum Action { GRAB, RELEASE, TEAR, SPLIT }

    public static GrabActionPayload grab(int target) {
        return new GrabActionPayload(Action.GRAB, target, null);
    }

    public static GrabActionPayload release() {
        return new GrabActionPayload(Action.RELEASE, -1, null);
    }

    public static GrabActionPayload tear(Limb limb) {
        return new GrabActionPayload(Action.TEAR, -1, limb);
    }

    public static GrabActionPayload split() {
        return new GrabActionPayload(Action.SPLIT, -1, null);
    }

    @Override
    public ResourceLocation payloadId() {
        return ID;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeByte(action.ordinal());
        buf.writeVarInt(target);
        buf.writeByte(limb == null ? -1 : limb.ordinal());
    }

    public static GrabActionPayload read(FriendlyByteBuf buf) {
        int action = buf.readUnsignedByte();
        int target = buf.readVarInt();
        int limb = buf.readByte();
        Action[] actions = Action.values();
        return new GrabActionPayload(actions[Math.min(action, actions.length - 1)], target,
                limb >= 0 && limb < Limb.values().length ? Limb.values()[limb] : null);
    }

    //? if >=1.20.5 {
    public static final Type<GrabActionPayload> TYPE = new Type<>(ID);
    public static final StreamCodec<RegistryFriendlyByteBuf, GrabActionPayload> STREAM_CODEC =
            CustomPacketPayload.codec(GrabActionPayload::write, GrabActionPayload::read);

    @Override
    public Type<GrabActionPayload> type() {
        return TYPE;
    }
    //?}
}
