package dev.wtfpolar.module.impl.utils;

import net.minecraft.entity.boss.BossBar;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BossBarS2CPacket;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import net.minecraft.world.World;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class HubDetector {
   private static final String STAFF_CHECK_MARKER = "У вас осталось времени";
   private static final String ANARCHY_OBJECTIVE_MARKER = "Анархия-";
   private static final String HUB_NPC_NAME = "s_funtime_3";

   private static final MinecraftClient mc = MinecraftClient.getInstance();
   private static final Map<UUID, Text> BOSS_BARS = new LinkedHashMap<>();

   private static boolean prova = false;
   private static String bossText = "";

   private HubDetector() {
   }

   public static void update(Packet<?> packet) {
      if (packet instanceof BossBarS2CPacket bossPacket) {
         bossPacket.accept(new BossBarS2CPacket.Consumer() {
            @Override
            public void add(UUID id, Text name, float progress, BossBar.Color color, BossBar.Style style,
                           boolean darkenSky, boolean dragonMusic, boolean thickenFog) {
               BOSS_BARS.put(id, name);
            }

            @Override
            public void remove(UUID id) {
               BOSS_BARS.remove(id);
            }

            @Override
            public void updateName(UUID id, Text name) {
               BOSS_BARS.put(id, name);
            }
         });
      }
   }

   public static boolean isHub() {
      if (mc.world == null || mc.player == null) {
         return false;
      }

      if (mc.world.getRegistryKey().equals(World.NETHER)) {
         return false;
      }

      if (hasAnarchyObjective()) {
         return false;
      }

      for (Entity entity : mc.world.getEntities()) {
         if (entity != mc.player && HUB_NPC_NAME.equals(entity.getName().getString())) {
            return true;
         }
      }

      return false;
   }

   public static boolean isStaffCheck() {
      refreshBossText();
      return prova;
   }

   public static String getBossText() {
      refreshBossText();
      return bossText;
   }

   public static void reset() {
      BOSS_BARS.clear();
      prova = false;
      bossText = "";
   }

   private static boolean hasAnarchyObjective() {
      if (mc.world == null) {
         return false;
      }

      Scoreboard scoreboard = mc.world.getScoreboard();
      for (ScoreboardObjective objective : scoreboard.getObjectives()) {
         if (objective.getDisplayName().getString().contains(ANARCHY_OBJECTIVE_MARKER)) {
            return true;
         }
      }

      return false;
   }

   private static void refreshBossText() {
      if (BOSS_BARS.isEmpty()) {
         return;
      }

      for (Text name : BOSS_BARS.values()) {
         bossText = name.getString();
         prova = bossText.contains(STAFF_CHECK_MARKER);
      }
   }
}
