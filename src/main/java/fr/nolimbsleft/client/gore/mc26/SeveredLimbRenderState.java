package fr.nolimbsleft.client.gore.mc26;

import fr.nolimbsleft.client.gore.SeveredLimbDrawing;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.jetbrains.annotations.Nullable;

/** What {@link SeveredLimbRenderer} draws a torn-off limb from (26.x), taken once per frame. */
public final class SeveredLimbRenderState extends EntityRenderState {

    /** Null for a head with a spine, drawn with it by {@code HeadRenderer}: here only its shadow. */
    @Nullable
    public SeveredLimbDrawing.Piece piece;
}
