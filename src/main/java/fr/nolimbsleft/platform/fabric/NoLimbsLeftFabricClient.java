package fr.nolimbsleft.platform.fabric;

import fr.nolimbsleft.ModContent;
import fr.nolimbsleft.client.ClientEvents;
import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.NoLimbsLeftClient;
import fr.nolimbsleft.network.GrabActionPayload;
import fr.nolimbsleft.network.BlowSeenPayload;
import fr.nolimbsleft.network.GrabStatePayload;
import fr.nolimbsleft.network.LimbStatePayload;
import fr.nolimbsleft.network.ModNetwork;
import fr.nolimbsleft.network.ModPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
//? if >=26.1 {
/*import fr.nolimbsleft.client.gore.mc26.SeveredLimbRenderer;
*///?} else {
import fr.nolimbsleft.client.gore.mc1.SeveredLimbRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
//?}
import net.minecraft.client.KeyMapping;

//? if >=1.20.5 {
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//?} else {
/*import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import java.util.function.Function;
*///?}

/** Fabric, physical client only: key bindings, sending and receiving packets, and the client events, handed to {@link ClientEvents}. */
public final class NoLimbsLeftFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        //? if >=26.1 {
        /*KeyMapping.Category.register(KeyBindings.CATEGORY.id());
        *///?}
        for (KeyMapping key : KeyBindings.ALL) KeyBindingHelper.registerKeyBinding(key);
        ModNetwork.setClientTransport(new ClientTransport());
        EntityRendererRegistry.register(ModContent.severedLimb(), SeveredLimbRenderer::new);
        //? if >=1.20.5 {
        receive(LimbStatePayload.TYPE);
        receive(GrabStatePayload.TYPE);
        receive(BlowSeenPayload.TYPE);
        //?} else {
        /*receive(LimbStatePayload.ID, LimbStatePayload::read);
        receive(GrabStatePayload.ID, GrabStatePayload::read);
        receive(BlowSeenPayload.ID, BlowSeenPayload::read);
        *///?}
        NoLimbsLeftClient.init();

        ClientTickEvents.START_CLIENT_TICK.register(client -> ClientEvents.onClientTickStart());
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientEvents.onClientTickEnd());
        // Since 26.1 the world's rendering is hooked by a common mixin (mc26.LevelRendererMixin), not here.
        //? if >=1.21 && <26.1 {
        WorldRenderEvents.AFTER_ENTITIES.register(context ->
                ClientEvents.onAfterEntities(context.camera(), context.tickCounter().getGameTimeDeltaPartialTick(false), context.matrixStack()));
        //?} else if <1.21 {
        /*WorldRenderEvents.AFTER_ENTITIES.register(context -> ClientEvents.onAfterEntities(context.camera(), context.tickDelta(), context.matrixStack()));
        *///?}
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientEvents.onLoggingOut());
    }

    //? if >=1.20.5 {
    private static <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type) {
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> ModNetwork.handle((ModPayload) payload));
    }
    //?} else {
    /*private static void receive(ResourceLocation id, Function<FriendlyByteBuf, ? extends ModPayload> read) {
        ClientPlayNetworking.registerGlobalReceiver(id, (client, handler, buf, sender) -> {
            ModPayload payload = read.apply(buf);
            client.execute(() -> ModNetwork.handle(payload));
        });
    }
    *///?}

    private static final class ClientTransport implements ModNetwork.ClientTransport {

        /** Any client -> server payload of the mod tells whether the server has it. */
        @Override
        public boolean serverHasMod() {
            //? if >=1.20.5 {
            return ClientPlayNetworking.canSend(GrabActionPayload.TYPE);
            //?} else {
            /*return ClientPlayNetworking.canSend(GrabActionPayload.ID);
            *///?}
        }

        @Override
        public void send(ModPayload payload) {
            //? if >=1.20.5 {
            ClientPlayNetworking.send((CustomPacketPayload) payload);
            //?} else {
            /*FriendlyByteBuf buf = PacketByteBufs.create();
            payload.write(buf);
            ClientPlayNetworking.send(payload.payloadId(), buf);
            *///?}
        }
    }
}
