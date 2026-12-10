package dev.wtfpolar.utils.world;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.util.Language;

public final class ClientWorldUtils {
   private static final MinecraftClient mc = MinecraftClient.getInstance();
   private static final String FUNTIME_ADDRESS_FRAGMENT = "funtime";
   private static final String SIDEBAR_ANARCHY_MARKER = "Анархия-";

   private ClientWorldUtils() {
   }

   public static boolean isFunTimeServer() {
      return serverAddressContains(FUNTIME_ADDRESS_FRAGMENT) ? true : getOnlinePlayerCount() > 10 && hasAnarchySidebar();
   }

   public static boolean serverAddressContains(String addressFragment) {
      ServerInfo server = mc.getCurrentServerEntry();
      if (server != null && server.address != null) {
         return server.address.toLowerCase().contains(addressFragment);
      }
      return false;
   }

   public static int getOnlinePlayerCount() {
      try {
         return mc.getNetworkHandler() == null ? -1 : mc.getNetworkHandler().getPlayerList().size();
      } catch (Throwable connectionFailure) {
         return -1;
      }
   }

   public static boolean hasAnarchySidebar() {
      if (mc.world == null) {
         return false;
      }

      try {
         Scoreboard scoreboard = mc.world.getScoreboard();
         ScoreboardObjective sidebar = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
         if (sidebar != null) {
            return sidebar.getDisplayName().getString().contains(SIDEBAR_ANARCHY_MARKER);
         }

         for (ScoreboardObjective objective : scoreboard.getObjectives()) {
            if (objective.getDisplayName().getString().contains(SIDEBAR_ANARCHY_MARKER)) {
               return true;
            }
         }
      } catch (Throwable scoreboardFailure) {
         return false;
      }

      return false;
   }
}
