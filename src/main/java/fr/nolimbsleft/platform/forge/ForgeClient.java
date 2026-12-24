package fr.nolimbsleft.platform.forge;

import fr.nolimbsleft.ModContent;
import fr.nolimbsleft.client.ClientEvents;
import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.NoLimbsLeftClient;
import fr.nolimbsleft.client.config.SettingsScreen;
import fr.nolimbsleft.client.gore.mc1.SeveredLimbRenderer;
import fr.nolimbsleft.network.ModNetwork;
import fr.nolimbsleft.network.ModPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Forge's API (Forge 1.21.1, NeoForge 1.20.1), physical client only: key bindings, receiving packets, the
 * settings screen of the mod list's Config button, and the client events, handed to {@link ClientEvents}.
 */
final class ForgeClient {

    private ForgeClient() {}

    static void init(IEventBus modBus, ModLoadingContext context) {
        ModNetwork.setClientTransport(new ClientTransport());
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new SettingsScreen(parent)));
        modBus.addListener((FMLClientSetupEvent event) -> NoLimbsLeftClient.init());
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(ModContent.severedLimb(), SeveredLimbRenderer::new));
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            for (KeyMapping key : KeyBindings.ALL) event.register(key);
        });
        IEventBus game = MinecraftForge.EVENT_BUS;
        game.addListener(ForgeClient::onClientTick);
        game.addListener(ForgeClient::onRenderStage);
        game.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientEvents.onLoggingOut());
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) ClientEvents.onClientTickStart();
        else ClientEvents.onClientTickEnd();
    }

    private static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            //? if >=1.20.5 {
            // The camera's rotation is in RenderSystem's model-view: no level pose (see ClientEvents).
            ClientEvents.onAfterEntities(event.getCamera(), event.getPartialTick(), null);
            //?} else {
            /*ClientEvents.onAfterEntities(event.getCamera(), event.getPartialTick(), event.getPoseStack());
            *///?}
        }
    }

    private static final class ClientTransport implements ModNetwork.ClientTransport {

        @Override
        public boolean serverHasMod() {
            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            return connection != null && ForgeNetwork.CHANNEL.isRemotePresent(connection.getConnection());
        }

        @Override
        public void send(ModPayload payload) {
            ForgeNetwork.sendToServer(payload);
        }
    }
}
