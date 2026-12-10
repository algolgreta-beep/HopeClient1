package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.GuiEffectsState;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.ui.ScreenClosingTransition;
import dev.wtfpolar.overlay.util.TargetHudStyle;

import dev.wtfpolar.overlay.event.EventBus;
import dev.wtfpolar.overlay.event.EventListener;
import dev.wtfpolar.overlay.event.EventPriority;
import dev.wtfpolar.overlay.event.HudRenderEvent;
import dev.wtfpolar.overlay.module.render.InterfaceModule;
import dev.wtfpolar.overlay.module.Module;
import dev.wtfpolar.overlay.module.ModuleManager;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.module.render.StructureInfoModule;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;

public final class HudLayout {
   private static final HudLayout hudLayout = new HudLayout();
   private final Map<Module, Boolean> booleanByKey = new IdentityHashMap<>();
   private boolean flag;
   private long nanoTime2 = System.nanoTime() / 1000000L;
   private float value;
   private float value2;
   @EventPriority(Integer.MIN_VALUE)
   private final EventListener<HudRenderEvent> eventListener = event -> {
      GuiEffectsState.setFlag2(false);
      InterfaceModule.getInstance2().syncTheme();
      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      if (minecraftClient != null && minecraftClient.player != null && minecraftClient.world != null) {
         if (!(minecraftClient.currentScreen instanceof LevelLoadingScreen)
            && !(minecraftClient.currentScreen instanceof ProgressScreen)
            && !(minecraftClient.currentScreen instanceof MessageScreen)) {
            long nanoTime3 = System.nanoTime() / 1000000L;
            float value3 = Math.min(0.05F, (float)(nanoTime3 - this.nanoTime2) / 1000.0F);
            this.nanoTime2 = nanoTime3;
            float value4 = GuiScale.windowScale() / GuiScale.baseScale();
            float value5 = event.getCount() * value4;
            float value6 = event.getCount2() * value4;
            HudRenderContext.update(minecraftClient, value3);
            HudRenderContext.setDrawContext2(event.getDrawContext2());
            HudManager.clearFrame();
            HudManager.tick(
               (float)(minecraftClient.mouse.getScaledX(minecraftClient.getWindow()) * value4),
               (float)(minecraftClient.mouse.getScaledY(minecraftClient.getWindow()) * value4),
               HudRenderContext.isFlag(),
               value5,
               value6
            );
            NotificationHud.tickProgress(HudRenderContext.isFlag());
            this.trackModuleToggles();
            if (StructureInfoModule.getInstance().isEnabled()) {
               StructureInfoModule.getInstance().onHudRender(event);
               Render2D.bumpLayer(event.getDrawContext2());
            }

            if (!minecraftClient.options.hudHidden && InterfaceModule.getInstance2().isElementEnabled("cooldowns")) {
               CooldownsHud.renderHotbarOverlay(minecraftClient, event.getCount(), event.getCount2());
               Render2D.bumpLayer(event.getDrawContext2());
            }

            if (ArrowCountHud.render(minecraftClient, event)) {
               Render2D.bumpLayer(event.getDrawContext2());
            }

            String text = "";
            ArrayList<float[]> arrayList = new ArrayList<>();

            for (String text2 : HudManager.getStrings()) {
               float[] floatArray = (!HudManager.isCenteredElement(text2) || !minecraftClient.options.hudHidden)
                     && InterfaceModule.getInstance2().isElementEnabled(text2)
                  ? HudManager.getBounds(text2)
                  : null;
               if (floatArray != null) {
                  for (float[] floatArray2 : arrayList) {
                     if (floatArray[0] < floatArray2[0] + floatArray2[2]
                        && floatArray[0] + floatArray[2] > floatArray2[0]
                        && floatArray[1] < floatArray2[1] + floatArray2[3]
                        && floatArray[1] + floatArray[3] > floatArray2[1]) {
                        text = text2;
                     }
                  }

                  arrayList.add(floatArray);
               }
            }

            boolean flag2 = false;

            for (String text3 : new ArrayList<>(HudManager.getStrings())) {
               if ((!HudManager.isCenteredElement(text3) || !minecraftClient.options.hudHidden) && InterfaceModule.getInstance2().isElementEnabled(text3)) {
                  if (minecraftClient.currentScreen == null && text3.equals(text)) {
                     GuiEffectsState.setFlag2(true);
                     event.getDrawContext2().createNewRootLayer();
                     event.getDrawContext2().applyBlur();
                     Render2D.setBlurQuality(1);
                     flag2 = true;
                  } else {
                     event.getDrawContext2().createNewRootLayer();
                  }

                  float value7 = HudManager.animatedScale(text3);
                  float[] floatArray3 = HudManager.getGet(text3);
                  boolean flag3 = Math.abs(value7 - 1.0F) > 0.001F && floatArray3 != null;
                  if (flag3) {
                     HudRenderContext.pushUniformScale(floatArray3[0], floatArray3[1], value7);
                  }

                  switch (text3) {
                     case "watermark":
                        WatermarkHud.renderWatermark(minecraftClient, 12.0F, 12.0F);
                        break;
                     case "keybinds":
                        KeybindsHud.renderList(12.0F, value6 - 12.0F);
                        break;
                     case "potions":
                        this.value = PotionsHud.renderList(minecraftClient, value5 - 12.0F, 12.0F);
                        break;
                     case "cooldowns":
                        this.value2 = CooldownsHud.renderList(
                           minecraftClient, value5 - 12.0F, 12.0F + (!HudManager.hasPosition("potions") ? this.value : 0.0F)
                        );
                        break;
                     case "staffs":
                        StaffHud.renderList(
                           value5 - 12.0F,
                           12.0F
                              + (!HudManager.hasPosition("potions") ? this.value : 0.0F)
                              + (!HudManager.hasPosition("cooldowns") ? this.value2 : 0.0F)
                        );
                        break;
                     case "serverbinds":
                        ServerKeybindsHud.renderList(minecraftClient, value5 / 2.0F, value6 - 34.0F);
                        break;
                     case "inventory":
                        InventoryHud.renderInventory(minecraftClient, 12.0F, value6 / 2.0F - 20.0F);
                        break;
                     case "Target":
                        TargetHudStyle.render2(minecraftClient, 12.0F, value6 / 2.0F + 30.0F);
                        break;
                     case "target":
                        TargetHud.renderTarget(minecraftClient, value5, value6, value3);
                        break;
                     case "arrows":
                        ArrowsHud.renderArrows(value5, value6);
                        break;
                     case "armor":
                        ArmorHud.render(minecraftClient, 12.0F, value6 / 2.0F - 60.0F);
                        break;
                     case "warden":
                        WardenHud.render(minecraftClient, value5 - 140.0F, value6 / 2.0F - 40.0F);
                        break;
                     case "music":
                        MusicHud.render(minecraftClient, 12.0F, value6 - 120.0F);
                  }

                  if (flag3) {
                     HudRenderContext.popMatrix2();
                  }
               }
            }

            if (flag2) {
               Render2D.setBlurQuality(0);
            }

            event.getDrawContext2().createNewRootLayer();
            if (InterfaceModule.getInstance2().isElementEnabled("toasts")) {
               boolean text2 = Math.abs(HudManager.animatedScale("toasts") - 1.0F) > 0.001F && HudManager.getGet("toasts") != null;
               if (text2) {
                  HudRenderContext.pushUniformScale(
                     HudManager.getGet("toasts")[0], HudManager.getGet("toasts")[1], HudManager.animatedScale("toasts")
                  );
               }

               NotificationHud.renderAll(value5, value6);
               if (text2) {
                  HudRenderContext.popMatrix2();
               }
            }

            dev.wtfpolar.module.impl.display.hud.HudRender.render(minecraftClient, event.getDrawContext2(), value5, value6);

            event.getDrawContext2().createNewRootLayer();
            HudManager.renderEditor(
               (float)(minecraftClient.mouse.getScaledX(minecraftClient.getWindow()) * value4),
               (float)(minecraftClient.mouse.getScaledY(minecraftClient.getWindow()) * value4),
               HudRenderContext.isFlag()
            );
            if (HudElementTypes.isPopupOpen()) {
               event.getDrawContext2().createNewRootLayer();
            }

            HudElementTypes.renderSettingsPopup(
               (float)(minecraftClient.mouse.getScaledX(minecraftClient.getWindow()) * value4),
               (float)(minecraftClient.mouse.getScaledY(minecraftClient.getWindow()) * value4),
               HudRenderContext.isFlag()
            );
            if (!ScreenClosingTransition.isEmpty2()) {
               Render2D.bumpLayer(event.getDrawContext2());
               ScreenClosingTransition.renderAll(event.getDrawContext2());
            }
         }
      } else {
         this.flag = false;
         this.booleanByKey.clear();
      }
   };

   private long toggleCheckAt;

   private void trackModuleToggles() {
      long now = System.nanoTime();
      if (this.flag && now - this.toggleCheckAt < 50_000_000L) return;
      this.toggleCheckAt = now;
      boolean flag2 = !this.flag;

      for (Module module : ModuleManager.getModules()) {
         Boolean put2 = this.booleanByKey.put(module, module.isEnabled());
         if (!flag2 && put2 != null && put2 != module.isEnabled()) {
            NotificationHud.push(
               module.category.getIcon(), module.name, module.isEnabled() ? "is Enabled!" : "is Disabled!", module.isEnabled()
            );
         }
      }

      this.flag = true;
   }

   private HudLayout() {
   }

   public static void subscribe2() {
      EventBus.getInstance().subscribe(hudLayout);
   }
}
