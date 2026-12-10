package dev.wtfpolar.mixin;

import dev.wtfpolar.manager.event_impl.CameraPositionEvent;
import dev.wtfpolar.manager.event_impl.EventRotation;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.module.impl.render.NoRender;
import dev.wtfpolar.module.impl.movement.Kodek;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Unique
    private EventRotation night$rotationEvent;

    @Unique
    private float night$originalYaw;

    @Unique
    private float night$originalPitch;

    @Unique
    private boolean night$inverseView;



    @Inject(method = "update", at = @At("HEAD"))
    private void onUpdateHead(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
        this.night$inverseView = thirdPerson && inverseView;
        if (focusedEntity != null) {
            this.night$originalYaw = focusedEntity.getYaw(tickProgress);
            this.night$originalPitch = focusedEntity.getPitch(tickProgress);
            this.night$rotationEvent = new EventRotation(this.night$originalYaw, this.night$originalPitch, tickProgress);
            this.night$rotationEvent.hook();
        } else {
            this.night$rotationEvent = null;
        }
    }
    @Redirect(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"))
    private void redirectSetRotation(Camera instance, float yaw, float pitch) {
        if (this.night$rotationEvent != null && (this.night$rotationEvent.getYaw() != this.night$originalYaw || this.night$rotationEvent.getPitch() != this.night$originalPitch)) {
            if (this.night$inverseView) {
                yaw = this.night$rotationEvent.getYaw() + 180.0F;
                pitch = -this.night$rotationEvent.getPitch();
            } else {
                yaw = this.night$rotationEvent.getYaw();
                pitch = this.night$rotationEvent.getPitch();
            }
        }
        dev.wtfpolar.module.impl.utils.AetherealHelper aethereal = dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE;
        if (aethereal != null && aethereal.isCameraDetached() && this.night$rotationEvent != null) {
            float td = this.night$rotationEvent.getPartialTicks();
            yaw = aethereal.getCameraYaw(td) + (this.night$inverseView ? 180.0F : 0.0F);
            pitch = this.night$inverseView ? -aethereal.getCameraPitch(td) : aethereal.getCameraPitch(td);
        }
        this.setRotation(yaw, pitch);
    }

    @Inject(method = "clipToSpace", at = @At("HEAD"), cancellable = true)
    private void onClipToSpace(float desiredCameraDistance, CallbackInfoReturnable<Float> cir) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isEnabled() && noRender.noCameraClip.getValue()) {
            cir.setReturnValue(desiredCameraDistance);
        }
    }

    @Shadow
    public abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Inject(method = "update", at = @At("TAIL"))
    private void kodek$raiseCamera(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
        Kodek kodek = Kodek.INSTANCE;
        if (kodek == null || !kodek.riding()) return;
        if (!MinecraftClient.getInstance().options.getPerspective().isFirstPerson()) return;
        float lift = kodek.cameraHeight();
        if (lift == 0f) return;
        Vec3d pos = ((Camera) (Object) this).getCameraPos();
        setPos(pos.x, pos.y + lift, pos.z);
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void zoom$dolly(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
        dev.wtfpolar.module.impl.render.Zoom zoom = dev.wtfpolar.module.impl.render.Zoom.get();
        if (zoom == null) return;
        float d = zoom.cameraDolly();
        if (d <= 0.001F) return;
        Camera self = (Camera) (Object) this;
        org.joml.Vector3f fwd = new org.joml.Vector3f(0.0F, 0.0F, -1.0F).rotate(self.getRotation());
        Vec3d dir = new Vec3d(fwd.x, fwd.y, fwd.z);
        Vec3d p = self.getCameraPos();
        setPos(p.x + dir.x * d, p.y + dir.y * d, p.z + dir.z * d);
    }

    @Shadow
    private Vec3d pos;

    @Shadow @Final
    private BlockPos.Mutable blockPos;

    @Inject(method = "setPos(Lnet/minecraft/util/math/Vec3d;)V", at = @At("HEAD"), cancellable = true)
    private void posHook(Vec3d pos, CallbackInfo ci) {
        CameraPositionEvent event = new CameraPositionEvent(pos);
        event.hook();
        this.pos = pos = event.getPos();
        blockPos.set(pos.x,pos.y,pos.z);
        ci.cancel();
    }
}
