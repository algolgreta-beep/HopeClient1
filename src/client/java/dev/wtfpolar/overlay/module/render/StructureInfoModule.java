package dev.wtfpolar.overlay.module.render;

import dev.wtfpolar.overlay.event.HudRenderEvent;

public final class StructureInfoModule {
   private static final StructureInfoModule INSTANCE = new StructureInfoModule();

   private StructureInfoModule() {
   }

   public static StructureInfoModule getInstance() {
      return INSTANCE;
   }

   public boolean isEnabled() {
      return false;
   }

   public void onHudRender(HudRenderEvent event) {
   }
}
