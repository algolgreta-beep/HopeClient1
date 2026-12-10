package dev.wtfpolar.overlay.storage;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

public final class StaffStore {
   private static final Map<String, String> stringByKey = new LinkedHashMap<>();
   private static final Map<String, String> stringByKey2 = new LinkedHashMap<>();
   private static boolean flag;
   private static Path path;

   public static boolean addStaff(String text) {
      load();
      if (text != null && !text.trim().isEmpty() && !stringByKey.containsKey(text.toLowerCase(Locale.ROOT))) {
         stringByKey.put(text.toLowerCase(Locale.ROOT), text);
         save();
         return true;
      } else {
         return false;
      }
   }

   private static void save() {
      load();

      try {
         Files.createDirectories(path.getParent());
         JsonObject jsonObject = new JsonObject();
         JsonArray jsonArray = new JsonArray();

         for (String text : stringByKey.values()) {
            jsonArray.add(text);
         }

         JsonArray jsonArray2 = new JsonArray();

         for (String text2 : stringByKey2.values()) {
            jsonArray2.add(text2);
         }

         jsonObject.add("names", jsonArray);
         jsonObject.add("prefixes", jsonArray2);
         Files.writeString(path, jsonObject.toString(), StandardCharsets.UTF_8);
      } catch (Exception exception) {
      }
   }

   public static boolean isStaffName(String text) {
      load();
      if (text != null && !text.isEmpty()) {
         for (String text2 : stringByKey2.keySet()) {
            if (text.toLowerCase(Locale.ROOT).contains(text2)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static ArrayList<String> getOnline() {
      load();
      return new ArrayList<>(stringByKey2.values());
   }

   public static ArrayList<String> getAll() {
      load();
      return new ArrayList<>(stringByKey.values());
   }

   public static boolean contains2(String text) {
      load();
      return text != null && stringByKey.containsKey(text.toLowerCase(Locale.ROOT));
   }

   public static void clearAll() {
      load();
      stringByKey.clear();
      stringByKey2.clear();
      save();
   }

   private static void load() {
      if (!flag) {
         flag = true;
         path = FabricLoader.getInstance().getConfigDir().resolve("apple").resolve("staffs.json");

         try {
            if (!Files.exists(path)) {
               return;
            }

            JsonObject asJsonObject = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();

            for (JsonElement jsonElement : asJsonObject.getAsJsonArray("names")) {
               stringByKey.put(jsonElement.getAsString().toLowerCase(Locale.ROOT), jsonElement.getAsString());
            }

            for (JsonElement jsonElement2 : asJsonObject.getAsJsonArray("prefixes")) {
               stringByKey2.put(jsonElement2.getAsString().toLowerCase(Locale.ROOT), jsonElement2.getAsString());
            }
         } catch (Exception exception) {
         }
      }
   }

   public static boolean remove2(String text) {
      load();
      if (text != null
         && (stringByKey.remove(text.toLowerCase(Locale.ROOT)) != null || stringByKey2.remove(text.toLowerCase(Locale.ROOT)) != null)) {
         save();
         return true;
      } else {
         return false;
      }
   }

   private StaffStore() {
   }

   public static boolean addOnline(String text) {
      load();
      if (text != null && !text.trim().isEmpty() && !stringByKey2.containsKey(text.toLowerCase(Locale.ROOT))) {
         stringByKey2.put(text.toLowerCase(Locale.ROOT), text);
         save();
         return true;
      } else {
         return false;
      }
   }
}
