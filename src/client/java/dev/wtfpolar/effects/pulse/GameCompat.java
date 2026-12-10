package dev.wtfpolar.effects.pulse;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.BeforeEntities;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.texture.GlTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.entity.LivingEntity;
import net.minecraft.world.LightType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.Identifier;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvent;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.option.KeyBinding.Category;
import org.joml.Matrix4f;
import org.slf4j.LoggerFactory;

public final class GameCompat {
   private static KeyBinding toggleKey;
   private static boolean gpuEnabled = true;
   private static boolean gpuActive;
   private static Supplier<List<ShahedVisual>> shahedVisuals = List::of;

   private GameCompat() {
   }

   static void registerRender(Consumer<EffectRenderContext> draw) {
      WorldRenderEvents.BEFORE_ENTITIES
         .register(
            (BeforeEntities)context -> {
               CameraRenderState camera = context.worldState().cameraRenderState;
               MatrixStack poses = context.matrices();
               OrderedRenderCommandQueue submits = context.commandQueue();
               draw.accept(
                  new EffectRenderContext(
                     poses,
                     camera.pos,
                     geometry -> submits.submitCustom(poses, RenderLayers.debugQuads(), geometry::accept),
                     snapshot -> MinecraftClient.getInstance().getEntityRenderDispatcher().render(snapshot.state(), camera, 0.0, 0.0, 0.0, poses, submits),
                     (skin, geometry) -> submits.submitCustom(poses, RenderLayers.entityTranslucent(Identifier.of(skin)), geometry::accept),
                     (texture, geometry) -> submits.submitCustom(poses, RenderLayers.entityTranslucentEmissive(Identifier.of(texture)), geometry::accept)
                  )
               );
            }
         );
   }

   static EntitySnapshot capture(EntityRenderManager dispatcher, LivingEntity target) {
      if (dispatcher.getAndUpdateRenderState(target, 1.0F) instanceof LivingEntityRenderState state) {
         state.leashDatas = null;
         state.shadowPieces.clear();
         state.outlineColor = 0;
         return new EntitySnapshot(state);
      } else {
         return null;
      }
   }

   static Vec3d camera(MinecraftClient client) {
      return client.gameRenderer.getCamera().getCameraPos();
   }

   static int skyLight(ClientWorld level, BlockPos pos) {
      return Math.max(0, level.getLightLevel(LightType.SKY, pos) - level.getAmbientDarkness());
   }

   static DustParticleEffect dust(int rgb, float scale) {
      return new DustParticleEffect(rgb, scale);
   }

   static SoundEvent customSound(String path) {
      return SoundEvent.of(Identifier.of("killeffect_java", path));
   }

   static void initializeShahedGpu() {
      ShahedNoiseAtlas.data();
   }

   static void registerToggleKey() {
      toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.killeffect_java.toggle", 75, Category.MISC));
   }

   static boolean consumeToggleKey() {
      return toggleKey != null && toggleKey.wasPressed();
   }

   static boolean shahedGpuGeometry() {
      return false;
   }

   static boolean shahedGpuBlast() {
      return gpuEnabled && gpuActive;
   }

   static void registerShahedGpuRenderer(Supplier<List<ShahedVisual>> visuals) {
      shahedVisuals = visuals;
   }

   public static void renderShahedGpu(Vec3d camera, Matrix4f view, Matrix4f projection) {
      if (gpuEnabled) {
         Framebuffer target = MinecraftClient.getInstance().getFramebuffer();

         try {
            if (!(target.getColorAttachment() instanceof GlTexture color && target.getDepthAttachment() instanceof GlTexture depth)) {
               return;
            }

            gpuActive = ShahedLegacyGpuRenderer.render(
               color.getGlId(),
               depth.getGlId(),
               target.textureWidth,
               target.textureHeight,
               new Matrix4f(projection).mul(view),
               camera,
               shahedVisuals.get(),
               System.nanoTime()
            );
         } catch (Throwable error) {
            gpuActive = false;
            gpuEnabled = false;
            ShahedLegacyGpuRenderer.close();
            LoggerFactory.getLogger("killeffect_java").error("SHAHED GPU pass failed; restoring CPU renderer", error);
         }
      }
   }

   static void registerShahedGpuCleanup() {
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> ShahedLegacyGpuRenderer.close());
   }
}
