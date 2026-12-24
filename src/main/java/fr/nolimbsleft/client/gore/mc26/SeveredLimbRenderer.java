package fr.nolimbsleft.client.gore.mc26;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.nolimbsleft.client.gore.HeadRenderer;
import fr.nolimbsleft.client.gore.SeveredLimbDrawing;
import fr.nolimbsleft.client.render.mc26.SubmitTarget;
import fr.nolimbsleft.limb.SeveredLimb;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a {@link SeveredLimb} (26.x), but a head with a spine ({@link HeadRenderer} does, with it): its
 * state taken once per frame, drawn by {@link SeveredLimbDrawing}, with the entity's shadow. Twin of
 * {@code mc1.SeveredLimbRenderer}.
 */
public final class SeveredLimbRenderer extends EntityRenderer<SeveredLimb, SeveredLimbRenderState> {

    public SeveredLimbRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = SeveredLimbDrawing.SHADOW_RADIUS;
    }

    @Override
    public SeveredLimbRenderState createRenderState() {
        return new SeveredLimbRenderState();
    }

    @Override
    public void extractRenderState(SeveredLimb severed, SeveredLimbRenderState state, float partialTick) {
        super.extractRenderState(severed, state, partialTick);
        Vec3 offset = SeveredLimbDrawing.offset(severed, partialTick);
        state.x += offset.x;
        state.y += offset.y;
        state.z += offset.z;
        state.piece = SeveredLimbDrawing.piece(severed, partialTick);
    }

    @Override
    public void submit(SeveredLimbRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.piece != null) SeveredLimbDrawing.draw(state.piece, state.lightCoords, poseStack, new SubmitTarget(collector));
        super.submit(state, poseStack, collector, camera);
    }
}
