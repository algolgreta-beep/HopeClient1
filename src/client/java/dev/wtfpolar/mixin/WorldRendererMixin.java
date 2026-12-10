package dev.wtfpolar.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import org.jspecify.annotations.Nullable;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.module.impl.render.NoRender;
import dev.wtfpolar.module.impl.render.ShaderEsp;
import dev.wtfpolar.module.impl.render.Ambience;
import dev.wtfpolar.module.impl.render.GlassVapor;
import dev.wtfpolar.module.impl.render.JumpCircle;
import dev.wtfpolar.module.impl.render.Optimka;
import dev.wtfpolar.utils.other.Instance;
import dev.wtfpolar.utils.render.ShaderSkyRenderer;
import dev.wtfpolar.utils.render.optimization.OcclusionCuller;
import dev.wtfpolar.utils.render.shader.WetWorldRenderer;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.util.ObjectAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.client.render.WorldRenderer.class)
public class WorldRendererMixin {
    @Inject(method = "pushEntityRenders", at = @At("TAIL"))
    private void apple$renderPetrik(MatrixStack matrices, net.minecraft.client.render.state.WorldRenderState state,
                                   net.minecraft.client.render.command.OrderedRenderCommandQueue queue, CallbackInfo ci) {
        dev.wtfpolar.module.impl.render.Petrik pet = dev.wtfpolar.module.impl.render.Petrik.get();
        if (pet != null && pet.isEnabled()) pet.render(matrices, queue, state.cameraRenderState);
    }

    @Shadow private @Nullable Framebuffer entityOutlineFramebuffer;

    @Inject(method = "fillEntityRenderStates", at = @At("HEAD"), require = 0)
    private void optimka$beginCullFrame(CallbackInfo ci) {
        Optimka optimka = Instance.get(Optimka.class);
        if (optimka != null && optimka.isEnabled()) {
            OcclusionCuller.beginFrame();
        }
    }

    @Inject(method = "drawEntityOutlinesFramebuffer", at = @At("HEAD"), cancellable = true, require = 0)
    private void espCancelOutlineDraw(CallbackInfo ci) {
        ShaderEsp esp = ShaderEsp.getInstance();
        if (esp != null && esp.isEnabled() && !ShaderEsp.getAllTargets().isEmpty()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "method_62215",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/SkyRendering;renderTopSky(I)V",
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    private static void renderShaderSkyLayer(GpuBufferSlice fogBuffer, SkyRenderState skyRenderState, SkyRendering skyRendering, CallbackInfo ci) {
        if (skyRenderState != null) {
            WetWorldRenderer.captureSky(skyRenderState.sunAngle, skyRenderState.skyColor);
        }

        Ambience shaderSky = Ambience.get();
        if (shaderSky == null || !shaderSky.isEnabled() || shaderSky.skyMode.getValue().equals("Blur")) return;

        ShaderSkyRenderer.getInstance().renderCelestialShader();
        dev.wtfpolar.utils.render.SkyImagesRenderer.getInstance().render();
    }

    @Inject(method = "drawBlockOutline", at = @At("HEAD"), cancellable = true, require = 0)
    private void apple$hideVanillaBlockOutline(CallbackInfo ci) {
        dev.wtfpolar.module.impl.render.BlockOverlay overlay = dev.wtfpolar.module.impl.render.BlockOverlay.getInstance();
        if (overlay != null && overlay.shouldHideVanillaOutline()) ci.cancel();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void publishWorldRenderEvent(
            ObjectAllocator allocator, RenderTickCounter tickCounter, boolean renderBlockOutline, Camera camera, Matrix4f positionMatrix, Matrix4f basicProjectionMatrix, Matrix4f projectionMatrix, GpuBufferSlice fogBuffer, Vector4f fogColor, boolean renderSky, CallbackInfo ci
    ) {


        MatrixStack stack = new MatrixStack();
        Matrix4f basePositionMatrix = new Matrix4f(positionMatrix);
        stack.multiplyPositionMatrix(new Matrix4f(basePositionMatrix));

        var atmosphere = dev.wtfpolar.Client.get().moduleManager().get(dev.wtfpolar.module.impl.render.Atmosphere.class);
        if (atmosphere != null) atmosphere.renderTerrain(positionMatrix, projectionMatrix);

        new EventRender3D(stack, tickCounter.getTickProgress(true)).hook();

        ShaderEsp.getInstance().customFboReference = this.entityOutlineFramebuffer;

        if(ShaderEsp.getInstance().isEnabled()) {
            ShaderEsp.getInstance().onRender3D();
        }

        Ambience shaderSky = Ambience.get();
        if (shaderSky != null && shaderSky.isEnabled()) {
            ShaderSkyRenderer.getInstance().renderSky();

            if (shaderSky.wetWorld.getValue()) {
                WetWorldRenderer.getInstance().render(
                        positionMatrix,
                        projectionMatrix,
                        shaderSky.wetReflection.getValue() / 100.0f,
                        shaderSky.wetAmount.getValue() / 100.0f,
                        shaderSky.getWetSteps()
                );
            }
        }
        GlassVapor vapor = GlassVapor.getInstance();
        if (vapor != null && vapor.isEnabled()) {
            vapor.render(positionMatrix, projectionMatrix, camera, tickCounter.getTickProgress(true));
        }
        JumpCircle jumpCircle = JumpCircle.getInstance();
        if (jumpCircle != null && jumpCircle.isEnabled()) {
            jumpCircle.renderShockwaves(positionMatrix, projectionMatrix, camera);
        }
    }

    @Inject(method = "hasBlindnessOrDarkness", at = @At("HEAD"), cancellable = true)
    private void onHasBlindnessOrDarkness(Camera camera, CallbackInfoReturnable<Boolean> cir) {
        NoRender noRender = NoRender.getInstance();
        if (noRender == null || !noRender.isEnabled()) return;

        Entity entity = camera.getFocusedEntity();
        if (!(entity instanceof LivingEntity livingEntity)) return;

        boolean hasBlindness = livingEntity.hasStatusEffect(StatusEffects.BLINDNESS);
        boolean hasDarkness = livingEntity.hasStatusEffect(StatusEffects.DARKNESS);

        if (noRender.ignoreZalupa.getValue() && hasBlindness && !hasDarkness) {
            cir.setReturnValue(false);
        }

        if (noRender.ignoreZalupa.getValue() && hasDarkness && !hasBlindness) {
            cir.setReturnValue(false);
        }

        if (noRender.ignoreZalupa.getValue()) {
            cir.setReturnValue(false);
        }
    }

}
