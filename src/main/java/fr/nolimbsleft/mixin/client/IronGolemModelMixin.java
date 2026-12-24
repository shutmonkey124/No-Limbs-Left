package fr.nolimbsleft.mixin.client;

import fr.nolimbsleft.limb.GolemBody;
import fr.nolimbsleft.limb.Limb;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Client side, every loader and version: the iron golem's arms hang from its shoulders, and its head from the top of its torso
 * ({@link GolemBody}), instead of all three from the middle of its chest: where the mod tears them, and what it turns them about. The same boxes
 * in the same place with the same texels; vanilla only ever swings the arms forwards and back, which looks the same.
 */
@Mixin(IronGolemModel.class)
public abstract class IronGolemModelMixin {

    @ModifyArg(method = "createBodyLayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/geom/builders/LayerDefinition;create(Lnet/minecraft/client/model/geom/builders/MeshDefinition;II)Lnet/minecraft/client/model/geom/builders/LayerDefinition;"))
    private static MeshDefinition nolimbsleft$hangFromShoulders(MeshDefinition mesh) {
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -10.0F, -4.0F, 8.0F, 10.0F, 8.0F)
                .texOffs(24, 0).addBox(-1.0F, -3.0F, -6.0F, 2.0F, 4.0F, 2.0F), nolimbsleft$at(GolemBody.pivot(Limb.HEAD)));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(60, 21).addBox(-3.0F, -2.5F, -3.0F, 4.0F, 30.0F, 6.0F), nolimbsleft$at(GolemBody.pivot(Limb.RIGHT_ARM)));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(60, 58).addBox(-1.0F, -2.5F, -3.0F, 4.0F, 30.0F, 6.0F), nolimbsleft$at(GolemBody.pivot(Limb.LEFT_ARM)));
        return mesh;
    }

    @Unique
    private static PartPose nolimbsleft$at(Vector3fc place) {
        return PartPose.offset(place.x(), place.y(), place.z());
    }
}
