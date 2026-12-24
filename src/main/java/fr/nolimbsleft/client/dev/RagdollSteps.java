package fr.nolimbsleft.client.dev;

import fr.nolimbsleft.client.corpse.Corpse;
import fr.nolimbsleft.client.corpse.Corpses;
import fr.nolimbsleft.client.dev.DevAutoTest.Step;
import fr.nolimbsleft.client.gore.Blood;
import fr.nolimbsleft.ragdoll.RigidBox;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Beheaded bodies (none that the sun burns) collapsing on ground of every kind ({@code client.corpse.CorpseRagdoll}), filmed tick by tick: on flat
 * ground, bodies of several shapes; over ledges, stairs and slabs; against walls, over a hole and a fence; then
 * the ground under one goes, and a player walks into another. Each must come to rest, held up, in nothing. Screenshots {@code ragdoll-*}.
 */
final class RagdollSteps {

    private static final int X = 420;
    private static final int Y = -60;
    private static final int Z = 60;
    private static final int SPACING = 3;
    private static final int FILMED = 34;
    private static final String TAG = "nolimbsleft_ragdoll";
    private static final String GROWN = ",IsBaby:0b";
    private static final String ARMOUR = ",IsBaby:0b,ArmorItems:[{id:\"minecraft:iron_boots\",Count:1b,count:1},{id:\"minecraft:iron_leggings\",Count:1b,count:1},{id:\"minecraft:iron_chestplate\",Count:1b,count:1},{}],ArmorDropChances:[0f,0f,0f,0f]";
    private static final float FRONT = 180.0F;
    private static final float SIDE = 90.0F;
    private static final float BACK = 0.0F;

    /** A body, where it stands on its spot (blocks from its middle), which way it faces. */
    private record Body(String kind, String data, double dx, double dy, double dz, float yaw) {}

    private static final Body[][] ROWS = {
            {new Body("husk", GROWN, 0, 0, 0, FRONT), new Body("wither_skeleton", "", 0, 0, 0, FRONT), new Body("pillager", "", 0, 0, 0, FRONT),
                    new Body("enderman", "", 0, 0, 0, FRONT), new Body("husk", ARMOUR, 0, 0, 0, SIDE), new Body("husk", ",IsBaby:1b", 0, 0, 0, FRONT)},
            // Ledges a block high in front of the first two, a slab under half of the third, stairs down.
            {new Body("husk", GROWN, 0, 1, -0.3, FRONT), new Body("husk", GROWN, 0, 1, -0.3, BACK), new Body("husk", GROWN, 0, 0.5, 0, FRONT),
                    new Body("husk", GROWN, 0, 3, 0.35, FRONT), new Body("wither_skeleton", "", 0, 3, 0.35, BACK)},
            // The corner of two walls, a hole two deep in front, a fence behind, a floor that goes.
            {new Body("husk", GROWN, 0.1, 0, 0.1, FRONT), new Body("husk", GROWN, 0, 0, 0.1, FRONT), new Body("husk", GROWN, 0, 0, -0.35, FRONT),
                    new Body("husk", GROWN, 0, 2, 0, SIDE)}
    };

    private static final List<LivingEntity> BODIES = new ArrayList<>();
    private static int fov;
    private static Vec3 middle = Vec3.ZERO;

    private RagdollSteps() {}

