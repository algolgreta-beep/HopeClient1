package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.ShapePipelines;

import dev.wtfpolar.overlay.render.ArcDividerRenderer;
import dev.wtfpolar.overlay.render.BatchedBlurRenderer;
import dev.wtfpolar.overlay.render.BlobRenderer;
import dev.wtfpolar.overlay.render.CircleRenderer;
import dev.wtfpolar.overlay.render.CornerBracketRenderer;
import dev.wtfpolar.overlay.render.DitherRenderer;
import dev.wtfpolar.overlay.render.EffectIconRenderer;
import dev.wtfpolar.overlay.render.GlassRenderer;
import dev.wtfpolar.overlay.render.GlowCompositeRenderer;
import dev.wtfpolar.overlay.render.ImageRenderer;
import dev.wtfpolar.overlay.render.ItemRenderer;
import dev.wtfpolar.overlay.render.LineRenderer;
import dev.wtfpolar.overlay.render.MenuGridRenderer;
import dev.wtfpolar.overlay.render.MsdfTextRenderer;
import dev.wtfpolar.overlay.render.Outline360Renderer;
import dev.wtfpolar.overlay.render.OutlineDefaultRenderer;
import dev.wtfpolar.overlay.render.OutlineGlassRenderer;
import dev.wtfpolar.overlay.render.PickerRenderer;
import dev.wtfpolar.overlay.render.RectDefaultRenderer;
import dev.wtfpolar.overlay.render.RectHalfIconRenderer;
import dev.wtfpolar.overlay.render.RippleRenderer;
import dev.wtfpolar.overlay.render.ShapeRenderer;
import dev.wtfpolar.overlay.render.ShimmerRenderer;
import dev.wtfpolar.overlay.render.SoftGlowRenderer;
import dev.wtfpolar.overlay.render.TextAtlasRenderer;
import dev.wtfpolar.overlay.render.WarpTextRenderer;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PipelineWarmup {
   private static final Class<?>[] PIPELINE_OWNERS = new Class[]{
      BatchedBlurRenderer.class,
      GlassRenderer.class,
      ShapeRenderer.class,
      GlowCompositeRenderer.class,
      SoftGlowRenderer.class,
      OutlineGlassRenderer.class,
      CircleRenderer.class,
      CornerBracketRenderer.class,
      BlobRenderer.class,
      ArcDividerRenderer.class,
      PickerRenderer.class,
      RectDefaultRenderer.class,
      RectHalfIconRenderer.class,
      OutlineDefaultRenderer.class,
      Outline360Renderer.class,
      ImageRenderer.class,
      LineRenderer.class,
      RippleRenderer.class,
      ShimmerRenderer.class,
      MenuGridRenderer.class,
      WarpTextRenderer.class,
      DitherRenderer.class,
      EffectIconRenderer.class,
      MsdfTextRenderer.class,
      TextAtlasRenderer.class,
      ItemRenderer.class,
      ShapePipelines.class
   };
   private static final Logger LOGGER = LoggerFactory.getLogger("apple-pipelines");
   private static ArrayList<RenderPipeline> pipelines;
   private static int nextPipeline;

   public static boolean warmNextPipeline() {
      if (MinecraftClient.getInstance().getOverlay() != null) {
         return false;
      }
      if (pipelines == null) {
         pipelines = collectPipelines();
      }

      if (nextPipeline >= pipelines.size()) {
         return false;
      }

      RenderPipeline renderPipeline = pipelines.get(nextPipeline++);

      try {
         RenderSystem.getDevice().precompilePipeline(renderPipeline);
      } catch (Throwable throwable) {
         LOGGER.error("pipeline {} failed to compile", renderPipeline.getLocation(), throwable);
      }

      return true;
   }

   public static void resetWarmup() {
      pipelines = null;
      nextPipeline = 0;
   }

   private PipelineWarmup() {
   }

   private static ArrayList<RenderPipeline> collectPipelines() {
      ArrayList<RenderPipeline> arrayList = new ArrayList<>(64);

      for (Class<?> value : PIPELINE_OWNERS) {
         try {
            for (Field field : value.getDeclaredFields()) {
               if (Modifier.isStatic(field.getModifiers()) && RenderPipeline.class.isAssignableFrom(field.getType())) {
                  field.setAccessible(true);
                  RenderPipeline renderPipeline = (RenderPipeline)field.get(null);
                  if (renderPipeline != null && !arrayList.contains(renderPipeline)) {
                     arrayList.add(renderPipeline);
                  }
               }
            }
         } catch (Throwable throwable) {
         }
      }

      return arrayList;
   }
}
