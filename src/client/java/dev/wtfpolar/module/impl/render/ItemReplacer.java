package dev.wtfpolar.module.impl.render;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ButtonSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.screen.ItemReplacerScreen;

import java.util.List;

@ModuleInfo(name = "Item Replacer", category = Category.OTHER, desc = "Заменяет модели мечей и топоров в руке")
public class ItemReplacer extends Module {
    public static final String[] SWORD_MODELS = {
            "Abominable Blade",
            "Abominable Great Saber",
            "Abominable Scythe",
            "Acidic Cleaver",
            "Amethyst Shuriken",
            "Ancient Royal Great Sword",
            "Aquatic Sacred Blade",
            "Arcanethyst",
            "Ashura's Blade",
            "Awakened Lichblade",
            "Blood Edge",
            "Bloody Death",
            "Bramblethorn",
            "Brimstone Claymore",
            "Carian Knight's Sword",
            "Chrono Blade",
            "Corrupted Mythic Blade",
            "Creation Splitter",
            "Crescent Rose",
            "Cyber Katana",
            "Cyber Mantis Blade",
            "Cyber Sword",
            "Cybernetic Chainsaw Blade",
            "Cybernetic Katana",
            "Cybernetic Knife",
            "Dainsleif",
            "Dark Blade",
            "Dark Cleaver",
            "Death Knight's Dagger",
            "Death Knight's Sword",
            "Demigod's Unholy Blade",
            "Demigod's Unholy Halberd",
            "Demon Lord's Sword",
            "Demonic Blade",
            "Demonic Cleaver",
            "Divine Justice",
            "Divine Punisher",
            "Divine Reaper",
            "Dragon Slaying blade",
            "Edge Of The Astral Plane",
            "Emberblade",
            "Enigma",
            "Epic Sword",
            "Estoc",
            "Fallen God's Spear",
            "Fallen God's Sword",
            "Floral Longsword",
            "Floral Sabre",
            "Forest Guardian's Glaive",
            "Frost Blade",
            "Frost Scythe",
            "Hearthflame",
            "Hero Sword",
            "Holy Moonlight Sword",
            "Hornet's Needle",
            "Icewhisper",
            "Jade Halberd",
            "Katana",
            "Legendary Sword",
            "Longsword",
            "Magi Scythe",
            "Masamune",
            "Molten Blade",
            "Molten Sword",
            "Muramasa",
            "Mystical Spellblade",
            "Mythic Blade",
            "Ocean's Rage",
            "Partisan",
            "Pharaoh's Treasure",
            "Pheonix Grace",
            "Plague Longsword",
            "Power Fuse Sword",
            "Requiem of the Ninth Abyss",
            "Ribbon Cleaver",
            "Righteous Relic",
            "Rivers Of Blood",
            "Royal Chakram",
            "Royal Rapier",
            "Sabre",
            "Scissor Blade",
            "Sculk Cleaver",
            "Sculk Scythe",
            "Sculk Sword",
            "Sentinel's Will",
            "Silverine Blade",
            "Soul Claws",
            "Soul Collector",
            "Soul Devourer",
            "Soul Edge",
            "Soul Harvester",
            "Soul Stealer",
            "Soulrender",
            "Star's Edge",
            "Steel Sword",
            "Stop Sign",
            "Storm Bringer",
            "Storm's Edge",
            "Sunbreak",
            "Tengen's Blade",
            "Terra Blade",
            "Thousand Demon Daggers",
            "Thunder Bringer",
            "Thunderbrand",
            "True Excalibur",
            "Vampiric Needle",
            "Wakizashi",
            "Watcher Claymore",
            "Watching Warglaive",
            "Waxweaver",
            "Whisperwind",
            "Wickpiercer",
            "Wraith Scythe",
            "Yoru"
    };

    public static final String[] AXE_MODELS = {
            "Demon Lord's Great Axe",
            "Divine Axe Rhitta",
            "Frost Axe",
            "Mjolnir",
            "Power Fuse Hammer"
    };

    public static final String[] SWORD_TARGETS = {
            "wooden_sword",
            "stone_sword",
            "copper_sword",
            "iron_sword",
            "golden_sword",
            "diamond_sword",
            "netherite_sword"
    };

    public static final String[] AXE_TARGETS = {
            "wooden_axe",
            "stone_axe",
            "copper_axe",
            "iron_axe",
            "golden_axe",
            "diamond_axe",
            "netherite_axe"
    };

    private static ItemReplacer instance;
    private static int previewDepth;

    public final ModeSetting swordModel = new ModeSetting(this, "Модель меча", SWORD_MODELS);
    public final ModeSetting axeModel = new ModeSetting(this, "Модель топора", AXE_MODELS);
    public final MultiBooleanSetting swordTargets = new MultiBooleanSetting(this, "Мечи", targetSettings(SWORD_TARGETS));
    public final MultiBooleanSetting axeTargets = new MultiBooleanSetting(this, "Топоры", targetSettings(AXE_TARGETS));
    public final ButtonSetting openEditor = new ButtonSetting(this, "Открыть редактор", this::openEditor);

    public ItemReplacer() {
        instance = this;
        swordModel.set("Katana");
        axeModel.set("Demon Lord's Great Axe");

        swordModel.setVisible(() -> false);
        axeModel.setVisible(() -> false);
        swordTargets.setVisible(() -> false);
        axeTargets.setVisible(() -> false);
    }

    public static ItemReplacer getInstance() {
        return instance;
    }

    public ItemStack getRenderStack(ItemStack stack) {
        if (previewDepth > 0 || !isEnabled() || stack.isEmpty()) {
            return stack;
        }

        String path = Registries.ITEM.getId(stack.getItem()).getPath();
        String replacement = null;

        if (path.endsWith("_sword")) {
            BooleanSetting target = swordTargets.get(path);
            if (target != null && target.getValue()) {
                replacement = swordModel.getValue();
            }
        } else if (path.endsWith("_axe")) {
            BooleanSetting target = axeTargets.get(path);
            if (target != null && target.getValue()) {
                replacement = axeModel.getValue();
            }
        }

        if (replacement == null) {
            return stack;
        }

        ItemStack copy = stack.copy();
        applyModel(copy, replacement);
        return copy;
    }

    public static ItemStack previewStack(boolean axe, String model) {
        ItemStack stack = new ItemStack(axe ? Items.IRON_AXE : Items.IRON_SWORD);
        applyModel(stack, model);
        return stack;
    }

    public static void beginPreviewRender() {
        previewDepth++;
    }

    public static void endPreviewRender() {
        previewDepth = Math.max(0, previewDepth - 1);
    }

    public static void applyModel(ItemStack stack, String model) {
        stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(
                List.of(),
                List.of(),
                List.of(model),
                List.of()
        ));
    }

    private void openEditor() {
        Screen parent = mc.currentScreen;
        mc.setScreen(new ItemReplacerScreen(this, parent));
    }

    private static BooleanSetting[] targetSettings(String[] ids) {
        BooleanSetting[] settings = new BooleanSetting[ids.length];
        for (int i = 0; i < ids.length; i++) {
            settings[i] = new BooleanSetting(ids[i], true);
        }
        return settings;
    }
}
