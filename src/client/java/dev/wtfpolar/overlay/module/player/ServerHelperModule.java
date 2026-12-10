package dev.wtfpolar.overlay.module.player;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.impl.player.ClickHelper;
import dev.wtfpolar.overlay.setting.KeybindSetting;
import dev.wtfpolar.overlay.util.InputBinding;

import java.util.ArrayList;
import java.util.Locale;

public final class ServerHelperModule {
   private static final ServerHelperModule INSTANCE = new ServerHelperModule();
   private final ArrayList<ServerHelperEntry> binds = new ArrayList<>();
   private final ArrayList<ServerHelperEntry> active = new ArrayList<>();
   private ClickHelper boundTo;
   public final ServerMode modeSetting = new ServerMode();

   private ServerHelperModule() {
   }

   public static ServerHelperModule getInstance2() {
      return INSTANCE;
   }

   public boolean isEnabled() {
      return this.modeSetting.isSelected("FunTime") || this.modeSetting.isSelected("SpookyTime");
   }

   public ArrayList<ServerHelperEntry> collectActive() {
      this.active.clear();
      ClickHelper helper;
      try {
         helper = ClickHelper.getInstance();
      } catch (Throwable ignored) {
         return this.active;
      }
      if (helper == null || !helper.isEnabled()) {
         return this.active;
      }
      if (helper != this.boundTo) {
         this.boundTo = helper;
         this.rebuild(helper);
      }
      for (ServerHelperEntry bind : this.binds) {
         if (bind.refresh()) {
            this.active.add(bind);
         }
      }
      return this.active;
   }

   private void rebuild(ClickHelper h) {
      this.binds.clear();
      add(h.perka, "Перка", Items.ENDER_PEARL, null);
      add(h.chorusKey, "Хорус", Items.CHORUS_FRUIT, null);
      add(h.expKey, "Опыт", Items.EXPERIENCE_BOTTLE, null);
      add(h.eyeKey, "Дезориентация", Items.ENDER_EYE, null);
      add(h.sugarKey, "Явная пыль", Items.SUGAR, null);
      add(h.snowKey, "Снежок", Items.SNOWBALL, null);
      add(h.plastKey, "Пласт", Items.DRIED_KELP, null);
      add(h.trapKey, "Трапка", Items.NETHERITE_SCRAP, null);
      add(h.windKey, "Заряд ветра", Items.WIND_CHARGE, null);
      add(h.bojAurakey, "Божья аура", Items.PHANTOM_MEMBRANE, null);
      add(h.keySerka, "Радиация", null, "зелье радиации");
      add(h.keyHilka, "Святая вода", null, "святая вода");
      add(h.palladinKey, "Палладин", null, "зелье палладина");
      add(h.assassinKey, "Ассасин", null, "зелье ассасина");
      add(h.sleepKey, "Снотворное", null, "снотворное");
      add(h.angerKey, "Гнев", null, "зелье гнева");
      add(h.holyStunKey, "Стан", Items.NETHER_STAR, null);
      add(h.holyTrapKey, "Трапка", Items.POPPED_CHORUS_FRUIT, null);
      add(h.holyExplosiveTrapKey, "Взрывная трапка", Items.PRISMARINE_SHARD, null);
      add(h.holyExplosiveKey, "Взрывная штука", Items.FIRE_CHARGE, null);
      add(h.holySnowKey, "Ком снега", Items.SNOWBALL, null);
   }

   private void add(BindSetting setting, String name, Item item, String nameMatch) {
      if (setting != null) {
         this.binds.add(new ServerHelperEntry(setting, name, item, nameMatch));
      }
   }

   public static final class ServerMode {
      public boolean isSelected(String mode) {
         MinecraftClient mc = MinecraftClient.getInstance();
         ServerInfo entry = mc == null ? null : mc.getCurrentServerEntry();
         if (entry == null || entry.address == null) {
            return false;
         }
         String address = entry.address.toLowerCase(Locale.ROOT);
         return switch (mode) {
            case "FunTime" -> address.contains("funtime");
            case "SpookyTime" -> address.contains("spookytime");
            default -> false;
         };
      }
   }

   public static final class ServerHelperEntry {
      private final BindSetting source;
      private final Item item;
      private final String nameMatch;
      private final KeybindSetting keybindSetting;
      private int lastKey = Integer.MIN_VALUE;

      private ServerHelperEntry(BindSetting source, String name, Item item, String nameMatch) {
         this.source = source;
         this.item = item;
         this.nameMatch = nameMatch;
         this.keybindSetting = new KeybindSetting(name, "");
      }

      boolean refresh() {
         Integer value = this.source.get();
         int key = value == null ? -1 : value;
         if (key != this.lastKey) {
            this.lastKey = key;
            if (key < 0) {
               this.keybindSetting.setBinding(InputBinding.UNBOUND);
            } else if (key <= 7) {
               this.keybindSetting.setBinding(InputBinding.mouseButton(key));
            } else {
               this.keybindSetting.setBinding(InputBinding.keyboardKey(key));
            }
         }
         Boolean visible;
         try {
            visible = this.source.getVisible().get();
         } catch (Throwable ignored) {
            visible = Boolean.TRUE;
         }
         return key >= 0 && (visible == null || visible);
      }

      public Item getItem() {
         return this.item;
      }

      public KeybindSetting getKeybindSetting() {
         return this.keybindSetting;
      }

      public boolean matches(ItemStack itemStack) {
         if (itemStack == null || itemStack.isEmpty()) {
            return false;
         }
         if (this.item != null) {
            return itemStack.isOf(this.item);
         }
         return this.nameMatch != null && itemStack.getName().getString().toLowerCase(Locale.ROOT).contains(this.nameMatch);
      }
   }
}
