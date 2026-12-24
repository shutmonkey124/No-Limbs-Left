package fr.nolimbsleft.mixin.client;

import fr.nolimbsleft.client.mob.SeparateArms;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.WitchModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=26.1 {
/*import fr.nolimbsleft.client.mob.mc26.MobLimbs;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.injection.Coerce;
*///?} else {
import fr.nolimbsleft.client.mob.mc1.MobLimbs;
import net.minecraft.world.entity.Entity;
//?}

/**
 * Client side, every loader: the villagers' and the witch's models get two arms of their own ({@link SeparateArms}), beside their
 * crossed ones, posed each time vanilla poses the rest. Before 26.1 the witch's model is a villager's.
 */
//? if >=26.1 {
/*@Mixin({VillagerModel.class, WitchModel.class})
*///?} else {
@Mixin(VillagerModel.class)
//?}
public abstract class VillagerModelMixin implements SeparateArms.Holder {

    // Not shadowed: a mixin of several classes cannot.
    @Unique
    private ModelPart nolimbsleft$head;
    @Unique
    private ModelPart nolimbsleft$rightLeg;
    @Unique
    private ModelPart nolimbsleft$leftLeg;
    @Unique
    private SeparateArms nolimbsleft$arms;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void nolimbsleft$separateArms(ModelPart root, CallbackInfo ci) {
        nolimbsleft$head = root.getChild("head");
        nolimbsleft$rightLeg = root.getChild("right_leg");
        nolimbsleft$leftLeg = root.getChild("left_leg");
        if (root.hasChild("arms") && root.getChild("arms").hasChild("right_hand")) nolimbsleft$arms = SeparateArms.baby();
        else nolimbsleft$arms = SeparateArms.grown(SeparateArms.Hands.SKIN, (Object) this instanceof WitchModel ? 128.0F : 64.0F);
    }

    //? if >=26.1 {
    /*@Inject(method = {"setupAnim(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)V",
            "setupAnim(Lnet/minecraft/client/renderer/entity/state/WitchRenderState;)V"}, at = @At("TAIL"))
    private void nolimbsleft$poseArms(@Coerce LivingEntityRenderState state, CallbackInfo ci) {
        MobLimbs limbs = MobLimbs.of(state);
        if (limbs.isCrawling()) {
            nolimbsleft$arms.crawl(nolimbsleft$head, state.walkAnimationPos);
            return;
        }
        nolimbsleft$arms.hang(nolimbsleft$rightLeg, nolimbsleft$leftLeg);
        if (limbs.isDrinking()) nolimbsleft$arms.drink(limbs.isPresent(Limb.RIGHT_ARM));
    }
    *///?} else {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", at = @At("TAIL"))
    private void nolimbsleft$poseArms(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float headYaw, float headPitch,
                                     CallbackInfo ci) {
        MobLimbs limbs = MobLimbs.of(entity);
        if (limbs != null && limbs.isCrawling()) {
            nolimbsleft$arms.crawl(nolimbsleft$head, limbSwing);
            return;
        }
        nolimbsleft$arms.hang(nolimbsleft$rightLeg, nolimbsleft$leftLeg);
        if (limbs != null && limbs.isDrinking()) nolimbsleft$arms.drink(limbs.isPresent(Limb.RIGHT_ARM));
    }
    //?}

    @Override
    public SeparateArms nolimbsleft$separateArms() {
        return nolimbsleft$arms;
    }

    @Override
    public void nolimbsleft$setSeparateArms(SeparateArms arms) {
        nolimbsleft$arms = arms;
    }
}
