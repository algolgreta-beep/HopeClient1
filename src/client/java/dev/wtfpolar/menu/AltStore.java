package dev.wtfpolar.menu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;

public final class AltStore {
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("apple").resolve("alts.json");
   private static final Path LEGACY = FabricLoader.getInstance().getConfigDir().resolve("apple").resolve("alts.txt");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static List<AltStore.Alt> alts;

   private AltStore() {
   }

   public static List<AltStore.Alt> all() {
      if (alts == null) {
         load();
      }

      return alts;
   }

   public static boolean isValid(String name) {
      return name != null && name.matches("[A-Za-z0-9_]{3,16}");
   }

   public static AltStore.Alt find(String name) {
      for (AltStore.Alt alt : all()) {
         if (alt.name.equalsIgnoreCase(name)) {
            return alt;
         }
      }

      return null;
   }

   public static AltStore.Alt add(String name) {
      AltStore.Alt existing = find(name);
      if (existing != null) {
         return existing;
      } else {
         AltStore.Alt alt = new AltStore.Alt(name, System.currentTimeMillis());
         all().add(0, alt);
         save();
         return alt;
      }
   }

   public static void remove(AltStore.Alt alt) {
      all().remove(alt);
      save();
   }

   public static void clear() {
      all().clear();
      save();
   }

   public static void togglePin(AltStore.Alt alt) {
      alt.pinned = !alt.pinned;
      alt.pinnedAt = alt.pinned ? System.currentTimeMillis() : 0L;
      save();
   }

   public static List<AltStore.Alt> pinned(String query) {
      List<AltStore.Alt> out = new ArrayList<>();

      for (AltStore.Alt alt : all()) {
         if (alt.pinned && matches(alt, query)) {
            out.add(alt);
         }
      }

      out.sort(Comparator.comparingLong(a -> -a.pinnedAt));
      return out;
   }

   public static List<AltStore.Alt> unpinned(String query) {
      List<AltStore.Alt> out = new ArrayList<>();

      for (AltStore.Alt alt : all()) {
         if (!alt.pinned && matches(alt, query)) {
            out.add(alt);
         }
      }

      return out;
   }

   private static boolean matches(AltStore.Alt alt, String query) {
      return query == null || query.isEmpty() || alt.name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT));
   }

   public static String addedText(AltStore.Alt alt) {
      long days = (startOfDay(System.currentTimeMillis()) - startOfDay(alt.added)) / 86400000L;
      if (days <= 0L) {
         return "added today";
      } else {
         return days == 1L ? "added yesterday" : "added " + days + " days ago";
      }
   }

   private static long startOfDay(long millis) {
      ZoneId zone = ZoneId.systemDefault();
      return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli();
   }

   private static void load() {
      alts = new ArrayList<>();

      try {
         if (Files.exists(FILE)) {
            List<AltStore.Alt> read = (List<AltStore.Alt>)GSON.fromJson(
               Files.readString(FILE, StandardCharsets.UTF_8), (new TypeToken<List<AltStore.Alt>>() {}).getType()
            );
            if (read != null) {
               for (AltStore.Alt alt : read) {
                  if (alt != null && isValid(alt.name) && find(alt.name) == null) {
                     alts.add(alt);
                  }
               }
            }
         } else if (Files.exists(LEGACY)) {
            long now = System.currentTimeMillis();

            for (String line : Files.readAllLines(LEGACY)) {
               String name = line.trim();
               if (isValid(name) && find(name) == null) {
                  alts.add(new AltStore.Alt(name, now));
               }
            }

            save();
         }
      } catch (Exception var5) {
      }
   }

   public static void save() {
      try {
         Files.createDirectories(FILE.getParent());
         Files.writeString(FILE, GSON.toJson(alts), StandardCharsets.UTF_8);
      } catch (Exception var1) {
      }
   }

   public static final class Alt {
      public String name;
      public long added;
      public boolean pinned;
      public long pinnedAt;

      Alt(String name, long added) {
         this.name = name;
         this.added = added;
      }
   }
}
