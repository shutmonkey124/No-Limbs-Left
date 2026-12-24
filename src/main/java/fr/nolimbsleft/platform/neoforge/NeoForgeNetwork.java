package fr.nolimbsleft.platform.neoforge;

import fr.nolimbsleft.network.BlowPayload;
import fr.nolimbsleft.network.BlowSeenPayload;
import fr.nolimbsleft.network.GrabActionPayload;
import fr.nolimbsleft.network.GrabStatePayload;
import fr.nolimbsleft.network.LimbStatePayload;
import fr.nolimbsleft.network.ModNetwork;
import fr.nolimbsleft.network.ModPayload;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The mod's packets on NeoForge 1.21 and 26.x (optional registry: a client or server without the mod
 * is still accepted). Handlers run on the game thread (NeoForge's default).
 */
final class NeoForgeNetwork {

    private NeoForgeNetwork() {}

    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(ModNetwork.VERSION).optional();
        toServer(registrar, GrabActionPayload.TYPE, GrabActionPayload.STREAM_CODEC);
        toClient(registrar, LimbStatePayload.TYPE, LimbStatePayload.STREAM_CODEC);
        toClient(registrar, GrabStatePayload.TYPE, GrabStatePayload.STREAM_CODEC);
        toServer(registrar, BlowPayload.TYPE, BlowPayload.STREAM_CODEC);
        toClient(registrar, BlowSeenPayload.TYPE, BlowSeenPayload.STREAM_CODEC);
        ModNetwork.setTransport(new Transport());
    }

    private static <T extends CustomPacketPayload> void toServer(PayloadRegistrar registrar, CustomPacketPayload.Type<T> type,
                                                                 StreamCodec<RegistryFriendlyByteBuf, T> codec) {
        registrar.playToServer(type, codec, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) ModNetwork.handle(player, (ModPayload) payload);
        });
    }

    private static <T extends CustomPacketPayload> void toClient(PayloadRegistrar registrar, CustomPacketPayload.Type<T> type,
                                                                 StreamCodec<RegistryFriendlyByteBuf, T> codec) {
        registrar.playToClient(type, codec, (payload, context) -> ModNetwork.handle((ModPayload) payload));
    }

    private static final class Transport implements ModNetwork.Transport {

        /** Any server -> client payload of the mod tells whether the client has it. */
        @Override
        public boolean hasMod(ServerPlayer player) {
            return player.connection.hasChannel(LimbStatePayload.TYPE);
        }

        /**
         * One player at a time (never {@code sendToPlayersTrackingEntity}): that one throws for a client
         * without the mod.
         */
        @Override
        public void send(ServerPlayer player, ModPayload payload) {
            PacketDistributor.sendToPlayer(player, (CustomPacketPayload) payload);
        }
    }
}
