package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.ThemeColors;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.util.Animation;

import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.storage.StaffStore;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;
import net.minecraft.world.GameMode;

public final class StaffHud {
   public static final Pattern pattern = Pattern.compile("^\\w{3,16}$");
   public static final Pattern pattern2 = Pattern.compile(
      ".*(mod|der|adm|help|wne|мод|хелп|помо|адм|владе|отри|таф|taf|curat|курато|dev|раз|supp|сапп|yt|ютуб).*"
   );
   private static final String[][] stringss = new String[][]{
      {"polar", "admin", "13:77", "ι"}, {"raglix", "cracker", "08:56", "κ"}, {"any", "Hacker", "14:88", "ι"}
   };
   private static final Map<String, StaffHud.StaffEntry2> staffEntry2ByKey = new LinkedHashMap<>();
   private static final HashMap<String, Long> longByKey = new HashMap<>();
   private static final List<StaffHud.StaffEntry2> staffEntry2s = new ArrayList<>();
   private static final Animation animation = new Animation();
   private static final Animation animation2 = new Animation();
   private static final Animation animation3 = new Animation();
   private static final Animation animation4 = new Animation();
   private static float floatValue2;
   private static float max2;
   private static long time;
   private static final IdentityHashMap<PlayerListEntry, StaffHud.StaffEntry> identityHashMap = new IdentityHashMap<>();
   private static final HashSet<String> strings = new HashSet<>();
   private static Object object;
   private static long time2;

   private static float prefixWidth(StaffHud.StaffEntry2 staffEntry2) {
      return staffEntry2.empty.isEmpty() ? 0.0F : FontText.textWidth(FontFace.SEMI, staffEntry2.empty, 6.0F) + 3.0F;
   }

   private StaffHud() {
   }

   private static String staffPrefix(PlayerListEntry playerListEntry, String text4, Team newTeam) {
      if (!StaffStore.contains2(text4) && !pattern.matcher(text4).matches()) {
         return null;
      }

      String prefix2 = newTeam == null ? "" : newTeam.getPrefix().getString().trim();
      String empty2 = !prefix2.isEmpty()
         ? prefix2
         : (playerListEntry.getDisplayName() == null ? "" : playerListEntry.getDisplayName().getString().replace(text4, "").trim());
      return StaffStore.contains2(text4)
            || StaffStore.isStaffName(empty2)
            || !empty2.isEmpty() && pattern2.matcher(empty2.toLowerCase(Locale.ROOT)).matches()
         ? empty2
         : null;
   }

   static {
      animation2.resetTo(1.0);
   }

   private static void renderEntry(MinecraftClient minecraftClient, float value, float value2, float value3, StaffHud.StaffEntry2 staffEntry2) {
      float alpha = staffEntry2.visibilityAnimation.floatValue() * value3;
      if (alpha <= 0.001F) {
         return;
      }
      float x = value - HudStyle.slideOffset(alpha);
      float w = Math.max(animation3.floatValue(), 1.0F);
      float textY = HudStyle.rowHeight(value2);
      HudStyle.drawRow(x, value2, w, alpha, ThemeColors.count4);
      String skin = displayName2(minecraftClient, staffEntry2.text2);
      int white = UiTheme.withAlpha(-1, alpha);
      float headY = value2 + 1.5F;
      Render2D.drawImage4(skin, x + 5.5F, headY, 8.0F, 8.0F, 2.5F, 0.25F, 0.125F, 0.125F, 0.25F, 0.25F, white);
      Render2D.drawImage4(skin, x + 5.5F, headY, 8.0F, 8.0F, 2.5F, 0.25F, 0.625F, 0.125F, 0.75F, 0.25F, white);
      float nameX = x + 16.5F;
      if (staffEntry2.text3 != null) {
         FontText.drawFormatted(FontFace.SEMI, staffEntry2.text3, nameX, textY, 6.0F, UiTheme.withAlpha(HudStyle.textColor(1.0F), alpha));
      } else if (!staffEntry2.empty.isEmpty()) {
         FontText.drawText(FontFace.SEMI, staffEntry2.empty, nameX, textY, 6.0F, UiTheme.withAlpha(HudStyle.accentSoft(1.0F), alpha));
      }
      FontText.drawText(FontFace.SEMI, staffEntry2.text2, nameX + prefixWidth(staffEntry2), textY, 6.0F,
              UiTheme.withAlpha(HudStyle.textColor(1.0F), alpha));
      float badgeRight = x + w - 2.0F;
      if (staffEntry2.format2 != null && !staffEntry2.format2.isEmpty()) {
         HudStyle.drawBadge(badgeRight, value2, staffEntry2.format2, alpha);
         badgeRight -= HudStyle.badgeWidth(staffEntry2.format2) + 2.0F;
      }
      ThemeColors.drawIconGlyph(staffEntry2.gameMode, badgeRight - 3.5F, value2 + 5.5F, 6.0F,
              UiTheme.withAlpha(HudStyle.accentSoft(1.0F), alpha));
   }

