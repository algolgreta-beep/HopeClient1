package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.Client;
import dev.wtfpolar.module.impl.player.WardenTest;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.ItemRenderCache;
import dev.wtfpolar.overlay.render.ShapeDrawing;
import dev.wtfpolar.overlay.ui.UiTheme;
import dev.wtfpolar.overlay.util.Animation;
import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.util.ItemDrawOptions;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class WardenHud {
   private static final ItemStack CHEST = new ItemStack(Items.CHEST);
   private static final WardenTest.Report EXAMPLE = new WardenTest.Report(27, 28, 75, 1, 26, 27, 28, 23);
   private static final Animation visibility = new Animation();
   private static final Animation width = new Animation();
   private static final float ROW = 11.0F, PAD = 5.0F, SIZE = 6.0F;

   private WardenHud() {}

   private static String time(int seconds) {
      if (seconds < 0) return "—";
      return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
   }

   public static void render(MinecraftClient mc, float defX, float defY) {
      WardenTest module = Client.get().moduleManager().get(WardenTest.class);
      WardenTest.Report r = module != null && module.isEnabled() ? module.report()
              : HudRenderContext.isVisible() ? EXAMPLE : null;
      visibility.update();
      visibility.animateTo(r == null ? 0.0 : 1.0, 0.4, Easings.EASE_OUT_QUART);
      float alpha = visibility.floatValue();
      if (alpha <= 0.001F || r == null) return;

      String header = "Обход Warden: " + r.patrolStep() + "/" + r.patrolTotal();
      String[] labels = {"Залутано сундуков", "Точки / Таймеры", "Проверено", "Ближайший сундук"};
      String[] values = {String.valueOf(r.looted()), r.ready() + "/" + r.timers(),
              r.checked() + "/" + r.total(), time(r.nearestSeconds())};

      float labelW = FontText.textWidth(FontFace.SEMI_BOLD, header, SIZE);
      float valueW = 0;
      for (int i = 0; i < labels.length; i++) {
         labelW = Math.max(labelW, FontText.textWidth(FontFace.SEMI_BOLD, labels[i], SIZE));
         valueW = Math.max(valueW, FontText.textWidth(FontFace.SEMI_BOLD, values[i], SIZE));
      }
      float target = Math.max(HudStyle.titleWidth("Ведомости"), PAD + labelW + 14.0F + valueW + PAD);
      width.update();
      width.animateTo(target, 0.6, Easings.EASE_OUT_QUART);
      float w = Math.max(width.floatValue(), 1.0F);
      float h = 15.0F + (labels.length + 1) * 13.0F;

      float[] pos = HudManager.getPosition("warden", defX, defY);
      float x = pos[0], y = pos[1];
      HudManager.register("warden", x, y, w, h);
      HudRenderContext.pushTranslate(x + w / 2.0F, y + h / 2.0F, alpha);
      HudStyle.drawPanelBlur(x, y, w, 13.0F, alpha, 5.0F, ShapeDrawing.ShapeDrawingEntry.LOW);
      dev.wtfpolar.overlay.render.Render2D.drawRect2(x + 2.0F, y + 2.0F, 10.0F, 9.0F, 3.0F, HudStyle.accentColor(alpha * 0.22F));
      ItemRenderCache.drawItem(CHEST, x + 3.0F, y + 2.5F, 8.0F, ItemDrawOptions.noDecorations(alpha));
      FontText.drawText(FontFace.SEMI_BOLD, "Ведомости", x + 16.0F, y + 6.5F - 3.65F, SIZE, HudStyle.textColor(alpha));
      dev.wtfpolar.overlay.render.Render2D.drawRect2(x + 5.0F, y + 12.1F, Math.max(0.0F, w - 10.0F), 0.7F, 0.35F, HudStyle.accentColor(alpha * 0.45F));

      int text = UiTheme.withAlpha(HudStyle.textColor(1.0F), alpha);
      int accent = HudStyle.accentColor(alpha);
      float rowY = y + 15.0F;
      HudStyle.drawRow(x, rowY, w, alpha, 1.0F);
      FontText.drawText(FontFace.SEMI_BOLD, header, x + 6.0F, HudStyle.rowHeight(rowY), SIZE, text);
      rowY += 13.0F;
      for (int i = 0; i < labels.length; i++) {
         HudStyle.drawRow(x, rowY, w, alpha, i == 0 ? 1.0F : 0.0F);
         FontText.drawText(FontFace.SEMI_BOLD, labels[i], x + 6.0F, HudStyle.rowHeight(rowY), SIZE, text);
         HudStyle.drawBadge(x + w - 2.0F, rowY, values[i], alpha);
         rowY += 13.0F;
      }
      HudRenderContext.popMatrix2();
   }
}
