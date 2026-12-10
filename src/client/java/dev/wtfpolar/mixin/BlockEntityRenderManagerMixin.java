package dev.wtfpolar.mixin;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.wtfpolar.module.impl.render.Optimka;
import dev.wtfpolar.utils.other.Instance;

@Mixin(BlockEntityRenderManager.class)
public class BlockEntityRenderManagerMixin {

    @Shadow
    private Vec3d cameraPos;

    @Inject(method = "getRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private <E extends BlockEntity, S extends BlockEntityRenderState> void optimka$cullBlockEntityState(
            E blockEntity, float tickProgress, ModelCommandRenderer.CrumblingOverlayCommand crumblingOverlay,
            CallbackInfoReturnable<S> cir) {
        Optimka optimka = Instance.get(Optimka.class);
        if (blockEntity != null && cameraPos != null && optimka != null
                && optimka.cullsBlockEntity(blockEntity.getPos(), cameraPos)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void optimka$cullBlockEntity(BlockEntityRenderState state, MatrixStack matrices,
                                         OrderedRenderCommandQueue queue, CameraRenderState camera,
                                         CallbackInfo ci) {
        Optimka optimka = Instance.get(Optimka.class);
        if (state != null && optimka != null && camera != null
                && optimka.cullsBlockEntity(state.pos, camera.pos)) {
            ci.cancel();
        }
    }
}
