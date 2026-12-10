package dev.wtfpolar.module.impl.render;

import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.*;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.other.Instance;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.RenderPassInfo;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

@ModuleInfo(name = "Petrik", category = Category.RENDER, desc = "Заец Петрик — питомец с анимациями GeckoLib")
public final class Petrik extends Module implements GeoAnimatable {
    public final SliderSetting size = new SliderSetting(this, "Размер", 1F, 0.5F, 1.5F, 0.05F);
    public final SliderSetting distance = new SliderSetting(this, "Расстояние", 1.8F, 1F, 4F, 0.1F);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.petrik.idle");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.petrik.run");
    private static final RawAnimation JUMP = RawAnimation.begin().thenLoop("animation.petrik.jump");
    private Vec3d position, previous;
    private float yaw, previousYaw;
    private double velocityY;
    private boolean moving, airborne;
    private int blockedTicks;
    private Object world;
    private GeoObjectRenderer<Petrik, Void, GeoRenderState> renderer;

    public static Petrik get() { return Instance.get(Petrik.class); }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Petrik>("locomotion", 3,
                state -> state.setAndContinue(airborne ? JUMP : moving ? RUN : IDLE)));
    }
    @Override protected void onEnable() { reset(); }
    @Override protected void onDisable() { reset(); }
    @EventHandler public void onWorld(WorldLoadEvent event) { reset(); }
    private void reset() { position = previous = null; world = null; velocityY = 0; blockedTicks = 0; moving = airborne = false; }

    private Box box(Vec3d p) {
        double radius = 0.21 * size.getValue();
        return new Box(p.x-radius,p.y+0.02,p.z-radius,p.x+radius,p.y+0.68*size.getValue(),p.z+radius);
    }
    private boolean free(Vec3d p) { return mc.world.isSpaceEmpty(box(p)); }
    private Vec3d spawn() {
        Vec3d owner = mc.player.getEntityPos();
        for (int i=0; i<8; i++) {
            double angle = Math.toRadians(mc.player.getYaw()+i*45);
            Vec3d p = owner.add(Math.cos(angle)*1.4,0,Math.sin(angle)*1.4);
            if (mc.world.isChunkLoaded(BlockPos.ofFloored(p)) && free(p)) return p;
        }
        return owner;
    }
    @EventHandler public void onTick(EventUpdate event) {
        if (mc.world == null || mc.player == null) { reset(); return; }
        if (world != mc.world || position == null || position.squaredDistanceTo(mc.player.getEntityPos()) > 400 || blockedTicks > 80) {
            position = previous = spawn(); world = mc.world;
            yaw = previousYaw = mc.player.getYaw(); velocityY = 0; blockedTicks = 0;
        }
        previous = position; previousYaw = yaw;
        Vec3d delta = mc.player.getEntityPos().subtract(position);
        double horizontal = Math.sqrt(delta.x*delta.x+delta.z*delta.z);
        moving = horizontal > distance.getValue() || (delta.y > 0.6 && horizontal > 0.3);
        boolean grounded = !free(position.add(0,-0.08,0));
        if (moving && horizontal > 0.01) {
            double step = Math.min(0.25, Math.max(0.08,(horizontal-distance.getValue())*0.13));
            Vec3d motion = new Vec3d(delta.x/horizontal*step,0,delta.z/horizontal*step);
            Vec3d next = position.add(motion);
            if (free(next) && mc.world.isChunkLoaded(BlockPos.ofFloored(next))) {
                position = next; blockedTicks = 0;
            } else {
                blockedTicks++;
                boolean canJump = free(next.add(0,1.05,0)) && free(position.add(0,0.5,0));
                if (grounded && canJump) velocityY = 0.42;
                if (grounded && !canJump) {
                    for (int side : new int[]{1,-1}) {
                        Vec3d detour = position.add(-motion.z*side,0,motion.x*side);
                        if (free(detour)) { position = detour; break; }
                    }
                }
            }
            yaw += MathHelper.clamp(MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-delta.x,delta.z))-yaw),-22F,22F);
        } else {
            yaw += MathHelper.clamp(MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-delta.x,delta.z))-yaw),-6F,6F);
        }
        if (grounded && velocityY <= 0) velocityY = 0;
        if (velocityY != 0) {
            int steps = Math.max(1,(int)Math.ceil(Math.abs(velocityY)/0.025));
            double dy = velocityY/steps;
            for (int i=0;i<steps;i++) {
                Vec3d next = position.add(0,dy,0);
                if (free(next)) position = next;
                else { velocityY = 0; break; }
            }
        }
        airborne = free(position.add(0,-0.05,0));
        if (airborne || velocityY > 0) velocityY = Math.max(-0.8,(velocityY-0.08)*0.98);
        moving = position.subtract(previous).horizontalLengthSquared() > 0.0001;
    }

    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
        if (!isEnabled() || position == null || mc.player == null || mc.world != world) return;
        if (renderer == null) renderer = new GeoObjectRenderer<>(new Model()) {
            @Override public void adjustRenderPose(RenderPassInfo<GeoRenderState> info) { }
        };
        float partial = mc.getRenderTickCounter().getTickProgress(true);
        Vec3d p = previous.lerp(position,partial).subtract(camera.pos);
        matrices.push();
        try {
            matrices.translate(p.x,p.y,p.z);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180-MathHelper.lerpAngleDegrees(partial,previousYaw,yaw)));
            float scale = size.getValue() * 0.62F;
            matrices.scale(scale,scale,scale);
            GeoRenderState state = renderer.fillRenderState(this,null,renderer.createRenderState(this,null),partial);
            state.addGeckolibData(DataTickets.PACKED_LIGHT,WorldRenderer.getLightmapCoordinates(mc.world,BlockPos.ofFloored(position)));
            renderer.performRenderPass(state,matrices,queue,camera);
        } finally { matrices.pop(); }
    }

    private static final class Model extends GeoModel<Petrik> {
        @Override public Identifier getModelResource(GeoRenderState state) { return Identifier.of("client","petrik"); }
        @Override public Identifier getTextureResource(GeoRenderState state) { return Identifier.of("client","textures/pet/petrik.png"); }
        @Override public Identifier getAnimationResource(Petrik pet) { return Identifier.of("client","petrik"); }
    }
}
