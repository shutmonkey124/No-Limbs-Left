package fr.nolimbsleft.mixin;

import fr.nolimbsleft.server.Grabs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * These procedures run outside Mob.serverAiStep. They can dismount the victim or
 * replace it with a new entity. Pause them only for the duration of a hold.
 * The client learns about the hold through the player passenger packet.
 */
@Pseudo
@Mixin(targets = {
        "net.mcreator.man.procedures.ManaggresiveOnEntityTickUpdateProcedure",
        "net.mcreator.man.procedures.ManfromthefogOnEntityTickUpdate2Procedure",
        "net.mcreator.borninchaosv.procedures.NightmareStalkerGonProcedure",
        "net.mcreator.theknocker.procedures.KnockerOnEntityTickUpdateProcedure",
        "net.mcreator.theknocker.procedures.KnockerstalkOnEntityTickUpdateProcedure",
        "net.mcreator.theknocker.procedures.KnockerstalklookedOnEntityTickUpdateProcedure",
        "net.mcreator.theknocker.procedures.KnockerswimOnEntityTickUpdateProcedure"
}, remap = false)
public abstract class KnockerTickMixin {
    @Inject(method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void nolimbsleft$holdStill(LevelAccessor level, double x, double y, double z, Entity victim, CallbackInfo ci) {
        if (victim != null && victim.getVehicle() instanceof Player
                && (level.isClientSide() || Grabs.isHeld(victim))) ci.cancel();
    }
}
