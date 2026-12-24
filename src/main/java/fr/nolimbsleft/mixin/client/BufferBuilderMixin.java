//? if >=1.21 {
package fr.nolimbsleft.mixin.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

/**
 * Client side, every loader (since 1.21), with Sodium and Iris only: the mod's faces, written vertex by
 * vertex, share a buffer with vanilla's model parts, which Sodium writes in one go ({@code push}, later
 * {@code sodium$push}). Under a shader pack, Iris counts the vertices as they are ended to make out the
 * faces, and gives each the normal of its four corners. A vertex is ended by the next one, but Sodium's do
 * not end the last before them: Iris was one short from there on, every face the mod drew later in that
 * buffer took corners of two, and its light was wrong, black at times. That last vertex is ended first.
 * After Sodium's own mixin, which adds the method: without it, nothing is changed.
 */
@Mixin(value = BufferBuilder.class, priority = 1500)
public abstract class BufferBuilderMixin {

    /** What Iris adds to leave the last vertex Sodium wrote out of its count; null without Iris. */
    @Unique
    @Nullable
    private static final VarHandle LIMBBYLIMB$IRIS_SKIPS_ONE = nolimbsleft$irisSkipsOne();

    @Shadow
    private void endLastVertex() {
        throw new AssertionError();
    }

    @Unique
    @Nullable
    private static VarHandle nolimbsleft$irisSkipsOne() {
        try {
            return MethodHandles.lookup().findVarHandle(BufferBuilder.class, "skipEndVertexOnce", boolean.class);
        } catch (ReflectiveOperationException absent) {
            return null;
        }
    }

    @Dynamic("Added by Sodium")
    @Inject(method = {"push", "sodium$push"}, at = @At("HEAD"), require = 0, remap = false)
    private void nolimbsleft$endVertexBefore(CallbackInfo ci) {
        endLastVertex();
    }

    /** Iris 1.12 still looks for the method's former name: told here that Sodium's last vertex does not count. */
    @Dynamic("Added by Sodium")
    @Inject(method = "sodium$push", at = @At("TAIL"), require = 0, remap = false)
    private void nolimbsleft$skipSodiumVertex(CallbackInfo ci) {
        if (LIMBBYLIMB$IRIS_SKIPS_ONE != null) LIMBBYLIMB$IRIS_SKIPS_ONE.set((BufferBuilder) (Object) this, true);
    }
}
//?}
