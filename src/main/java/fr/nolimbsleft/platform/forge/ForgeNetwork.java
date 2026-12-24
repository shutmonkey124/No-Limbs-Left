package fr.nolimbsleft.platform.forge;

import fr.nolimbsleft.NoLimbsLeft;
import fr.nolimbsleft.network.BlowPayload;
import fr.nolimbsleft.network.BlowSeenPayload;
import fr.nolimbsleft.network.GrabActionPayload;
import fr.nolimbsleft.network.GrabStatePayload;
import fr.nolimbsleft.network.LimbStatePayload;
import fr.nolimbsleft.network.ModNetwork;
import fr.nolimbsleft.network.ModPayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
//? if >=1.20.2 {
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.SimpleChannel;
//?} else {
/*import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
*///?}

import java.util.function.Function;

/**
 * The mod's packets on Forge's API (Forge 1.21.1, NeoForge 1.20.1): one channel that a client or server
 * without the mod may lack (an optional channel, {@code acceptMissingOr} before 1.20.2). Handlers are
 * run on the game thread. A packet's index is its place in {@link #register}: add new ones at the end.
 */
final class ForgeNetwork {

    //? if >=1.20.2 {
    // The version is set before optional(), which accepts a missing channel or that version.
    static final SimpleChannel CHANNEL = ChannelBuilder.named(NoLimbsLeft.id("main"))
            .networkProtocolVersion(Integer.parseInt(ModNetwork.VERSION))
            .optional()
            .simpleChannel();
    //?} else {
    /*static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder.named(NoLimbsLeft.id("main"))
            .networkProtocolVersion(() -> ModNetwork.VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(ModNetwork.VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(ModNetwork.VERSION))
            .simpleChannel();
    *///?}

    private static int index;

    private ForgeNetwork() {}

    static void register() {
        toClient(LimbStatePayload.class, LimbStatePayload::read);
        toServer(GrabActionPayload.class, GrabActionPayload::read);
        toClient(GrabStatePayload.class, GrabStatePayload::read);
        toServer(BlowPayload.class, BlowPayload::read);
        toClient(BlowSeenPayload.class, BlowSeenPayload::read);
        ModNetwork.setTransport(new Transport());
    }

    private static <T extends ModPayload> void toServer(Class<T> type, Function<FriendlyByteBuf, T> read) {
        CHANNEL.messageBuilder(type, index++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ModPayload::write).decoder(buf -> read.apply(buf))
                .consumerMainThread((payload, context) -> {
                    //? if >=1.20.2 {
                    ServerPlayer player = context.getSender();
                    //?} else {
                    /*ServerPlayer player = context.get().getSender();
                    *///?}
                    if (player != null) ModNetwork.handle(player, payload);
                })
                .add();
    }

    private static <T extends ModPayload> void toClient(Class<T> type, Function<FriendlyByteBuf, T> read) {
        CHANNEL.messageBuilder(type, index++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ModPayload::write).decoder(buf -> read.apply(buf))
                .consumerMainThread((payload, context) -> ModNetwork.handle(payload))
                .add();
    }

    /** Client side: to the server we are connected to. */
    static void sendToServer(ModPayload payload) {
        //? if >=1.20.2 {
        CHANNEL.send(payload, PacketDistributor.SERVER.noArg());
        //?} else {
        /*CHANNEL.sendToServer(payload);
        *///?}
    }

    private static final class Transport implements ModNetwork.Transport {

        @Override
        public boolean hasMod(ServerPlayer player) {
            //? if >=1.20.2 {
            return CHANNEL.isRemotePresent(player.connection.getConnection());
            //?} else {
            /*return CHANNEL.isRemotePresent(player.connection.connection);
            *///?}
        }

        @Override
        public void send(ServerPlayer player, ModPayload payload) {
            //? if >=1.20.2 {
            CHANNEL.send(payload, PacketDistributor.PLAYER.with(player));
            //?} else {
            /*CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
            *///?}
        }
    }
}
