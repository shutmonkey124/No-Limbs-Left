package fr.nolimbsleft.client.dev.mc1;

import com.mojang.authlib.GameProfile;
import fr.nolimbsleft.client.render.mc1.PlayerSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The body the automatic test tears limbs and heads off (1.x, which has no mannequin): a player that
 * only this client knows, with Alex's default skin and every outer layer, standing still in the air,
 * facing north. Its limbs are set on this client only, as the test does for 26.x's mannequin; it never
 * lies down to crawl (nor does a mannequin, which is not a player). Twin of {@code mc26.TestMannequin}.
 */
public final class TestMannequin {

    private static final String ALEX = "slim/alex.png";
    /** The mannequins standing, by tag. */
    private static final Map<String, Integer> IDS = new HashMap<>();
    /** The next mannequin's entity id: below the server's, which count up from 1. */
    private static int nextId = -1000;

    private TestMannequin() {}

    /** Stands a mannequin tagged {@code tag} at {@code x y z}. */
    public static void summon(Minecraft mc, double x, double y, double z, String tag) {
        remove(mc, tag);
        Mannequin mannequin = new Mannequin(mc.level, new GameProfile(alexUuid(), "Mannequin"));
        int id = nextId--;
        mannequin.setId(id);
        mannequin.moveTo(x, y, z, 180.0F, 0.0F);
        mannequin.setYHeadRot(180.0F);
        mannequin.yHeadRotO = 180.0F;
        mannequin.setYBodyRot(180.0F);
        mannequin.yBodyRotO = 180.0F;
        //? if >=1.20.2 {
        mc.level.addEntity(mannequin);
        //?} else {
        /*mc.level.addPlayer(id, mannequin);
        *///?}
        IDS.put(tag, id);
    }

    /** Takes the mannequin tagged {@code tag} away. */
    public static void remove(Minecraft mc, String tag) {
        Integer id = IDS.remove(tag);
        if (id != null && mc.level != null) mc.level.removeEntity(id, Entity.RemovalReason.DISCARDED);
    }

    /** A UUID whose default skin is Alex's (slim arms), as a mannequin's. */
    private static UUID alexUuid() {
        for (long i = 0; ; i++) {
            UUID uuid = new UUID(0L, i);
            if (PlayerSkins.texture(uuid).getPath().endsWith(ALEX)) return uuid;
        }
    }

    private static final class Mannequin extends RemotePlayer {

        /** Every outer layer shown. */
        private static final byte ALL_PARTS = 0x7F;

        Mannequin(ClientLevel level, GameProfile profile) {
            super(level, profile);
            getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, ALL_PARTS);
        }

        /** Stands, whatever limbs it has. */
        @Override
        protected void updatePlayerPose() {
        }
    }
}
