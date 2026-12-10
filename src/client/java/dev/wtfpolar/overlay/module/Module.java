package dev.wtfpolar.overlay.module;

import dev.wtfpolar.overlay.MinecraftAccess;
import dev.wtfpolar.overlay.setting.Setting;
import dev.wtfpolar.overlay.util.InputBinding;

import java.util.ArrayList;

public abstract class Module implements MinecraftAccess {
   public String name;
   public String description;
   public ModuleCategory category;
   private final ArrayList<Setting<?>> settings = new ArrayList<>();

   protected Module(String name, String description, ModuleCategory category) {
      this.name = name;
      this.description = description == null ? "" : description;
      this.category = category;
   }

   protected <S extends Setting<?>> S addSetting(S setting) {
      this.settings.add(setting);
      return setting;
   }

   public ArrayList<Setting<?>> getSettings() {
      return this.settings;
   }

   public boolean hasSettings() {
      return !this.settings.isEmpty();
   }

   public abstract boolean isEnabled();

   public int getKeyCode() {
      return -1;
   }

   public boolean hasKeybind() {
      return this.getKeyCode() != -1;
   }

   public String getKeyName() {
      int code = this.getKeyCode();
      if (code == -1) {
         return "";
      }
      if (code >= 0 && code <= 7) {
         return InputBinding.mouseButton(code).getDisplayName();
      }
      return InputBinding.keyboardKey(code).getDisplayName();
   }
}
