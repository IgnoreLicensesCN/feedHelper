package com.linearity.feedhelper.client.mixin;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.linearity.feedhelper.config.FeatureToggle.DISABLE_FOG;

import net.minecraft.client.renderer.LevelRenderer;

@Mixin(LevelRenderer.class)
public class WorldRendererMixin{
    @Inject(
            method = "addSkyPass",
            at = @At("HEAD"),
            cancellable = true
    )
    private void hasBlindnessOrDarkness(final FrameGraphBuilder frame, final CameraRenderState cameraState, final GpuBufferSlice skyFog, CallbackInfo cir){
        if (DISABLE_FOG.getBooleanValue()){
            cameraState.entityRenderState.doesMobEffectBlockSky = false;
        }
    }
}

