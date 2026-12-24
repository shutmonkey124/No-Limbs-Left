package fr.nolimbsleft.client;

import fr.nolimbsleft.client.blow.Blows;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.limb.LimbPresence;
import fr.nolimbsleft.client.render.ClientTime;
import fr.nolimbsleft.client.gore.Decapitations;
import fr.nolimbsleft.client.gore.TearEffects;
import fr.nolimbsleft.client.grab.GrabClient;
import fr.nolimbsleft.limb.Crawling;
import fr.nolimbsleft.limb.Limb;
import fr.nolimbsleft.network.BlowSeenPayload;
import fr.nolimbsleft.network.GrabStatePayload;
import fr.nolimbsleft.network.LimbStatePayload;
import fr.nolimbsleft.network.ModNetwork;
import fr.nolimbsleft.network.ModPayload;

import java.util.Set;

/**
 * Client-side startup, whatever the loader: receiving the server's packets. Called by the loader's glue
 * only on a physical client, which also registers {@link KeyBindings#ALL} and plugs the loader's events
 * into {@link ClientEvents}.
 */
public final class NoLimbsLeftClient {

    private NoLimbsLeftClient() {}

    public static void init() {
        ModNetwork.setClientReceiver(NoLimbsLeftClient::receive);
        Crawling.setClientPresence(LimbPresence::isPresent);
    }

    /** Every server -> client payload, on the game thread. */
    private static void receive(ModPayload payload) {
        if (payload instanceof LimbStatePayload limbs) {
            // A body dead since the last frame is about to be whole again: gone, or respawned.
            if (!limbs.missing().contains(Limb.HEAD)) Corpses.notice(ClientTime.partialTick());
            Set<Limb> lost = LimbPresence.set(limbs.player(), limbs.missing());
            if (limbs.torn()) {
                GrabClient.onTorn(limbs.player(), lost);
                Decapitations.onTorn(limbs.player(), lost);
                TearEffects.onTorn(limbs.player(), lost);
            }
        } else if (payload instanceof GrabStatePayload grab) {
            GrabClient.onState(grab);
        } else if (payload instanceof BlowSeenPayload blow) {
            Blows.seen(blow.struck());
        }
    }
}
