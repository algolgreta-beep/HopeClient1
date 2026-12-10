package dev.wtfpolar.overlay;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.overlay.event.EventBus;
import dev.wtfpolar.overlay.event.HudRenderEvent;
import dev.wtfpolar.overlay.render.ItemRenderCache;
import dev.wtfpolar.overlay.render.PipelineWarmup;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.render.ThemePaletteBuffer;
import dev.wtfpolar.overlay.ui.UiWarmup;
import dev.wtfpolar.overlay.ui.hud.HudLayout;
import dev.wtfpolar.overlay.util.GuiScale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.SynchronousResourceReloader;

public final class OverlayHud {
   private static boolean initialized;

   private OverlayHud() {
   }

   public static void init() {
      if (initialized) {
         return;
      }
      initialized = true;

      System.setProperty("sun.font.layout.ffm", "false");
      Render2D.init();
      ItemRenderCache.init();
      ThemePaletteBuffer.rebuild();
      UiWarmup.subscribe2();
      HudLayout.subscribe2();

      ResourceLoader.get(ResourceType.CLIENT_RESOURCES).registerReloader(OverlayCore.id("render_warmup"), (SynchronousResourceReloader) resourceManager -> {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client != null) {
            client.execute(() -> {
               Render2D.onResourceReload();
               PipelineWarmup.resetWarmup();
               UiWarmup.finish();
            });
         }
      });

      ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
         ItemRenderCache.shutdown();
         Render2D.shutdownAll();
      });

      OverlayCore.logger().info("interface hud ready");
   }

   public static void render(DrawContext context, float tickDelta) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (!initialized || client.getWindow() == null) {
         return;
      }

      Window window = client.getWindow();
      GuiScale.setRenderingHud(true);
      try {
         Render2D.begin(context);
         if (EventBus.getInstance().hasListeners(HudRenderEvent.class)) {
            EventBus.getInstance().post(new HudRenderEvent(context, tickDelta, window.getScaledWidth(), window.getScaledHeight()));
         }
      } finally {
         try {
            Render2D.end();
         } finally {
            GuiScale.setRenderingHud(false);
         }
      }
   }
}
