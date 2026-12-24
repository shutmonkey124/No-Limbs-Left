package fr.nolimbsleft.platform.neoforge;

import fr.nolimbsleft.ModContent;
import fr.nolimbsleft.client.ClientEvents;
import fr.nolimbsleft.client.KeyBindings;
import fr.nolimbsleft.client.NoLimbsLeftClient;
import fr.nolimbsleft.client.config.SettingsScreen;
import fr.nolimbsleft.network.GrabActionPayload;
import fr.nolimbsleft.network.ModNetwork;
import fr.nolimbsleft.network.ModPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
//? if >=26.1 {
/*import fr.nolimbsleft.client.gore.mc26.SeveredLimbRenderer;
*///?} else {
import fr.nolimbsleft.client.gore.mc1.SeveredLimbRenderer;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
//?}
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * NeoForge 1.21 and 26.x, physical client only: key bindings, receiving packets, the settings screen of the
 * mod list's Config button, and the client events, handed to {@link ClientEvents}. (Since 26.1 the world's rendering is hooked by a common mixin, not here.)
 */
final class NeoForgeClient {

    private NeoForgeClient() {}

    static void init(IEventBus modBus, ModContainer container) {
        ModNetwork.setClientTransport(new ClientTransport());
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new SettingsScreen(parent));
        modBus.addListener((FMLClientSetupEvent event) -> NoLimbsLeftClient.init());
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(ModContent.severedLimb(), SeveredLimbRenderer::new));
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            //? if >=26.1 {
            /*event.registerCategory(KeyBindings.CATEGORY);
            *///?}
            for (KeyMapping key : KeyBindings.ALL) event.register(key);
        });
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((ClientTickEvent.Pre event) -> ClientEvents.onClientTickStart());
        game.addListener((ClientTickEvent.Post event) -> ClientEvents.onClientTickEnd());
        //? if <26.1 {
        game.addListener(NeoForgeClient::onRenderStage);
        //?}
        game.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientEvents.onLoggingOut());
    }

    private static final class ClientTransport implements ModNetwork.ClientTransport {

        /** Any client -> server payload of the mod tells whether the server has it. */
        @Override
        public boolean serverHasMod() {
            ClientPacketListener connection = Minecraft.getInstance().getConnection();
            return connection != null && connection.hasChannel(GrabActionPayload.TYPE);
        }

        @Override
        public void send(ModPayload payload) {
            PacketDistributor.sendToServer((CustomPacketPayload) payload);
        }
    }

    //? if <26.1 {
    private static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            ClientEvents.onAfterEntities(event.getCamera(), event.getPartialTick().getGameTimeDeltaPartialTick(false), event.getPoseStack());
        }
    }
    //?}
}
