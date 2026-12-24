package fr.nolimbsleft.platform.fabric;

import fr.nolimbsleft.network.BlowPayload;
import fr.nolimbsleft.network.BlowSeenPayload;
import fr.nolimbsleft.network.GrabActionPayload;
import fr.nolimbsleft.network.GrabStatePayload;
import fr.nolimbsleft.network.LimbStatePayload;
import fr.nolimbsleft.network.ModNetwork;
import fr.nolimbsleft.network.ModPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

//? if >=1.20.5 {
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?} else {
/*import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import java.util.function.Function;
*///?}

/**
 * The mod's packets on Fabric. A server or client without the mod never gets one ({@code canSend}).
 * Handlers run on the game thread: since 1.20.5 Fabric API calls them there, before that they are
 * handed over to it. The client -> server ones are received here; the server -> client ones are
 * registered here, and received by {@link NoLimbsLeftFabricClient}.
 */
final class FabricNetwork {

    private FabricNetwork() {}

    static void register() {
        //? if >=1.20.5 {
        toServer(GrabActionPayload.TYPE, GrabActionPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(LimbStatePayload.TYPE, LimbStatePayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(GrabStatePayload.TYPE, GrabStatePayload.STREAM_CODEC);
        toServer(BlowPayload.TYPE, BlowPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(BlowSeenPayload.TYPE, BlowSeenPayload.STREAM_CODEC);
        //?} else {
        /*toServer(GrabActionPayload.ID, GrabActionPayload::read);
        toServer(BlowPayload.ID, BlowPayload::read);
        *///?}
        ModNetwork.setTransport(new Transport());
    }

    //? if >=1.20.5 {
    private static <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type,
                                                                 StreamCodec<RegistryFriendlyByteBuf, T> codec) {
        PayloadTypeRegistry.playC2S().register(type, codec);
        ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) -> ModNetwork.handle(context.player(), (ModPayload) payload));
    }
    //?} else {
    /*private static void toServer(ResourceLocation id, Function<FriendlyByteBuf, ? extends ModPayload> read) {
        ServerPlayNetworking.registerGlobalReceiver(id, (server, player, handler, buf, sender) -> {
            ModPayload payload = read.apply(buf);
            server.execute(() -> ModNetwork.handle(player, payload));
        });
    }
    *///?}

    private static final class Transport implements ModNetwork.Transport {

        /** Any server -> client payload of the mod tells whether the client has it. */
        @Override
        public boolean hasMod(ServerPlayer player) {
            //? if >=1.20.5 {
            return ServerPlayNetworking.canSend(player, LimbStatePayload.TYPE);
            //?} else {
            /*return ServerPlayNetworking.canSend(player, LimbStatePayload.ID);
            *///?}
        }

        @Override
        public void send(ServerPlayer player, ModPayload payload) {
            //? if >=1.20.5 {
            ServerPlayNetworking.send(player, (CustomPacketPayload) payload);
            //?} else {
            /*FriendlyByteBuf buf = PacketByteBufs.create();
            payload.write(buf);
            ServerPlayNetworking.send(player, payload.payloadId(), buf);
            *///?}
        }
    }
}
