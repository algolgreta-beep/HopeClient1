package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.ThemeColors;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.Render2D;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.text.Text;

public final class NotificationHud {
   private static final List<NotificationHud.NotificationEntry> notificationEntrys = new ArrayList<>();
   private static NotificationHud.NotificationEntry notificationEntry;

   public static void tickProgress(boolean flag2) {
      long currentTimeMillis3 = System.currentTimeMillis();
      boolean flag3 = false;

      for (NotificationHud.NotificationEntry notificationEntry3 : notificationEntrys) {
         if (notificationEntry3 != notificationEntry && currentTimeMillis3 - notificationEntry3.currentTimeMillis2 <= 3220L) {
            flag3 = true;
            break;
         }
      }

      if (flag2 && !flag3) {
         if (notificationEntry == null || !notificationEntrys.contains(notificationEntry)) {
            NotificationHud.NotificationEntry notificationEntry2 = new NotificationHud.NotificationEntry();
            notificationEntry2.text2 = "F";
            notificationEntry2.text3 = "Example";
            notificationEntry2.string = "Notification!";
            notificationEntry2.flag = true;
            notificationEntry = notificationEntry2;
            notificationEntrys.add(notificationEntry2);
            pruneExpired();
         }
      } else if (notificationEntry != null) {
         if (currentTimeMillis3 - notificationEntry.currentTimeMillis2 < 3000L) {
            notificationEntry.currentTimeMillis2 = currentTimeMillis3 - 3000L;
         }

         notificationEntry = null;
      }
   }

   private static void pruneExpired() {
      long currentTimeMillis3 = System.currentTimeMillis();
      notificationEntrys.removeIf(it -> currentTimeMillis3 - it.currentTimeMillis2 > 3220L);
      int count = 0;

      for (NotificationHud.NotificationEntry notificationEntry2 : notificationEntrys) {
         if (currentTimeMillis3 - notificationEntry2.currentTimeMillis2 < 3000L) {
            count++;
         }
      }

      for (NotificationHud.NotificationEntry notificationEntry2 : notificationEntrys) {
         if (count <= 6) {
            return;
         }

         if (currentTimeMillis3 - notificationEntry2.currentTimeMillis2 < 3000L) {
            notificationEntry2.currentTimeMillis2 = currentTimeMillis3 - 3000L;
            count--;
         }
      }
   }

   public static void renderAll(float value, float value2) {
      long currentTimeMillis3 = System.currentTimeMillis();
      Iterator<NotificationHud.NotificationEntry> iterator2 = notificationEntrys.iterator();

      while (iterator2.hasNext()) {
         if (currentTimeMillis3 - iterator2.next().currentTimeMillis2 > 3220L) {
            iterator2.remove();
         }
      }

      if (!notificationEntrys.isEmpty()) {
         float[] floatArray = HudManager.getPosition("toasts", value / 2.0F, value2 * 0.62F);
         float value3 = floatArray[1];
         float value4 = value3;
         float value5 = 0.0F;

         for (int index = notificationEntrys.size() - 1; index >= 0; index--) {
            NotificationHud.NotificationEntry notificationEntry2 = notificationEntrys.get(index);
            long time = currentTimeMillis3 - notificationEntry2.currentTimeMillis2;
            float value6 = ThemeColors.max2((float)time / 220.0F);
            float value7 = Math.min(value6, ThemeColors.max2((float)(3220L - time) / 220.0F));
            if (!(value7 < 0.01F)) {
               value5 = Math.max(value5, entryWidth(notificationEntry2));
               value4 = renderEntry(notificationEntry2, floatArray[0], value4, value6, time, value7);
            }
         }

         if (value4 - value3 > 0.5F) {
            HudManager.registerElement(
               "toasts", floatArray[0] - value5 / 2.0F, value3, value5, value4 - value3, floatArray[0], value3
            );
         }
      }
   }

   public static void push(String text5, String text6, String text7, boolean flag2) {
      NotificationHud.NotificationEntry notificationEntry2 = new NotificationHud.NotificationEntry();
      notificationEntry2.text2 = text5;
      notificationEntry2.text3 = text6;
      notificationEntry2.string = text7;
      notificationEntry2.flag = flag2;
      notificationEntrys.add(notificationEntry2);
      pruneExpired();
   }