   private static float entryWidth(StaffHud.StaffEntry2 staffEntry2) {
      return 15.0F + prefixWidth(staffEntry2) + FontText.textWidth(FontFace.SEMI, staffEntry2.text2, 6.0F) + 4.0F;
   }

   private static void collect(MinecraftClient minecraftClient) {
      staffEntry2s.clear();
      long currentTimeMillis2 = System.currentTimeMillis();
      if (currentTimeMillis2 - time >= 250L) {
         hideAll(minecraftClient);
         time = currentTimeMillis2;
      }

      boolean values2 = staffEntry2ByKey.values().stream().anyMatch(value -> value.visible && !value.flag);
      if (!values2 && HudRenderContext.isVisible()) {
         for (String[] stringArray : stringss) {
            StaffHud.StaffEntry2 ifAbsent = staffEntry2ByKey.computeIfAbsent(stringArray[0], StaffHud.StaffEntry2::new);
            ifAbsent.empty = stringArray[1];
            ifAbsent.text3 = null;
            ifAbsent.format2 = stringArray[2];
            ifAbsent.gameMode = stringArray[3];
            ifAbsent.flag = true;
            ifAbsent.visible = true;
         }
      }

      for (StaffHud.StaffEntry2 staffEntry2 : staffEntry2ByKey.values()) {
         if (staffEntry2.visible || staffEntry2.visibilityAnimation.floatValue() > 0.001) {
            staffEntry2s.add(staffEntry2);
         }
      }

      staffEntry2ByKey.entrySet()
         .removeIf(
            it -> !it.getValue().visible
               && it.getValue().visibilityAnimation.floatValue() <= 0.001
               && it.getValue().visibilityAnimation.isFinished()
         );

      for (StaffHud.StaffEntry2 staffEntry2 : staffEntry2s) {
         staffEntry2.visibilityAnimation.update();
         staffEntry2.visibilityAnimation.animateTo(staffEntry2.visible ? 1.0 : 0.0, 0.6, Easings.EASE_OUT_QUART);
      }
   }

