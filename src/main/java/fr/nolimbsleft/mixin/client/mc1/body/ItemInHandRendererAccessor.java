package fr.nolimbsleft.mixin.client.mc1.body;

import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Client side, every loader (1.x): the items the vanilla first-person hands draw (they lag behind the
 * player's for the hands' swap animation), read by {@code body.mc1.FirstPersonBody}.
 */
@Mixin(ItemInHandRenderer.class)
public interface ItemInHandRendererAccessor {

    @Accessor("mainHandItem")
    ItemStack nolimbsleft$mainHandItem();

    @Accessor("offHandItem")
    ItemStack nolimbsleft$offHandItem();
}
