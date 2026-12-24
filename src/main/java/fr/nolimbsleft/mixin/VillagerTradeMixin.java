package fr.nolimbsleft.mixin;

import fr.nolimbsleft.server.VillagerRules;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Server side, every loader and version: a villager or a wandering trader held, or left without arms, shakes its head at whoever
 * comes to trade ({@link VillagerRules#canUseHands}).
 */
@Mixin({Villager.class, WanderingTrader.class})
public abstract class VillagerTradeMixin {

    @Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
    private void nolimbsleft$noHandsToTrade(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        AbstractVillager villager = (AbstractVillager) (Object) this;
        if (villager.level().isClientSide() || !villager.isAlive() || villager.isSleeping() || VillagerRules.canUseHands(villager)) return;
        if (player.getItemInHand(hand).is(Items.VILLAGER_SPAWN_EGG)) return;
        if (hand == InteractionHand.MAIN_HAND) VillagerRules.refuse(villager);
        cir.setReturnValue(InteractionResult.CONSUME);
    }
}
