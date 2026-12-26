package io.github.radishsprouts.lightlite.mixin;

//? if forge && >=26.1 {
/*import net.minecraft.client.renderer.state.level.LevelRenderState;
*///?} elif (forge && >=1.21.11) || (neoforge && >=1.21.11 && <26.1) {
/*import net.minecraft.client.renderer.state.LevelRenderState;
*///?}
//? if (forge && >=1.21.11) || (neoforge && >=1.21.11 && <26.1) {
/*import com.mojang.blaze3d.vertex.PoseStack;
import io.github.radishsprouts.lightlite.render.OverlayRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/**
 * Submits the overlay after the level's entities, on Forge and on NeoForge 1.21.11.
 * An empty placeholder elsewhere, which must be left out of the mixin config there.
 */
//? if (forge && >=1.21.11) || (neoforge && >=1.21.11 && <26.1) {
/*@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "submitEntities", at = @At("RETURN"))
    private void lightlite$submitOverlay(PoseStack poseStack, LevelRenderState levelRenderState,
                                         SubmitNodeCollector collector, CallbackInfo ci) {
        OverlayRenderer.get().renderSubmit(poseStack, collector, levelRenderState.cameraRenderState.pos);
    }
}
*///?} else {
public abstract class LevelRendererMixin {
}
//?}
