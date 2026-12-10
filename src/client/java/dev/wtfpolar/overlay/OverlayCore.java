package dev.wtfpolar.overlay;

import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class OverlayCore {
   public static final String NAMESPACE = "apple";
   private static final Logger LOGGER = LoggerFactory.getLogger("apple-hud");

   private OverlayCore() {
   }

   public static Identifier id(String path) {
      return Identifier.of("apple", path);
   }

   public static Logger logger() {
      return LOGGER;
   }
}