   public static void pushEffect(StatusEffectInstance statusEffectInstance, String text5, String text6, boolean flag2) {
      NotificationHud.NotificationEntry notificationEntry2 = new NotificationHud.NotificationEntry();
      notificationEntry2.statusEffectInstance2 = statusEffectInstance;
      notificationEntry2.text3 = text5;
      notificationEntry2.string = text6;
      notificationEntry2.flag = flag2;
      notificationEntrys.add(notificationEntry2);
      pruneExpired();
   }

   private static float entryWidth(NotificationHud.NotificationEntry notificationEntry2) {
      return 16.0F
         + FontText.textWidth(FontFace.SEMI_BOLD, notificationEntry2.text3, 5.5F)
         + 1.0F
         + FontText.textWidth(FontFace.SEMI_BOLD, notificationEntry2.string, 5.5F)
         + 4.5F
         + 5.25F
         + 4.5F;
   }

   public static void pushText(String text5, String text6, Text text, boolean flag2) {
      NotificationHud.NotificationEntry notificationEntry2 = new NotificationHud.NotificationEntry();
      notificationEntry2.text2 = text5;
      notificationEntry2.text3 = text6;
      notificationEntry2.string = text.getString();
      notificationEntry2.text4 = text;
      notificationEntry2.flag = flag2;
      notificationEntrys.add(notificationEntry2);
      pruneExpired();
   }

   private static float renderEntry(
      NotificationHud.NotificationEntry notificationEntry2, float value, float value2, float value3, long time, float value4
   ) {
      float value5 = entryWidth(notificationEntry2);
      float value6 = value - value5 / 2.0F;
      float value7 = value2 - 4.0F * (1.0F - value3);
      float value8 = value7 + 7.5F;
      float value9 = ThemeColors.max2(1.0F - (float)time / 3000.0F);
      Render2D.pushAlpha(value4);
      HudStyle.drawPanelMiddle(value6, value7, value5, 15.0F, value4, 7.5F);
      Render2D.drawRect2(value6 + 3.0F, value8 - 5.0F, 10.0F, 10.0F, 5.0F,
         UiTheme.withAlpha(notificationEntry2.flag ? ThemeColors.count4 : 0xFF8A8AA0, 0.24F));
      if (notificationEntry2.statusEffectInstance2 != null) {
         Render2D.drawEffectIconWhite(notificationEntry2.statusEffectInstance2.getEffectType(), value6 + 4.5F, value8 - 3.5F, 7.0F);
      } else {
         ThemeColors.drawIconGlyph(
            notificationEntry2.text2,
            value6 + 4.5F + 3.5F,
            value8,
            7.0F,
            notificationEntry2.flag ? ThemeColors.count4 : ThemeColors.count4 & 16777215 | 2046820352
         );
      }

      float value10 = value6 + 4.5F + 7.0F + 2.0F + 0.5F + 2.0F;
      float value11 = value8 - 2.75F;
      FontText.drawText(
         FontFace.SEMI_BOLD,
         notificationEntry2.text3,
         value10,
         value11,
         5.5F,
         notificationEntry2.flag ? HudStyle.accentSoft(1.0F) : HudStyle.accentSoft(0.6F)
      );
      float value12 = value10 + FontText.textWidth(FontFace.SEMI_BOLD, notificationEntry2.text3, 5.5F) + 1.0F;
      int count = notificationEntry2.flag ? HudStyle.textColor(1.0F) : HudStyle.accentSoft(1.0F);
      if (notificationEntry2.text4 != null) {
         FontText.drawFormatted(FontFace.SEMI_BOLD, notificationEntry2.text4, value12, value11, 5.5F, count);
      } else {
         FontText.drawText(FontFace.SEMI_BOLD, notificationEntry2.string, value12, value11, 5.5F, count);
      }

      float barW = (value5 - 14.0F) * value9;
      if (barW > 0.5F) {
         Render2D.drawRect2(value6 + 7.0F, value7 + 13.0F, barW, 1.0F, 0.5F,
            UiTheme.withAlpha(notificationEntry2.flag ? ThemeColors.count4 : ThemeColors.rgb6, 0.8F));
      }
      Render2D.popAlpha();
      return value2 + 18.5F * value4;
   }

   private static final class NotificationEntry {
      String text2;
      StatusEffectInstance statusEffectInstance2;
      String text3;
      String string;
      Text text4;
      boolean flag;
      long currentTimeMillis2 = System.currentTimeMillis();
   }
}
