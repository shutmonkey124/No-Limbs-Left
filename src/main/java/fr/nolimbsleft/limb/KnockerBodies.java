package fr.nolimbsleft.limb;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;

/** The Knocker 1.5.2 uses a standard humanoid model in each of these forms. */
final class KnockerBodies {
    private KnockerBodies() {}

    static boolean matches(Entity entity) {
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (!"the_knocker".equals(id.getNamespace())) return false;
        return switch (id.getPath()) {
            case "knocker", "knockerstalk", "knockerstalklooked", "knockerswim" -> true;
            default -> false;
        };
    }
}
