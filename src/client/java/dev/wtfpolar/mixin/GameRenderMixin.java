package dev.wtfpolar.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.wtfpolar.Client;
import dev.wtfpolar.module.impl.render.NoRender;
import dev.wtfpolar.screen.Menu;
import dev.wtfpolar.inventorypreset.InventoryPresetOverlay;
import dev.wtfpolar.screen.HandsEditor;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.player.Spectator;
import dev.wtfpolar.utils.render.RenderUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.wtfpolar.module.impl.render.Zoom;

@Mixin(GameRenderer.class)
public abstract class GameRenderMixin {

    @Inject(method = "close", at = @At("RETURN"))
    private void onClose(CallbackInfo ci) {
        if (Client.get() != null && Client.get().render2D() != null) {
            Client.get().render2D().close();
        }
    }

    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    @Final
    private GuiRenderer guiRenderer;

    @Shadow
    @Final
    private FogRenderer fogRenderer;

    @Shadow
    @Final
    GuiRenderState guiState;

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", shift = At.Shift.AFTER))
    private void afterGuiRender(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        if (client.world == null || client.player == null) return;
        if (isLoadingScreen(client.currentScreen)) return;
        if (client.getOverlay() != null) return;
        if (!shouldRenderOnTop(client.currentScreen)) return;

        guiState.clear();

        int mouseX = (int) client.mouse.getScaledX(client.getWindow());
        int mouseY = (int) client.mouse.getScaledY(client.getWindow());
        float tickDelta = tickCounter.getTickProgress(false);

        DrawContext context = new DrawContext(client, guiState, mouseX, mouseY);

        if (client.currentScreen instanceof Menu menu) {
            menu.renderOverlay(context, tickCounter);
        }

        if (client.currentScreen instanceof dev.wtfpolar.screen.dropdown.DropdownGui dropdownGui) {
            dropdownGui.renderOverlay(context);
        }

        var auction = dev.wtfpolar.autobuy.delta.AuctionControls.Controls.active;
        if (auction != null && auction.screen() == client.currentScreen) {
            auction.renderOverlay(context, mouseX, mouseY);
        }

        if (client.currentScreen instanceof InventoryScreen) {
            InventoryPresetOverlay.render(context, mouseX, mouseY);
        }

        guiRenderer.render(fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
    }

    @ModifyExpressionValue(method = "renderWorld", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 0))
    private float onNauseaDistortion(float original) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreZalupa.getValue()) {
            return 0.0F;
        }
        return original;
    }

    @Inject(method = "showFloatingItem", at = @At("HEAD"), cancellable = true)
    private void onShowFloatingItem(net.minecraft.item.ItemStack stack, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.ignoreTotemPop.getValue()) {
            ci.cancel();
        }
    }
    @Unique
    private boolean shouldRenderOnTop(Screen screen) {
        if (screen == null) return true;
        if (screen instanceof Menu) return true;
        if (screen instanceof dev.wtfpolar.screen.dropdown.DropdownGui) return true;
        var auction = dev.wtfpolar.autobuy.delta.AuctionControls.Controls.active;
        if (auction != null && auction.screen() == screen && auction.wantsOverlay()) return true;

        if (screen instanceof ChatScreen) return true;

        return screen instanceof InventoryScreen;
    }

    @Unique
    private boolean isLoadingScreen(Screen screen) {
        if (screen == null) return false;
        String className = screen.getClass().getSimpleName().toLowerCase();
        String fullName = screen.getClass().getName().toLowerCase();
        if (className.contains("loading")) return true;
        if (className.contains("progress")) return true;
        if (className.contains("connecting")) return true;
        if (className.contains("downloading")) return true;
        if (className.contains("terrain")) return true;
        if (className.contains("generating")) return true;
        if (className.contains("saving")) return true;
        if (className.contains("reload")) return true;
        if (className.contains("resource")) return true;
        if (className.contains("pack")) return true;
        if (fullName.contains("mojang")) return true;
        return false;
    }

    @Shadow
    public abstract float getFov(Camera camera, float tickDelta, boolean changingFov);

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void zoom$fov(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        Zoom zoom = Zoom.get();
        if (zoom == null || !changingFov) return;
        float base = cir.getReturnValueF();
        float out = zoom.applyFov(base);
        if (out != base) cir.setReturnValue(out);
    }

    @Shadow
    @Final
    private Camera camera;

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void spectator$hideHand(CallbackInfo ci) {
        if (Spectator.isActive()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "renderWorld",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;draw()V",
                    shift = At.Shift.AFTER
            )
    )
    private void captureHandsForEditor(RenderTickCounter tickCounter, CallbackInfo ci) {
        HandsEditor editor = HandsEditor.getInstance();
        if (editor.isActive()) {
            editor.captureAfterHands();
        }
    }

    @Inject(method = "renderWorld", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiler/Profiler;swap(Ljava/lang/String;)V", args = {"ldc=hand"}))
    public void hookWorldRender(RenderTickCounter tickCounter, CallbackInfo ci, @Local(ordinal = 0) Matrix4f projection, @Local(ordinal = 1) Matrix4f view, @Local(ordinal = 0) float tickDelta, @Local MatrixStack matrixStack) {
        if (client.world == null || client.player == null) return;

        MatrixStack worldSpaceStack = new MatrixStack();

        worldSpaceStack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch()));
        worldSpaceStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(camera.getYaw() + 180.0F));

        RenderUtil.Render3D.lastProjMat.set(client.gameRenderer.getBasicProjectionMatrix(getFov(camera, tickDelta, true)));
        RenderUtil.Render3D.lastModMat.set(RenderSystem.getModelViewMatrix());
        RenderUtil.Render3D.lastWorldSpaceMatrix.set(worldSpaceStack.peek().getPositionMatrix());
        Projection.beginFrame();
    }
}
