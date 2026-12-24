package fr.nolimbsleft.limb;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import java.util.Locale;

/** Server-side rest joints measured in model pixels, relative to the vanilla Y=24 foot plane.
 * No GeckoLib, renderer or third-party entity classes on the server class path. */
public enum HostileRig {
    FOG(45.25f, .4f, 4.025f,35.925f,0, 2.3f,22.55f,0),
    HOLLOW(34,0, 4,34,0, 2,22,0),
    NIGHTMARE(34.057f,-9.6f, 8.3f,30.2f,-2.3f, 3.73f,14.14f,4.95f),
    BRUISER(33.88f,-3.53f, 8.65f,29.83f,-.44f, 3.8f,15.8f,-.3f),
    THRASHER(39.5f,-.64f, 9.66f,34.8f,-.97f, 3.89f,15.15f,.68f),
    SPIRIT(48.8f,-1.53f, 5.79f,43.46f,-.58f, 2.85f,30.35f,.6f),
    CLOWN(25.7f,2, 7.04f,23.41f,2, 1.9f,12,2);

    private final Vector3fc[] joints = new Vector3fc[Limb.values().length];
    HostileRig(float head, float z, float ax,float ay,float az,float lx,float ly,float lz) {
        for (Limb limb : Limb.values()) {
            float side = limb.isRight() ? -1 : 1;
            joints[limb.ordinal()] = limb.isHead() ? new Vector3f(0,24-head,z)
                    : limb.isArm() ? new Vector3f(side*ax,24-ay,az) : new Vector3f(side*lx,24-ly,lz);
        }
    }

    public Vector3fc pivot(Limb limb) { return joints[limb.ordinal()]; }

    public static HostileRig of(Entity entity) {
        if (!(entity instanceof PathfinderMob)) return null;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return switch (id.getNamespace()) {
            case "man" -> switch (id.getPath()) {
                case "managgresive", "manfromthefog", "manfromthefogback" -> FOG;
                default -> null;
            };
            case "hollowreborn" -> id.getPath().equals("stalker") ? HOLLOW : null;
            case "born_in_chaos_v1" -> switch (id.getPath()) {
                case "nightmare_stalker" -> NIGHTMARE;
                case "zombie_bruiser" -> BRUISER;
                case "skeleton_thrasher", "skeleton_thrasher_not_despawn" -> THRASHER;
                case "seared_spirit", "seared_spirit_not_despawn" -> SPIRIT;
                case "zombie_clown", "zombie_clown_not_despawn" -> CLOWN;
                default -> null;
            };
            default -> null;
        };
    }

    /** Children inherit their parent's limb. Hollow Steve labels its sides from the viewer. */
    public Limb branch(String bone) {
        String name = bone.toLowerCase(Locale.ROOT).replace(' ', '_');
        return switch (name) {
            case "mainhead", "head", "h_head", "bone14" -> Limb.HEAD;
            case "left_arm", "armor_left" -> this == HOLLOW ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
            case "right_arm", "armor_right", "left_arm2" -> this == HOLLOW ? Limb.LEFT_ARM : Limb.RIGHT_ARM;
            case "left_leg" -> this == HOLLOW ? Limb.RIGHT_LEG : Limb.LEFT_LEG;
            case "right_leg" -> this == HOLLOW ? Limb.LEFT_LEG : Limb.RIGHT_LEG;
            default -> null;
        };
    }
}
