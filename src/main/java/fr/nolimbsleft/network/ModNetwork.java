package fr.nolimbsleft.network;

import fr.nolimbsleft.server.Blows;
import fr.nolimbsleft.server.Grabs;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

/**
 * The mod's packets, whatever the loader. They are optional: a client can join a server without the
 * mod, and a server accepts clients without it.
 *
 * <ul>
 *   <li>{@link GrabActionPayload}, client -> server: grab a player, let go, tear a limb off the one held;</li>
 *   <li>{@link LimbStatePayload}, server -> client: the limbs a player is missing;</li>
 *   <li>{@link GrabStatePayload}, server -> client: whom a player holds, and the tear under way;</li>
 *   <li>{@link BlowPayload}, client -> server, and {@link BlowSeenPayload}, server -> client: a blow struck on what is left of a body.</li>
 * </ul>
 *
 * The loader's glue ({@code fr.nolimbsleft.platform.<loader>}) registers them, plugs in its
 * {@link Transport} (and, on a physical client only, its {@link ClientTransport}: this common class
 * never references a client class, which would crash a dedicated server), and calls the handlers below
 * on the game thread.
 */
public final class ModNetwork {

    /** Protocol version: clients and servers with another one don't talk to each other. */
    public static final String VERSION = "7";

    /** What each loader provides on the server side. */
    public interface Transport {
        /** Does this player's client have the mod? */
        boolean hasMod(ServerPlayer player);

        /** A server -> client payload, registered by this glue. */
        void send(ServerPlayer player, ModPayload payload);
    }

    /** What each loader provides on the client side. */
    public interface ClientTransport {
        /** Does the server we are connected to have the mod? */
        boolean serverHasMod();

        /** A client -> server payload, registered by this glue. */
        void send(ModPayload payload);
    }

    private static Transport transport;
    private static ClientTransport clientTransport;
    /**
     * Client-side receiver of every server -> client payload, plugged in by {@code NoLimbsLeftClient} at
     * startup. Going through this field keeps this common class from referencing a client class.
     */
    private static Consumer<ModPayload> clientReceiver = payload -> {};

    private ModNetwork() {}

    public static void setTransport(Transport loaderTransport) {
        transport = loaderTransport;
    }

    public static void setClientTransport(ClientTransport loaderTransport) {
        clientTransport = loaderTransport;
    }

    public static void setClientReceiver(Consumer<ModPayload> receiver) {
        clientReceiver = receiver;
    }

    // --- Sending ---

    public static boolean serverHasMod() {
        return clientTransport != null && clientTransport.serverHasMod();
    }

    /** Sent only if the server has the mod (otherwise the packet would be refused). */
    public static void sendToServer(ModPayload payload) {
        if (serverHasMod()) clientTransport.send(payload);
    }

    public static boolean hasMod(ServerPlayer player) {
        return transport != null && transport.hasMod(player);
    }

    /** Sent only if that player's client has the mod. */
    public static void sendToPlayer(ServerPlayer player, ModPayload payload) {
        if (hasMod(player)) transport.send(player, payload);
    }

    // --- Receiving (game thread) ---

    /** A client -> server payload. */
    public static void handle(ServerPlayer player, ModPayload payload) {
        if (payload instanceof GrabActionPayload action) Grabs.request(player, action);
        else if (payload instanceof BlowPayload blow) Blows.struck(player, blow.struck());
    }

    /** A server -> client payload. */
    public static void handle(ModPayload payload) {
        clientReceiver.accept(payload);
    }
}
