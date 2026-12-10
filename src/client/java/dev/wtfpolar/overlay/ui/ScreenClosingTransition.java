package dev.wtfpolar.overlay.ui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

public final class ScreenClosingTransition {
   private static final List<ScreenClosingTransition.ScreenClosingTransitionEntry> screenClosingTransitionEntrys = new ArrayList<>();

   private ScreenClosingTransition() {
   }

   public static boolean isEmpty2() {
      return screenClosingTransitionEntrys.isEmpty();
   }

   public static void start(ScreenClosingTransition.ScreenClosingTransitionEntry screenClosingTransitionEntry) {
      if (screenClosingTransitionEntry != null && !screenClosingTransitionEntrys.contains(screenClosingTransitionEntry)) {
         screenClosingTransitionEntrys.add(screenClosingTransitionEntry);
      }
   }

   public static void renderAll(DrawContext drawContext) {
      if (!screenClosingTransitionEntrys.isEmpty()) {
         for (ScreenClosingTransition.ScreenClosingTransitionEntry screenClosingTransitionEntry : new ArrayList<>(screenClosingTransitionEntrys)) {
            if (!screenClosingTransitionEntry.renderClosing(drawContext)) {
               screenClosingTransitionEntrys.remove(screenClosingTransitionEntry);
            }
         }
      }
   }

   public static void cancelFor(Class<?> value) {
      screenClosingTransitionEntrys.removeIf(value::isInstance);
   }

   public static void remove2(ScreenClosingTransition.ScreenClosingTransitionEntry screenClosingTransitionEntry) {
      screenClosingTransitionEntrys.remove(screenClosingTransitionEntry);
   }

   public interface ScreenClosingTransitionEntry {
      boolean renderClosing(DrawContext drawContext);
   }
}
