package dev.wtfpolar.mixin.overlay;

import dev.wtfpolar.overlay.render.ArcDividerRenderer;
import dev.wtfpolar.overlay.render.BatchedBlurRenderer;
import dev.wtfpolar.overlay.render.BlobRenderer;
import dev.wtfpolar.overlay.render.CircleRenderer;
import dev.wtfpolar.overlay.render.CornerBracketRenderer;
import dev.wtfpolar.overlay.render.FontRegistry;
import dev.wtfpolar.overlay.render.GlassRenderer;
import dev.wtfpolar.overlay.render.GlowCompositeRenderer;
import dev.wtfpolar.overlay.render.ImageRenderer;
import dev.wtfpolar.overlay.render.LineRenderer;
import dev.wtfpolar.overlay.render.MenuGridRenderer;
import dev.wtfpolar.overlay.render.MsdfTextRenderer;
import dev.wtfpolar.overlay.render.Outline360Renderer;
import dev.wtfpolar.overlay.render.OutlineDefaultRenderer;
import dev.wtfpolar.overlay.render.OutlineGlassRenderer;
import dev.wtfpolar.overlay.render.PickerRenderer;
import dev.wtfpolar.overlay.render.ThemePaletteBuffer;
import dev.wtfpolar.overlay.render.ItemRenderCache;
import dev.wtfpolar.overlay.render.PipelineWarmup;
import dev.wtfpolar.overlay.render.GradientSplitBuffer;
import dev.wtfpolar.overlay.render.ShapeBlurManager;
import dev.wtfpolar.overlay.render.ShapePipelines;
import dev.wtfpolar.overlay.render.RectDefaultRenderer;
import dev.wtfpolar.overlay.render.RectHalfIconRenderer;
import dev.wtfpolar.overlay.render.RippleRenderer;
import dev.wtfpolar.overlay.render.ShapeRenderer;
import dev.wtfpolar.overlay.render.ShimmerRenderer;
import dev.wtfpolar.overlay.render.SoftGlowRenderer;
import dev.wtfpolar.overlay.render.WarpTextRenderer;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import net.minecraft.client.gui.render.state.TexturedQuadGuiElementRenderState;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.texture.TextureSetup;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
   @Shadow
   @Final
   private List<?> preparations;
   @Shadow
   @Final
   private List<?> draws;
   @Shadow
   private int blurLayer;
   private final IntArrayList shapeBlurMarkers = new IntArrayList();
   private final IntArrayList shapeBlurMarkerSlots = new IntArrayList();
   private RenderPass currentRenderPass;
   private boolean blurDrawActive;
   private boolean glassDrawActive;
   private boolean shapeDrawActive;
   private boolean glowDrawActive;
   private boolean softGlowDrawActive;
   private boolean glassOutlineDrawActive;
   private boolean circleDrawActive;
   private boolean bracketDrawActive;
   private boolean blobDrawActive;
   private boolean arcDrawActive;
   private boolean pickerDrawActive;
   private boolean rectangleDrawActive;
   private boolean halfIconRectangleDrawActive;
   private boolean outlineDrawActive;
   private boolean outline360DrawActive;
   private boolean imageDrawActive;
   private boolean lineDrawActive;
   private boolean itemDrawActive;
   private boolean rippleDrawActive;
   private boolean shimmerDrawActive;
   private boolean menuGridDrawActive;
   private boolean warpTextDrawActive;

   @Invoker("render")
   abstract void overlay$executeDrawRange(
      Supplier<String> var1, Framebuffer framebuffer, GpuBufferSlice gpuBufferSlice, GpuBufferSlice gpuBufferSlice2, GpuBuffer gpuBuffer, IndexType indexType, int var7, int var8
   );

   @Inject(method = "endBuffer(Lnet/minecraft/client/render/BufferBuilder;Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/texture/TextureSetup;Lnet/minecraft/client/gui/ScreenRect;)V", at = @At("HEAD"))
   private void trackShapeBlurMarker(
      BufferBuilder bufferBuilder, RenderPipeline renderPipeline, TextureSetup textureSetup, ScreenRect screenRect, CallbackInfo callbackInfo
   ) {
      BatchedBlurRenderer.getInstance2().compositeOnto(renderPipeline, textureSetup, this.preparations.size(), this.blurLayer);
      if (ShapePipelines.usesBlurTexture(renderPipeline)) {
         this.shapeBlurMarkers.add(this.preparations.size());
         this.shapeBlurMarkerSlots.add(textureSetup == null ? -1 : ShapeBlurManager.INSTANCE.indexOf(textureSetup.texure0()));
      }
   }

   @Redirect(
      method = "renderPreparedDraws(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Ljava/util/function/Supplier;Lnet/minecraft/client/gl/Framebuffer;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;II)V"
      )
   )
   private void splitShapeBlurRanges(
      GuiRenderer guiRenderer,
      Supplier<String> supplier,
      Framebuffer framebuffer,
      GpuBufferSlice gpuBufferSlice,
      GpuBufferSlice gpuBufferSlice2,
      GpuBuffer gpuBuffer,
      IndexType indexType,
      int count,
      int count2
   ) {
      if (!this.shapeBlurMarkers.isEmpty() && count < count2) {
         int count3 = count;

         for (int index = 0; index < this.shapeBlurMarkers.size(); index++) {
            int intValue = this.shapeBlurMarkers.getInt(index);
            if (intValue >= count && intValue < count2) {
               int intValue2 = this.shapeBlurMarkerSlots.getInt(index);
               if (intValue2 >= 0 && ShapeBlurManager.INSTANCE.isSize(intValue2)) {
                  if (intValue > count3) {
                     this.overlay$executeDrawRange(supplier, framebuffer, gpuBufferSlice, gpuBufferSlice2, gpuBuffer, indexType, count3, intValue);
                  }

                  ShapeBlurManager.INSTANCE.blitFromScene(intValue2, framebuffer);
                  count3 = intValue;
               }
            }
         }

         if (count3 < count2) {
            this.overlay$executeDrawRange(supplier, framebuffer, gpuBufferSlice, gpuBufferSlice2, gpuBuffer, indexType, count3, count2);
         }
      } else {
         this.overlay$executeDrawRange(supplier, framebuffer, gpuBufferSlice, gpuBufferSlice2, gpuBuffer, indexType, count, count2);
      }
   }

   @Inject(method = "render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", at = @At("HEAD"))
   private void beginBlurFrame(CallbackInfo callbackInfo) {
      int instance = MinecraftClient.getInstance().getOverlay() == null ? 1 : 8;

      while (instance > 0 && this.warmNextUnit()) {
         instance--;
      }

      BatchedBlurRenderer.getInstance2().resetFrame();
      GlassRenderer.getInstance().clear2();
      ShapeRenderer.getInstance().clear2();
      GlowCompositeRenderer.getInstance2().clear2();
      SoftGlowRenderer.getInstance().clear2();
      OutlineGlassRenderer.getInstance().clear2();
      CircleRenderer.getInstance().clear2();
      CornerBracketRenderer.getInstance().clear2();
      BlobRenderer.getInstance().clear2();
      ArcDividerRenderer.getInstance().clear2();
      PickerRenderer.getInstance().clear2();
      RectDefaultRenderer.getInstance().clear2();
      RectHalfIconRenderer.getInstance().clear2();
      OutlineDefaultRenderer.getInstance().clear2();
      Outline360Renderer.getInstance().clear2();
      ImageRenderer.getInstance2().clear2();
      LineRenderer.getInstance().clear2();
      RippleRenderer.getInstance().clear2();
      ShimmerRenderer.getInstance().clear2();
      MenuGridRenderer.getInstance().clear2();
      WarpTextRenderer.getInstance2().clear2();
      MsdfTextRenderer.getInstance2().flushBaker();
      ItemRenderCache.resetFrame();
   }

   private boolean warmNextUnit() {
      if (FontRegistry.warmNextFont()) {
         return true;
      } else {
         return MsdfTextRenderer.getInstance2().warmupNext() ? true : PipelineWarmup.warmNextPipeline();
      }
   }

   @Inject(method = "prepare()V", at = @At("HEAD"))
   private void preparePendingBlurResources(CallbackInfo callbackInfo) {
      this.shapeBlurMarkers.clear();
      this.shapeBlurMarkerSlots.clear();
      GradientSplitBuffer.upload();
      BatchedBlurRenderer.getInstance2().flushPending();
      GlowCompositeRenderer.getInstance2().flush();
   }

   @Inject(method = "prepare()V", at = @At("RETURN"))
   private void prepareRenderUniforms(CallbackInfo callbackInfo) {
      ThemePaletteBuffer.rebuild();
      BatchedBlurRenderer.getInstance2().upload();
      GlassRenderer.getInstance().upload();
      ShapeRenderer.getInstance().upload();
      GlowCompositeRenderer.getInstance2().upload();
      SoftGlowRenderer.getInstance().upload();
      OutlineGlassRenderer.getInstance().upload();
      CircleRenderer.getInstance().upload();
      CornerBracketRenderer.getInstance().upload();
      BlobRenderer.getInstance().upload();
      ArcDividerRenderer.getInstance().upload();
      PickerRenderer.getInstance().upload();
      RectDefaultRenderer.getInstance().upload();
      RectHalfIconRenderer.getInstance().upload();
      OutlineDefaultRenderer.getInstance().upload();
      Outline360Renderer.getInstance().upload();
      ImageRenderer.getInstance2().upload();
      LineRenderer.getInstance().upload();
      RippleRenderer.getInstance().upload();
      ShimmerRenderer.getInstance().upload();
      MenuGridRenderer.getInstance().upload();
      WarpTextRenderer.getInstance2().upload();
      ItemRenderCache.upload();
   }

   @Inject(method = "renderPreparedDraws(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", at = @At("HEAD"))
   private void prepareBlurCapture(CallbackInfo callbackInfo) {
      BatchedBlurRenderer.getInstance2().updateCacheState(this.blurLayer, this.draws.size());
      ShapeBlurManager.INSTANCE.tickFrame();
   }

   @Inject(method = "render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", at = @At("RETURN"))
   private void clearSpecialItemTints(CallbackInfo callbackInfo) {
      ItemRenderCache.clearOverrides();
      ShapeBlurManager.INSTANCE.tickRebuild();
   }

   @Redirect(
      method = "prepareItem(Lnet/minecraft/client/gui/render/state/ItemGuiElementRenderState;FFII)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/render/state/GuiRenderState;addSimpleElementToCurrentLayer(Lnet/minecraft/client/gui/render/state/TexturedQuadGuiElementRenderState;)V"
      )
   )
   private void tintItemAtlasBlit(
      GuiRenderState guiRenderState,
      TexturedQuadGuiElementRenderState texturedQuadGuiElementRenderState,
      ItemGuiElementRenderState itemGuiElementRenderState,
      float value2,
      float value3,
      int count,
      int count2
   ) {
      guiRenderState.addSimpleElementToCurrentLayer(
         ItemRenderCache.layerOf(itemGuiElementRenderState) == -1
            ? texturedQuadGuiElementRenderState
            : new TexturedQuadGuiElementRenderState(
               texturedQuadGuiElementRenderState.pipeline(),
               texturedQuadGuiElementRenderState.textureSetup(),
               texturedQuadGuiElementRenderState.pose(),
               texturedQuadGuiElementRenderState.x1(),
               texturedQuadGuiElementRenderState.y1(),
               texturedQuadGuiElementRenderState.x2(),
               texturedQuadGuiElementRenderState.y2(),
               texturedQuadGuiElementRenderState.u1(),
               texturedQuadGuiElementRenderState.u2(),
               texturedQuadGuiElementRenderState.v1(),
               texturedQuadGuiElementRenderState.v2(),
               ItemRenderCache.layerOf(itemGuiElementRenderState),
               texturedQuadGuiElementRenderState.scissorArea(),
               texturedQuadGuiElementRenderState.bounds()
            )
      );
   }

   @Redirect(
      method = "render(Lnet/minecraft/client/gui/render/GuiRenderer$Draw;Lcom/mojang/blaze3d/systems/RenderPass;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;)V",
      at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V")
   )
   private void trackPipeline(RenderPass newCurrentRenderPass, RenderPipeline renderPipeline) {
      if (!renderPipeline.getLocation().getNamespace().equals("apple")) {
         this.currentRenderPass = null;
         newCurrentRenderPass.setPipeline(renderPipeline);
      } else {
         this.currentRenderPass = newCurrentRenderPass;
         this.blurDrawActive = BatchedBlurRenderer.getInstance2().isPipeline(renderPipeline);
         this.glassDrawActive = GlassRenderer.getInstance().isPipeline(renderPipeline);
         this.shapeDrawActive = ShapeRenderer.getInstance().isPipeline(renderPipeline);
         this.glowDrawActive = GlowCompositeRenderer.getInstance2().isPipeline(renderPipeline);
         this.softGlowDrawActive = SoftGlowRenderer.getInstance().isPipeline(renderPipeline);
         this.glassOutlineDrawActive = OutlineGlassRenderer.getInstance().isPipeline(renderPipeline);
         this.circleDrawActive = CircleRenderer.getInstance().isPipeline(renderPipeline);
         this.bracketDrawActive = CornerBracketRenderer.getInstance().isPipeline(renderPipeline);
         this.blobDrawActive = BlobRenderer.getInstance().isPipeline(renderPipeline);
         this.arcDrawActive = ArcDividerRenderer.getInstance().isPipeline(renderPipeline);
         this.pickerDrawActive = PickerRenderer.getInstance().isPipeline(renderPipeline);
         this.rectangleDrawActive = RectDefaultRenderer.getInstance().isPipeline(renderPipeline);
         this.halfIconRectangleDrawActive = RectHalfIconRenderer.getInstance().isPipeline(renderPipeline);
         this.outlineDrawActive = OutlineDefaultRenderer.getInstance().isPipeline(renderPipeline);
         this.outline360DrawActive = Outline360Renderer.getInstance().isPipeline(renderPipeline);
         this.imageDrawActive = ImageRenderer.getInstance2().isPipeline(renderPipeline);
         this.lineDrawActive = LineRenderer.getInstance().isPipeline(renderPipeline);
         this.rippleDrawActive = RippleRenderer.getInstance().isPipeline(renderPipeline);
         this.shimmerDrawActive = ShimmerRenderer.getInstance().isPipeline(renderPipeline);
         this.menuGridDrawActive = MenuGridRenderer.getInstance().isPipeline(renderPipeline);
         this.warpTextDrawActive = WarpTextRenderer.getInstance2().isPipeline(renderPipeline);
         this.itemDrawActive = ItemRenderCache.isPipeline(renderPipeline);
         newCurrentRenderPass.setPipeline(renderPipeline);
      }
   }

   @Inject(method = "render(Lnet/minecraft/client/gui/render/GuiRenderer$Draw;Lcom/mojang/blaze3d/systems/RenderPass;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;drawIndexed(IIII)V", shift = Shift.BEFORE))
   private void bindBlurParams(CallbackInfo callbackInfo) {
      if (this.blurDrawActive && this.currentRenderPass != null) {
         BatchedBlurRenderer.getInstance2().drawBatch(this.currentRenderPass);
      }

      if (this.glassDrawActive && this.currentRenderPass != null) {
         GlassRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.shapeDrawActive && this.currentRenderPass != null) {
         ShapeRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.glowDrawActive && this.currentRenderPass != null) {
         GlowCompositeRenderer.getInstance2().drawBatch(this.currentRenderPass);
      }

      if (this.softGlowDrawActive && this.currentRenderPass != null) {
         SoftGlowRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.glassOutlineDrawActive && this.currentRenderPass != null) {
         OutlineGlassRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.circleDrawActive && this.currentRenderPass != null) {
         CircleRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.bracketDrawActive && this.currentRenderPass != null) {
         CornerBracketRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.blobDrawActive && this.currentRenderPass != null) {
         BlobRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.arcDrawActive && this.currentRenderPass != null) {
         ArcDividerRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.pickerDrawActive && this.currentRenderPass != null) {
         PickerRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.rectangleDrawActive && this.currentRenderPass != null) {
         RectDefaultRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.halfIconRectangleDrawActive && this.currentRenderPass != null) {
         RectHalfIconRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.outlineDrawActive && this.currentRenderPass != null) {
         OutlineDefaultRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.outline360DrawActive && this.currentRenderPass != null) {
         Outline360Renderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.imageDrawActive && this.currentRenderPass != null) {
         ImageRenderer.getInstance2().drawBatch(this.currentRenderPass);
      }

      if (this.lineDrawActive && this.currentRenderPass != null) {
         LineRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.rippleDrawActive && this.currentRenderPass != null) {
         RippleRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.shimmerDrawActive && this.currentRenderPass != null) {
         ShimmerRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.menuGridDrawActive && this.currentRenderPass != null) {
         MenuGridRenderer.getInstance().drawBatch(this.currentRenderPass);
      }

      if (this.warpTextDrawActive && this.currentRenderPass != null) {
         WarpTextRenderer.getInstance2().drawBatch(this.currentRenderPass);
      }

      if (this.itemDrawActive && this.currentRenderPass != null) {
         ItemRenderCache.drawBatch(this.currentRenderPass);
      }
   }

   @Inject(method = "render(Lnet/minecraft/client/gui/render/GuiRenderer$Draw;Lcom/mojang/blaze3d/systems/RenderPass;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;)V", at = @At("RETURN"))
   private void clearTrackedPipeline(CallbackInfo callbackInfo) {
      this.currentRenderPass = null;
      this.blurDrawActive = false;
      this.glassDrawActive = false;
      this.shapeDrawActive = false;
      this.glowDrawActive = false;
      this.softGlowDrawActive = false;
      this.glassOutlineDrawActive = false;
      this.circleDrawActive = false;
      this.bracketDrawActive = false;
      this.blobDrawActive = false;
      this.arcDrawActive = false;
      this.pickerDrawActive = false;
      this.rectangleDrawActive = false;
      this.halfIconRectangleDrawActive = false;
      this.outlineDrawActive = false;
      this.outline360DrawActive = false;
      this.imageDrawActive = false;
      this.lineDrawActive = false;
      this.itemDrawActive = false;
      this.rippleDrawActive = false;
      this.shimmerDrawActive = false;
      this.menuGridDrawActive = false;
      this.warpTextDrawActive = false;
   }
}