   public static float renderList(float value, float value2) {
      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      collect(minecraftClient);
      float value3 = HudStyle.titleWidth("Staffs");
      float value4 = 0.0F;
      float value5 = 0.0F;
      float value6 = 13.0F;

      for (StaffHud.StaffEntry2 staffEntry2 : staffEntry2s) {
         value4 = Math.max(value4, HudStyle.contentWidth(6.0F, statusWidth(staffEntry2)));
         value5 = Math.max(value5, entryWidth(staffEntry2));
         value6 += 14.0F * staffEntry2.visibilityAnimation.floatValue();
      }

      float value7 = value4 + (value4 > 0.0F && value5 > 0.0F ? 2.0F : 0.0F) + value5;
      float staffEntry2 = Math.max(value3, Math.max(value7, 1.0F));
      boolean empty2 = !staffEntry2s.isEmpty() || HudRenderContext.isVisible();
      animation.update();
      animation.animateTo(empty2 ? 1.0 : 0.0, 0.4, Easings.EASE_OUT_QUART);
      animation2.update();
      if (!staffEntry2s.isEmpty()) {
         animation2.animateTo(Math.max(staffEntry2, 1.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      animation3.update();
      if (!staffEntry2s.isEmpty()) {
         animation3.animateTo(Math.max(staffEntry2, 1.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      animation4.update();
      if (!staffEntry2s.isEmpty()) {
         animation4.animateTo(Math.max(value4, 0.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      floatValue2 = animation2.floatValue();
      max2 = Math.max(value6, 1.0F);
      float value8 = animation.floatValue();
      if (value8 <= 0.001F) {
         return 0.0F;
      }

      float[] floatArray = HudManager.getPosition("staffs", value - floatValue2, value2);
      float value9 = floatArray[0];
      float value10 = floatArray[1];
      HudManager.register("staffs", value9, value10, floatValue2, max2);
      HudRenderContext.pushTranslate(value9 + floatValue2 / 2.0F, value10 + max2 / 2.0F, value8);
      HudStyle.drawHeader(value9, value10, Math.max(animation3.floatValue(), 1.0F), value8, HudIcons.STAFF, "Staffs");
      float value11 = value10 + 15.0F;

      for (StaffHud.StaffEntry2 staffEntry22 : staffEntry2s) {
         renderEntry(minecraftClient, value9, value11, value8, staffEntry22);
         value11 += 13.0F * staffEntry22.visibilityAnimation.floatValue();
      }

      HudRenderContext.popMatrix2();
      return max2 * value8;
   }

   private static float statusWidth(StaffHud.StaffEntry2 staffEntry2) {
      return FontText.textWidth(FontFace.SEMI, staffEntry2.format2, 6.0F);
   }

   private static void hideAll(MinecraftClient minecraftClient) {
      for (StaffHud.StaffEntry2 staffEntry2 : staffEntry2ByKey.values()) {
         staffEntry2.visible = false;
      }

      if (minecraftClient.getNetworkHandler() != null && minecraftClient.world != null) {
         long currentTimeMillis2 = System.currentTimeMillis();
         if (minecraftClient.world != object || currentTimeMillis2 - time2 >= 5000L) {
            identityHashMap.clear();
            object = minecraftClient.world;
            time2 = currentTimeMillis2;
         }

         strings.clear();
         Collection<PlayerListEntry> playerList = minecraftClient.getNetworkHandler().getPlayerList();
         if (identityHashMap.size() > playerList.size() * 2 + 16) {
            identityHashMap.clear();
         }

         for (PlayerListEntry playerListEntry : playerList) {
            String profile = playerListEntry.getProfile().name();
            if (profile != null && !profile.isEmpty()) {
               Team scoreHolderTeam = minecraftClient.world.getScoreboard().getScoreHolderTeam(profile);
               Object prefix2 = scoreHolderTeam == null ? null : scoreHolderTeam.getPrefix();
               Object displayName = playerListEntry.getDisplayName();
               StaffHud.StaffEntry staffEntry = identityHashMap.get(playerListEntry);
               if (staffEntry == null
                  || staffEntry.team != scoreHolderTeam
                  || staffEntry.prefix != prefix2
                  || staffEntry.display != displayName
                  || !profile.equals(staffEntry.name)) {
                  staffEntry = new StaffHud.StaffEntry(
                     profile, scoreHolderTeam, prefix2, displayName, staffPrefix(playerListEntry, profile, scoreHolderTeam)
                  );
                  identityHashMap.put(playerListEntry, staffEntry);
               }

               String text4 = staffEntry.rankText;
               if (text4 != null) {
                  strings.add(profile);
                  long ifAbsent = longByKey.computeIfAbsent(profile, it -> System.currentTimeMillis());
                  StaffHud.StaffEntry2 ifAbsent2 = staffEntry2ByKey.computeIfAbsent(profile, StaffHud.StaffEntry2::new);
                  ifAbsent2.empty = text4.isEmpty() ? "Staff" : text4;
                  ifAbsent2.text3 = scoreHolderTeam != null && !scoreHolderTeam.getPrefix().getString().trim().isEmpty() ? scoreHolderTeam.getPrefix() : null;
                  ifAbsent2.format2 = String.format(
                     "%02d:%02d", (System.currentTimeMillis() - ifAbsent) / 60000L, (System.currentTimeMillis() - ifAbsent) / 1000L % 60L
                  );
                  ifAbsent2.gameMode = playerListEntry.getGameMode() == GameMode.SPECTATOR ? "ι" : "κ";
                  ifAbsent2.flag = false;
                  ifAbsent2.visible = true;
               }
            }
         }

         longByKey.keySet().retainAll(strings);
      } else {
         longByKey.clear();
      }
   }

   private static String displayName2(MinecraftClient minecraftClient, String text4) {
      if (minecraftClient.getNetworkHandler() != null) {
         PlayerListEntry playerListEntry = minecraftClient.getNetworkHandler().getPlayerListEntry(text4);
         if (playerListEntry != null) {
            return playerListEntry.getSkinTextures().body().texturePath().toString();
         }
      }

      UUID uUID = UUID.nameUUIDFromBytes(("OfflinePlayer:" + text4).getBytes(StandardCharsets.UTF_8));
      return DefaultSkinHelper.getSkinTextures(uUID).body().texturePath().toString();
   }

   private record StaffEntry(String name, Object team, Object prefix, Object display, String rankText) {
   }

   private static final class StaffEntry2 extends DraggableHudElement {
      final String text2;
      String empty = "";
      Text text3;
      String format2 = "";
      String gameMode = "κ";
      boolean flag;

      StaffEntry2(String text4) {
         this.text2 = text4;
      }
   }
}
