package dev.wtfpolar.overlay.render;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class FontRegistry {
   public static final String TEXT_MONTSERRAT = "montserrat";
   private static final Map<String, String> resourcePaths = new HashMap<>();
   private static final Map<String, FontAtlas> loadedAtlases = new HashMap<>();
   private static final Map<String, Boolean> failedAtlases = new HashMap<>();
   private static final String[] warmupNames = new String[]{"semi", "semi_bold", "bold", "mini", "thin", "icons", "nametagicon"};
   private static int warmupIndex;

   public static void clearCache() {
      loadedAtlases.clear();
      failedAtlases.clear();
      warmupIndex = 0;
   }

   private FontRegistry() {
   }

   static {
      registerFont("montserrat", "fonts/monsterat/montserrat-regular");
      registerFont("montserrat-regular", "fonts/monsterat/montserrat-regular");
      registerFont("montserrat-medium", "fonts/monsterat/montserrat-medium");
      registerFont("montserrat-semibold", "fonts/monsterat/montserrat-semibold");
      registerFont("montserrat-bold", "fonts/monsterat/montserrat-bold");
      registerFont("montserrat-extrabold", "fonts/monsterat/montserrat-extrabold");
      registerFont("montserrat-black", "fonts/monsterat/montserrat-black");
      registerFont("montserrat-light", "fonts/monsterat/montserrat-light");
      registerFont("montserrat-extralight", "fonts/monsterat/montserrat-extralight");
      registerFont("montserrat-thin", "fonts/monsterat/montserrat-thin");
      registerFont("icons", "msdf/icons");
      registerFont("nametagicon", "msdf/nametagicon");
      registerFont("test", "msdf/test");
      registerFont("thin", "msdf/thin");
      registerFont("mini", "msdf/mini");
      registerFont("semi", "msdf/semi");
      registerFont("semi_bold", "msdf/semi_bold");
      registerFont("semi-bold", "msdf/semi_bold");
      registerFont("bold", "msdf/bold");
      registerFont("kimiko", "fonts/kimiko/kimiko");
      registerFont("event-icons", "fonts/event-icons/event-icons");
      registerFont("heart", "fonts/heart/heart");
      registerFont("sf", "fonts/sf-pro/sf-pro-regular");
      registerFont("sf-regular", "fonts/sf-pro/sf-pro-regular");
      registerFont("sf-medium", "fonts/sf-pro/sf-pro-medium");
      registerFont("sf-bold", "fonts/sf-pro/sf-pro-bold");
      registerFont("small-pixel", "fonts/smallpixel/small-pixel");
   }

   public static boolean warmNextFont() {
      if (warmupIndex >= warmupNames.length) {
         return false;
      }

      getAtlas(warmupNames[warmupIndex++]);
      return true;
   }

   public static FontAtlas getAtlas(String text) {
      String blank = text != null && !text.isBlank() ? text.toLowerCase(Locale.ROOT) : "montserrat";
      FontAtlas fontAtlas = loadedAtlases.get(blank);
      if (fontAtlas != null) {
         return fontAtlas;
      } else if (Boolean.TRUE.equals(failedAtlases.get(blank))) {
         return blank.equals("montserrat") ? null : getAtlas("montserrat");
      } else {
         String text2 = resourcePaths.get(blank);
         if (text2 == null) {
            failedAtlases.put(blank, true);
            return blank.equals("montserrat") ? null : getAtlas("montserrat");
         } else {
            FontAtlas fontAtlas2 = FontAtlasLoader.loadAtlas(text2);
            if (fontAtlas2 == null) {
               failedAtlases.put(blank, true);
               return blank.equals("montserrat") ? null : getAtlas("montserrat");
            } else {
               loadedAtlases.put(blank, fontAtlas2);
               return fontAtlas2;
            }
         }
      }
   }

   public static String[] getWarmupNames() {
      return warmupNames;
   }

   private static void registerFont(String text, String text2) {
      resourcePaths.put(text.toLowerCase(Locale.ROOT), text2);
   }
}
