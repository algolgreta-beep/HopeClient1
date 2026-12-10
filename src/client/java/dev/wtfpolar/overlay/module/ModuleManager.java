package dev.wtfpolar.overlay.module;

import dev.wtfpolar.Client;
import dev.wtfpolar.module.api.Category;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class ModuleManager {
   private static final Map<dev.wtfpolar.module.api.Module, AppleModuleView> VIEWS = new IdentityHashMap<>();
   private static final List<Module> CACHE = new ArrayList<>();

   private ModuleManager() {
   }

   private static long builtAt;
   private static int builtSize = -1;

   public static List<Module> getModules() {
      Client cached = Client.get();
      long now = System.nanoTime();
      if (cached != null && cached.moduleManager() != null
            && cached.moduleManager().size() == builtSize && now - builtAt < 250_000_000L) {
         return CACHE;
      }
      builtAt = now;
      builtSize = cached != null && cached.moduleManager() != null ? cached.moduleManager().size() : -1;
      CACHE.clear();
      Client client = Client.get();
      if (client == null || client.moduleManager() == null) {
         return CACHE;
      }

      for (dev.wtfpolar.module.api.Module module : client.moduleManager().values()) {
         if (module.isHidden()) {
            continue;
         }
         CACHE.add(VIEWS.computeIfAbsent(module, AppleModuleView::new));
      }

      return CACHE;
   }

   static ModuleCategory map(Category category) {
      if (category == null) {
         return ModuleCategory.MISC;
      }
      return switch (category) {
         case COMBAT -> ModuleCategory.COMBAT;
         case MOVEMENT -> ModuleCategory.MOVEMENT;
         case PLAYER -> ModuleCategory.PLAYER;
         case RENDER -> ModuleCategory.RENDER;
         default -> ModuleCategory.MISC;
      };
   }

   private static final class AppleModuleView extends Module {
      private final dev.wtfpolar.module.api.Module module;

      AppleModuleView(dev.wtfpolar.module.api.Module module) {
         super(module.getBigName() == null ? module.getName() : module.getBigName(), module.getDesc(), map(module.getCategory()));
         this.module = module;
      }

      @Override
      public boolean isEnabled() {
         return this.module.isEnabled();
      }

      @Override
      public int getKeyCode() {
         int key = this.module.getKey();
         return key <= 0 ? -1 : key;
      }
   }
}
