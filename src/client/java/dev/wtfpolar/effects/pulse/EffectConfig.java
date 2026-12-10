package dev.wtfpolar.effects.pulse;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class EffectConfig {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Logger LOGGER = LoggerFactory.getLogger("killeffect_java");
   boolean enabled = true;
   EffectMode mode = EffectMode.SHAHED;
   EnumSet<EffectConfig.Target> targets = EnumSet.allOf(EffectConfig.Target.class);
   boolean debug = false;
   Map<String, EffectConfig.DuelOrder> duelFeedServers = Map.of();
   boolean requireNetherite = false;
   boolean sounds = true;
   float volume = 0.8F;
   boolean starBurst = false;
   EffectConfig.ShahedPaint shahedPaint = EffectConfig.ShahedPaint.GRAY;
   String color = "";
   String starColor = "#FFDB80";

   static EffectConfig load() {
      Path config = FabricLoader.getInstance().getConfigDir().resolve("killeffect_java.json");
      EffectConfig defaults = new EffectConfig();

      try {
         if (Files.notExists(config)) {
            Files.createDirectories(config.getParent());
            Files.writeString(config, GSON.toJson(defaults) + System.lineSeparator());
            return defaults;
         }

         EffectConfig result = (EffectConfig)GSON.fromJson(Files.readString(config), EffectConfig.class);
         if (result == null) {
            return defaults;
         }

         if (result.mode == null) {
            result.mode = defaults.mode;
         }

         if (result.targets == null) {
            result.targets = defaults.targets;
         }

         if (result.duelFeedServers == null) {
            result.duelFeedServers = defaults.duelFeedServers;
         }

         if (result.shahedPaint == null) {
            result.shahedPaint = defaults.shahedPaint;
         }

         result.volume = Float.isFinite(result.volume) ? Math.clamp(result.volume, 0.0F, 1.0F) : defaults.volume;
         return result;
      } catch (IOException | RuntimeException ex) {
         LOGGER.warn("Cannot read {}; using default settings", config, ex);
         return defaults;
      }
   }

   int primaryColor() {
      return parseColor(this.color, this.mode.color);
   }

   int accentColor() {
      return parseColor(this.starColor, 16767872);
   }

   private static int parseColor(String value, int fallback) {
      return value != null && value.matches("#?[0-9a-fA-F]{6}") ? Integer.parseUnsignedInt(value.startsWith("#") ? value.substring(1) : value, 16) : fallback;
   }

   enum DuelOrder {
      WINNER_FIRST,
      WINNER_LAST;
   }

   enum ShahedPaint {
      GRAY,
      BLACK;
   }

   enum Target {
      PLAYERS,
      ANIMALS,
      MOBS;
   }
}
