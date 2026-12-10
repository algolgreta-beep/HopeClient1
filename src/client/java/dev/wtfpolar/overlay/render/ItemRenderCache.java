package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.util.Colors;
import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.util.ItemDrawOptions;
import dev.wtfpolar.overlay.render.ItemRenderer;
import dev.wtfpolar.overlay.render.Render2D;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.SynchronousResourceReloader;
import net.minecraft.util.Identifier;

public final class ItemRenderCache {
   private static final FontFace fontFace = FontFace.SEMI_BOLD;
   private static boolean flag;

   public static void init() {
      registerReloadListener();
      OverlayCore.logger().info("[RenderItem] RenderItem initialized");
   }

   public static void drawItem(ItemStack itemStack, float value, float value2, float value3, ItemDrawOptions itemDrawOptions) {
      ItemDrawData itemDrawData = new ItemDrawData(itemStack, value, value2, value3, itemDrawOptions, 0);
      getRenderer().submit(itemDrawData);
      drawData(itemDrawData);
   }

   private static ItemStack parseStack(String text) {
      if (text != null && !text.isBlank()) {
         Identifier identifier = text.indexOf(58) >= 0 ? Identifier.tryParse(text.trim()) : Identifier.ofVanilla(text.trim());
         if (identifier == null) {
            return ItemStack.EMPTY;
         }

         Item item = Registries.ITEM.getOptionalValue(identifier).orElse(null);
         return item == null ? ItemStack.EMPTY : item.getDefaultStack();
      } else {
         return ItemStack.EMPTY;
      }
   }

   public static void begin(DrawContext drawContext) {
      getRenderer().beginContext(drawContext);
   }

   public static void clearOverrides() {
      getRenderer().clearOverrides();
   }

   private static void drawCount(int count, float value, float value2, float value3, float value4) {
      String toString2 = Integer.toString(count);
      float value5 = Math.max(3.0F, Math.round(value3 * 0.6F * 2.0F) / 2.0F);
      float value6 = FontText.textWidth(fontFace, toString2, value5);
      float value7 = Math.round((value + value3 - value6) * 2.0F) / 2.0F;
      float value8 = Math.round((value2 + value3 - value5) * 2.0F) / 2.0F;
      int count2 = Math.round(255.0F * value4);
      FontText.drawText(fontFace, toString2, value7, value8, value5, Colors.rgba(255, 255, 255, count2));
   }

   public static void drawItemDefault(ItemStack itemStack, float value, float value2, float value3) {
      drawItem(itemStack, value, value2, value3, ItemDrawOptions.defaults());
   }

   private static void drawItemWithCount(ItemStack itemStack, float value, float value2, float value3, float value4) {
      float value5 = Math.max(8.0F, value3 * 0.78F);
      float value6 = Math.max(0.7F, value3 * 0.04F);
      float value7 = value + (value3 - value5) * 0.5F;
      float value8 = value2 + value3 - value6 - Math.max(0.35F, value3 * 0.03F);
      float value9 = Math.max(0.0F, Math.min(1.0F, itemStack.getItemBarStep() / 13.0F));
      int itemBarColor = itemStack.getItemBarColor();
      Render2D.drawRect2(
         value7, value8, value5, value6, value6 * 0.5F, Colors.rgba(0, 0, 0, Math.round(150.0F * value4))
      );
      Render2D.drawRect2(
         value7,
         value8,
         Math.max(1.0F, value5 * value9),
         value6,
         value6 * 0.5F,
         Colors.rgba(itemBarColor >>> 16 & 0xFF, itemBarColor >>> 8 & 0xFF, itemBarColor & 0xFF, Math.round(240.0F * value4))
      );
   }

   public static void drawItemById(String text, float value, float value2, float value3) {
      drawItem(parseStack(text), value, value2, value3, ItemDrawOptions.defaults());
   }

   public static void drawItemByIdWith(String text, float value, float value2, float value3, ItemDrawOptions itemDrawOptions) {
      drawItem(parseStack(text), value, value2, value3, itemDrawOptions);
   }

   public static void clearCache() {
      getRenderer().clearCache();
   }

   private static ItemRenderer getRenderer() {
      return ItemRenderer.getInstance2();
   }

   public static void end() {
      getRenderer().endContext();
   }

   private ItemRenderCache() {
   }

   private static void registerReloadListener() {
      if (!flag) {
         Identifier identifier = Identifier.of("apple", "render_item_cache");
         ResourceLoader.get(ResourceType.CLIENT_RESOURCES).registerReloader(identifier, (SynchronousResourceReloader)resourceManager -> clearCache());
         flag = true;
      }
   }

   public static void shutdown() {
      ItemRenderer.shutdown();
      OverlayCore.logger().info("[RenderItem] RenderItem closed");
   }

   public static void resetFrame() {
      getRenderer().resetFrame();
   }

   public static boolean isPipeline(RenderPipeline renderPipeline) {
      return getRenderer().isPipeline(renderPipeline);
   }

   public static void drawItemAlpha(ItemStack itemStack, float value, float value2, float value3, float value4) {
      drawItem(itemStack, value, value2, value3, ItemDrawOptions.defaults().alpha(value4));
   }

   public static int layerOf(ItemGuiElementRenderState itemGuiElementRenderState) {
      return getRenderer().getOrDefault2(itemGuiElementRenderState);
   }

   public static void upload() {
      getRenderer().upload();
   }

   private static void drawData(ItemDrawData itemDrawData) {
      if (itemDrawData != null && itemDrawData.visible()) {
         ItemStack itemStack = itemDrawData.stack();
         ItemDrawOptions itemDrawOptions = itemDrawData.options();
         if (itemDrawOptions.showDurability() && itemStack.isItemBarVisible()) {
            drawItemWithCount(itemStack, itemDrawData.x(), itemDrawData.y(), itemDrawData.size(), itemDrawOptions.alpha());
         }

         if (itemDrawOptions.showCount() && itemStack.getCount() > 1) {
            drawCount(itemStack.getCount(), itemDrawData.x(), itemDrawData.y(), itemDrawData.size(), itemDrawOptions.alpha());
         }
      }
   }

   public static void tagState(ItemGuiElementRenderState itemGuiElementRenderState) {
      getRenderer().tagState(itemGuiElementRenderState);
   }

   public static void drawBatch(RenderPass renderPass) {
      getRenderer().drawBatch(renderPass);
   }
}
