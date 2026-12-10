package dev.wtfpolar.overlay.module.render;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.wtfpolar.overlay.module.Module;
import dev.wtfpolar.overlay.module.ModuleCategory;
import dev.wtfpolar.overlay.setting.BooleanSetting;
import dev.wtfpolar.overlay.setting.LegacyNumberSetting;
import dev.wtfpolar.overlay.setting.MultiSelectSetting;
import dev.wtfpolar.overlay.setting.TextSetting;
import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import net.fabricmc.loader.api.FabricLoader;
import dev.wtfpolar.module.impl.display.InterFace;
import dev.wtfpolar.utils.colors.ColorUtil;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class InterfaceModule extends Module {
   private static InterfaceModule instance;

   public final LegacyNumberSetting cooldownSlotDim;
   public final BooleanSetting centered;
   public final MultiSelectSetting watermarkComponents;
   public final TextSetting textSetting;
   public final BooleanSetting showDonatePotions;
   public final BooleanSetting hitParticles;

   private int appliedTheme;
   private boolean loading;

   private InterfaceModule() {
      super("Interface", "Худ", ModuleCategory.RENDER);
      this.cooldownSlotDim = this.addSetting(new LegacyNumberSetting("Затемнение слота кд", "", 25.0, 0.0, 100.0, 1.0));
      this.centered = this.addSetting(new BooleanSetting("Отцентрировать", "Держать ватермарку по центру сверху и уступать боссбару.", false));
      this.watermarkComponents = this.addSetting(
         new MultiSelectSetting(
            "Компоненты",
            "Что показывать в ватермарке.",
            new String[]{"Аватарка", "Логин", "ФПС", "Пинг", "Координаты", "Время"},
            "Аватарка",
            "Логин",
            "ФПС",
            "Время"
         )
      );
      this.textSetting = this.addSetting(new TextSetting("Порядок ватермарки", "Порядок компонентов ватермарки."));
      this.showDonatePotions = this.addSetting(
         new BooleanSetting("Показывать донатные зелья", "Показывать в зельях донатные зелья FunTime и SpookyTime вместо их эффектов.", true)
      );
      this.hitParticles = this.addSetting(new BooleanSetting("Партиклы из головы при ударе", "Из головы цели вылетают частицы при ударе.", true));

      this.load();
      this.centered.onChange(this::save);
      this.watermarkComponents.onChange(this::save);
      this.textSetting.onChange(this::save);
      this.showDonatePotions.onChange(this::save);
      this.hitParticles.onChange(this::save);
   }

   public static InterfaceModule getInstance2() {
      if (instance == null) {
         instance = new InterfaceModule();
      }
      return instance;
   }

   private static InterFace apple() {
      try {
         return InterFace.getInstance();
      } catch (Throwable ignored) {
         return null;
      }
   }

   @Override
   public boolean isEnabled() {
      InterFace interFace = apple();
      return interFace != null && interFace.isEnabled();
   }

   public boolean isElementEnabled(String id) {
      InterFace interFace = apple();
      if (interFace == null || !interFace.isEnabled()) {
         return false;
      }
      String name = InterFace.hudElementName(id);
      return name != null && interFace.element.getValue(name);
   }

   public void syncTheme() {
      int color;
      try {
         color = 0xFF000000 | ColorUtil.client() & 0xFFFFFF;
      } catch (Throwable ignored) {
         color = 0xFF4483FF;
      }
      if (color != this.appliedTheme) {
         this.appliedTheme = color;
         ClickGuiStyle.setAccent(color);
      }
   }

   public boolean isCentered() {
      return this.isEnabled() && this.centered.isChecked();
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("apple").resolve("hud_settings.json");
   }

   private void load() {
      this.loading = true;
      try {
         Path path = file();
         if (!Files.exists(path)) {
            return;
         }
         JsonObject json = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
         if (json.has("centered")) {
            this.centered.setValue(json.get("centered").getAsBoolean());
         }
         if (json.has("components")) {
            List<String> wanted = new java.util.ArrayList<>();
            json.getAsJsonArray("components").forEach(e -> wanted.add(e.getAsString()));
            for (String option : this.watermarkComponents.getOptions()) {
               if (wanted.contains(option) != this.watermarkComponents.isSelected(option)) {
                  this.watermarkComponents.toggleOption(option);
               }
            }
         }
         if (json.has("order")) {
            this.textSetting.setValue(json.get("order").getAsString());
         }
         if (json.has("donatePotions")) {
            this.showDonatePotions.setValue(json.get("donatePotions").getAsBoolean());
         }
         if (json.has("targetParticles")) {
            this.hitParticles.setValue(json.get("targetParticles").getAsBoolean());
         }
      } catch (Throwable ignored) {
      } finally {
         this.loading = false;
      }
   }

   private void save() {
      if (this.loading) {
         return;
      }
      try {
         JsonObject json = new JsonObject();
         json.addProperty("centered", this.centered.isChecked());
         com.google.gson.JsonArray components = new com.google.gson.JsonArray();
         for (String option : this.watermarkComponents.getSelectedOptions()) {
            components.add(option);
         }
         json.add("components", components);
         json.addProperty("order", this.textSetting.getValue() == null ? "" : this.textSetting.getValue());
         json.addProperty("donatePotions", this.showDonatePotions.isChecked());
         json.addProperty("targetParticles", this.hitParticles.isChecked());
         Path path = file();
         Files.createDirectories(path.getParent());
         Files.writeString(path, json.toString(), StandardCharsets.UTF_8);
      } catch (Throwable ignored) {
      }
   }
}
