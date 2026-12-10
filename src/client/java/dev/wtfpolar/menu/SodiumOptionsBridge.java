package dev.wtfpolar.menu;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;

final class SodiumOptionsBridge {
   private static final String STRUCT = "net.caffeinemc.mods.sodium.client.config.structure.";
   private static boolean broken;

   private SodiumOptionsBridge() {
   }

   static List<ClickableWidget> build() {
      List<ClickableWidget> out = new ArrayList<>();
      if (broken) return out;
      try {
         Object config = config();
         if (config == null) return out;
         Class<?> pageType = ModClasses.find(STRUCT + "Page");
         Method pageName = pageType.getMethod("name");
         Method pageGroups = pageType.getMethod("groups");
         for (Object mod : (List<?>) config.getClass().getMethod("getModOptions").invoke(config)) {
            String modName = String.valueOf(mod.getClass().getMethod("name").invoke(mod));
            for (Object page : (List<?>) mod.getClass().getMethod("pages").invoke(mod)) {
               List<ClickableWidget> rows = new ArrayList<>();
               for (Object group : (List<?>) pageGroups.invoke(page)) {
                  for (Object option : (List<?>) group.getClass().getMethod("options").invoke(group)) {
                     ClickableWidget row = row(option);
                     if (row != null) rows.add(row);
                  }
               }
               if (rows.isEmpty()) continue;
               String title = modName + ": " + ((Text) pageName.invoke(page)).getString();
               out.add(new TextWidget(Text.literal(title), MinecraftClient.getInstance().textRenderer));
               out.addAll(rows);
            }
         }
      } catch (Throwable t) {
         broken = true;
         out.clear();
      }
      return out;
   }

   static void apply() {
      try {
         Object config = config();
         if (config != null) config.getClass().getMethod("applyAllOptions").invoke(config);
      } catch (Throwable ignored) {
      }
   }

   private static Object config() {
      try {
         Class<?> manager = ModClasses.find("net.caffeinemc.mods.sodium.client.config.ConfigManager");
         return manager.getField("CONFIG").get(null);
      } catch (Throwable t) {
         return null;
      }
   }

   private static ClickableWidget row(Object option) {
      String kind = option.getClass().getSimpleName();
      try {
         if (kind.equals("BooleanOption")) return new Toggle(option);
         if (kind.equals("IntegerOption")) return new Slider(option);
         if (kind.equals("EnumOption")) return new Cycle(option);
      } catch (Throwable ignored) {
      }
      return null;
   }

   private static String name(Object option) throws Exception {
      return ((Text) option.getClass().getMethod("getName").invoke(option)).getString();
   }

   private static boolean enabled(Object option) {
      try {
         return (Boolean) option.getClass().getMethod("isEnabled").invoke(option);
      } catch (Throwable t) {
         return true;
      }
   }

   private static Object value(Object option) {
      try {
         return option.getClass().getMethod("getAppliedValue").invoke(option);
      } catch (Throwable t) {
         return null;
      }
   }

   private static void set(Object option, Object next) {
      try {
         option.getClass().getMethod("modifyValue", Object.class).invoke(option, next);
      } catch (Throwable ignored) {
      }
   }

   private static final class Toggle extends ClickableWidget {
      private final Object option;
      private final String title;

      Toggle(Object option) throws Exception {
         super(0, 0, 240, 20, Text.literal(name(option)));
         this.option = option;
         this.title = name(option);
         this.active = enabled(option);
         setMessage(label());
      }

      private Text label() {
         boolean on = Boolean.TRUE.equals(value(this.option));
         return Text.literal(this.title + ": " + Text.translatable(on ? "options.on" : "options.off").getString());
      }

      @Override
      public void onClick(Click click, boolean doubled) {
         set(this.option, !Boolean.TRUE.equals(value(this.option)));
         setMessage(label());
      }

      @Override
      protected void renderWidget(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      }

      @Override
      protected void appendClickableNarrations(NarrationMessageBuilder builder) {
      }
   }

   private static final class Cycle extends ClickableWidget {
      private final Object option;
      private final String title;

      Cycle(Object option) throws Exception {
         super(0, 0, 240, 20, Text.literal(name(option)));
         this.option = option;
         this.title = name(option);
         this.active = enabled(option);
         setMessage(label());
      }

      private Text label() {
         Text shown;
         try {
            shown = (Text) this.option.getClass().getMethod("getElementName", Enum.class).invoke(this.option, value(this.option));
         } catch (Throwable t) {
            shown = Text.literal(String.valueOf(value(this.option)));
         }
         return Text.literal(this.title + ": " + shown.getString());
      }

      @Override
      public void onClick(Click click, boolean doubled) {
         try {
            Class<?> type = (Class<?>) this.option.getClass().getMethod("getEnumClass").invoke(this.option);
            Method allowed = this.option.getClass().getMethod("isValueAllowed", Enum.class);
            Object[] values = type.getEnumConstants();
            Object current = value(this.option);
            int at = 0;
            for (int i = 0; i < values.length; i++) {
               if (values[i] == current) {
                  at = i;
                  break;
               }
            }
            for (int step = 1; step <= values.length; step++) {
               Object next = values[(at + step) % values.length];
               if (Boolean.TRUE.equals(allowed.invoke(this.option, next))) {
                  set(this.option, next);
                  break;
               }
            }
         } catch (Throwable ignored) {
         }
         setMessage(label());
      }

      @Override
      protected void renderWidget(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      }

      @Override
      protected void appendClickableNarrations(NarrationMessageBuilder builder) {
      }
   }

   private static final class Slider extends SliderWidget {
      private Object option;
      private String title;
      private int min;
      private int max = 1;
      private int step = 1;

      Slider(Object option) throws Exception {
         super(0, 0, 240, 20, Text.literal(name(option)), 0.0);
         this.option = option;
         this.title = name(option);
         this.active = enabled(option);
         readRange();
         this.value = normalize(intValue());
         updateMessage();
      }

      private void readRange() {
         try {
            Object validator = this.option.getClass().getMethod("getSteppedValidator").invoke(this.option);
            if (validator != null) {
               Class<?> type = ModClasses.find("net.caffeinemc.mods.sodium.api.config.option.SteppedValidator");
               this.min = (Integer) type.getMethod("min").invoke(validator);
               this.max = (Integer) type.getMethod("max").invoke(validator);
               this.step = Math.max(1, (Integer) type.getMethod("step").invoke(validator));
            }
         } catch (Throwable ignored) {
            this.min = 0;
            this.max = 1;
            this.step = 1;
         }
         if (this.max <= this.min) this.max = this.min + 1;
      }

      private int intValue() {
         Object current = value(this.option);
         return current instanceof Integer i ? i : this.min;
      }

      private double normalize(int raw) {
         return (double) (raw - this.min) / (double) (this.max - this.min);
      }

      @Override
      protected void applyValue() {
         if (this.option == null) return;
         int raw = (int) Math.round(this.min + this.value * (this.max - this.min));
         int stepped = this.min + Math.round((float) (raw - this.min) / this.step) * this.step;
         set(this.option, Math.max(this.min, Math.min(this.max, stepped)));
         updateMessage();
      }

      @Override
      protected void updateMessage() {
         if (this.option == null) return;
         Text shown;
         try {
            shown = (Text) this.option.getClass().getMethod("formatValue", int.class).invoke(this.option, intValue());
         } catch (Throwable t) {
            shown = Text.literal(String.valueOf(intValue()));
         }
         setMessage(Text.literal(this.title + ": " + shown.getString()));
      }
   }
}