    static List<Step> steps(Minecraft mc) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("ragdoll", 20, () -> {
            fov = mc.options.fov().get();
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            DevGame.hideHud(mc, true);
            DevGame.command(mc, "difficulty easy");
            DevGame.command(mc, format("tp @s %d %d %d 0 5", X + 7, Y, Z - 12));
        }));
        steps.add(new Step("ragdoll-ground", 40, () -> {
            int z = Z + 10;
            DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:stone", X - 1, Y, z, X + SPACING + 1, Y, z + 2));
            DevGame.command(mc, format("setblock %d %d %d minecraft:stone_slab", X + 2 * SPACING, Y, z));
            for (int step = 0; step < 4; step++) {
                DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:stone", X + 3 * SPACING - 1, Y, z + 1 - step, X + 4 * SPACING + 1, Y + 2 - step, z + 3 - step));
                if (step < 3) DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:stone_stairs[facing=south]", X + 3 * SPACING - 1, Y + 2 - step, z - step, X + 4 * SPACING + 1, Y + 2 - step, z - step));
            }
            z = Z + 20;
            DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:glass", X - 1, Y, z + 1, X + 1, Y + 2, z + 1));
            DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:glass", X + 1, Y, z - 1, X + 1, Y + 2, z + 1));
            DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:air", X + SPACING, Y - 2, z - 1, X + SPACING, Y - 1, z - 1));
            DevGame.command(mc, format("setblock %d %d %d minecraft:oak_fence", X + 2 * SPACING, Y, z));
            DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:glass", X + 3 * SPACING - 1, Y + 1, z - 1, X + 3 * SPACING + 1, Y + 1, z + 1));
        }));
        for (int row = 0; row < ROWS.length; row++) row(steps, mc, row);
        steps.add(new Step("ragdoll-dig", 0, () -> {
            int z = Z + 20;
            DevGame.command(mc, format("fill %d %d %d %d %d %d minecraft:air", X + 3 * SPACING - 1, Y + 1, z - 1, X + 3 * SPACING + 1, Y + 1, z + 1));
            Vec3 at = new Vec3(X + 3 * SPACING + 0.5, Y + 0.8, z + 0.5);
            DevCamera.lookAt(at.add(-2.5, 1.6, -3.5), at);
        }));
        for (int i = 0; i < 16; i++) {
            String name = format("ragdoll-dug-%02d", i);
            steps.add(new Step("ragdoll-dug", 0, () -> DevAutoTest.shot(mc, name)));
        }
        steps.add(new Step("ragdoll-dug-rest", 60, () -> {}));
        steps.add(new Step("ragdoll-dug-check", 0, () -> checkRow("dug")));
        walked(steps, mc);
        steps.add(new Step("ragdoll-end", 5, () -> {
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
            Corpses.clear();
            DevCamera.lookAt(null, Vec3.ZERO);
            mc.options.fov().set(fov);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            DevGame.command(mc, "kill @e[tag=" + TAG + "]");
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, "difficulty peaceful");
            DevGame.hideHud(mc, false);
            mc.options.chatVisibility().set(ChatVisiblity.FULL);
        }));
        return steps;
    }

    private static void row(List<Step> steps, Minecraft mc, int row) {
        Body[] bodies = ROWS[row];
        int z = Z + 10 * row;
        String name = "ragdoll-" + new String[] {"flat", "ledges", "walls"}[row];
        steps.add(new Step(name, 30, () -> {
            BODIES.clear();
            Corpses.clear();
            Blood.clear();
            DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]");
            DevGame.command(mc, format("tp @s %d %d %d 0 5", X + 7, Y, z - 8));
            for (int i = 0; i < bodies.length; i++) {
                Body body = bodies[i];
                DevGame.command(mc, format("summon minecraft:%s %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[%.0ff,0f],Tags:[\"%s\"]%s}",
                        body.kind, X + i * SPACING + 0.5 + body.dx, Y + body.dy, z + 0.5 + body.dz, body.yaw, TAG, body.data));
            }
            middle = new Vec3(X + (bodies.length - 1) * SPACING / 2.0 + 0.5, Y + 0.7, z);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.fov().set(60);
            DevCamera.lookAt(middle.add(-1.5, 3.2, -7.0), middle);
        }));
        steps.add(new Step(name + "-behead", 0, () -> {
            for (Entity entity : mc.level.entitiesForRendering()) if (entity instanceof LivingEntity living && !(entity instanceof LocalPlayer) && living.isAlive() && Math.abs(entity.getZ() - z) < 4.0) BODIES.add(living);
            if (BODIES.size() != bodies.length) DevAutoTest.fail(BODIES.size() + " bodies to behead, not " + bodies.length);
            DevGame.command(mc, "limb @e[tag=" + TAG + "] head remove");
        }));
        for (int i = 0; i < FILMED; i++) {
            String shot = format("%s-%02d", name, i);
            steps.add(new Step(name + "-film", 0, () -> DevAutoTest.shot(mc, shot)));
        }
        steps.add(new Step(name + "-rest", 90, () -> DevGame.command(mc, "kill @e[type=nolimbsleft:severed_limb]")));
        steps.add(new Step(name + "-check", 0, () -> {
            DevAutoTest.shot(mc, name + "-rest");
            checkRow(name);
        }));
        for (int i = 0; i < bodies.length; i++) {
            int body = i;
            steps.add(new Step(name + "-close", 2, () -> {
                if (body >= BODIES.size()) return;
                Corpse corpse = Corpses.of(BODIES.get(body));
                if (corpse == null) return;
                Vector3d at = corpse.ragdoll().boxes().get(0).position(1.0, new Vector3d());
                mc.options.fov().set(45);
                DevCamera.lookAt(new Vec3(at.x - 0.6, at.y + 2.0, at.z - 2.6), new Vec3(at.x, at.y, at.z));
            }));
            steps.add(new Step(name + "-close-shot", 0, () -> DevAutoTest.shot(mc, name + "-close-" + body)));
        }
    }

    /** A player walks, then runs, into the bodies of the last row that lie on the floor, seen by them and from the side. */
    private static void walked(List<Step> steps, Minecraft mc) {
        for (boolean runs : new boolean[] {false, true}) {
            String name = runs ? "ragdoll-run" : "ragdoll-walk";
            Vector3d[] from = new Vector3d[1];
            steps.add(new Step(name, 12, () -> {
                Corpse corpse = BODIES.size() < 4 ? null : Corpses.of(BODIES.get(3));
                if (corpse == null) {
                    DevAutoTest.fail("no body to walk into");
                    return;
                }
                from[0] = corpse.ragdoll().boxes().get(0).position(1.0, new Vector3d());
                Vec3 at = new Vec3(from[0].x, Y, from[0].z);
                DevGame.command(mc, format("tp @s %.2f %d %.2f 0 30", at.x, Y, at.z - 3.2));
                mc.options.fov().set(60);
                DevCamera.lookAt(at.add(4.0, 2.2, -0.6), at.add(0.0, 0.4, 0.0));
            }));
            steps.add(new Step(name + "-go", 4, () -> {
                mc.options.keyUp.setDown(true);
                mc.options.keySprint.setDown(runs);
            }));
            for (int i = 0; i < 14; i++) {
                String shot = format("%s-%02d", name, i);
                steps.add(new Step(name + "-film", 0, () -> DevAutoTest.shot(mc, shot)));
            }
            steps.add(new Step(name + "-stop", 50, () -> {
                mc.options.keyUp.setDown(false);
                mc.options.keySprint.setDown(false);
            }));
            steps.add(new Step(name + "-check", 0, () -> {
                Corpse corpse = BODIES.size() < 4 ? null : Corpses.of(BODIES.get(3));
                if (corpse == null || from[0] == null) return;
                double moved = corpse.ragdoll().boxes().get(0).position(1.0, new Vector3d()).distance(from[0]);
                DevAutoTest.log(format("%s: the body moved %.2f blocks", name, moved));
                if (moved < 0.01) DevAutoTest.fail("the body did not move when walked into");
                checkRow(name);
            }));
        }
    }

    /** Every body at rest, its trunk held up, none of its boxes' middles in a block. */
    private static void checkRow(String name) {
        for (int i = 0; i < BODIES.size(); i++) {
            LivingEntity body = BODIES.get(i);
            String who = name + " " + i + " (" + body.getType().toShortString() + ")";
            Corpse corpse = Corpses.of(body);
            if (corpse == null) {
                DevAutoTest.fail("no corpse of " + who);
                continue;
            }
            if (!corpse.ragdoll().isAsleep()) DevAutoTest.fail(who + " is not at rest");
            boolean held = false;
            Vector3d at = new Vector3d();
            Minecraft mc = Minecraft.getInstance();
            for (RigidBox box : corpse.ragdoll().boxes()) {
                held |= box.isHeld();
                box.position(1.0, at);
                if (!mc.level.noCollision(new AABB(at.x, at.y, at.z, at.x, at.y, at.z).inflate(0.03))) DevAutoTest.fail(who + " lies in a block at " + at);
            }
            if (!held) DevAutoTest.fail(who + " floats");
            double gap = corpse.ragdoll().joints().stream().mapToDouble(joint -> joint.gap()).max().orElse(0.0);
            DevAutoTest.log(format("%s at rest at %.2f %.2f %.2f, widest joint %.4f, drawn %d times", who, body.getX(), body.getY(), body.getZ(), gap, Corpses.drawn(body)));
        }
    }

    private static String format(String pattern, Object... args) {
        return String.format(Locale.ROOT, pattern, args);
    }
}
