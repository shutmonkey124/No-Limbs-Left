package fr.nolimbsleft.network;

import fr.nolimbsleft.NoLimbsLeft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

//? if >=1.20.5 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?}

/** Client -> server: the player has struck what is left of a body; the server checks it ({@code server.Blows}). */
public record BlowPayload(Struck struck)
        implements ModPayload
        //? if >=1.20.5
        , CustomPacketPayload
{

    public static final ResourceLocation ID = NoLimbsLeft.id("blow");

    @Override
    public ResourceLocation payloadId() {
        return ID;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        struck.write(buf);
    }

    public static BlowPayload read(FriendlyByteBuf buf) {
        return new BlowPayload(Struck.read(buf));
    }

    //? if >=1.20.5 {
    public static final Type<BlowPayload> TYPE = new Type<>(ID);
    public static final StreamCodec<RegistryFriendlyByteBuf, BlowPayload> STREAM_CODEC =
            CustomPacketPayload.codec(BlowPayload::write, BlowPayload::read);

    @Override
    public Type<BlowPayload> type() {
        return TYPE;
    }
    //?}
}
