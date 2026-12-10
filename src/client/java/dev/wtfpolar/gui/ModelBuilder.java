package dev.wtfpolar.gui;

import dev.wtfpolar.Client;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.settings.Setting;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ButtonSetting;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.ListSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class ModelBuilder {
    private ModelBuilder() {
    }

    public static Model.Root build() {
        Model.Root root = new Model.Root();
        root.brand = new Model.Brand();
        root.brand.name = "Apple";
        root.brand.version = "v" + Client.build;
        root.brand.tag = "apple client";
        root.search = "Search\u2026";

        Category[] categories = Category.values();
        root.categories = new Model.Category[categories.length + 2];
        for (int i = 0; i < categories.length; i++) {
            Category category = categories[i];
            Model.Category out = new Model.Category();
            out.id = category.name();
            out.name = categoryTitle(category);
            out.icon = categoryIcon(category);

            List<Model.Module> modules = new ArrayList<>();
            if (Client.get() != null && Client.get().moduleManager() != null) {
                for (Module module : Client.get().moduleManager().values()) {
                    if (module.getCategory() != category || module.isHidden()) {
                        continue;
                    }
                    modules.add(module(module));
                }
            }
            out.modules = modules.toArray(new Model.Module[0]);
            out.subtitle = categoryDescription(category);
            root.categories[i] = out;
        }
        root.categories[categories.length] = configsCategory();
        root.categories[categories.length + 1] = cloudCategory();
        return root;
    }

    private static Model.Category configsCategory() {
        Model.Category out = new Model.Category();
        out.id = "CONFIG";
        out.name = "Configs";
        out.icon = "folder";
        out.subtitle = "Save and load your settings";
        out.modules = new Model.Module[0];
        return out;
    }

    private static Model.Category cloudCategory() {
        Model.Category out = new Model.Category();
        out.id = "CLOUD";
        out.name = "Cloud";
        out.icon = "cloud";
        out.subtitle = "Configs from the cloud";
        out.modules = new Model.Module[0];
        return out;
    }

    private static Model.Module module(Module module) {
        Model.Module out = new Model.Module();
        out.name = module.getBigName() == null ? module.getName() : module.getBigName();
        if (module instanceof dev.wtfpolar.module.impl.render.BaseFinder) out.name += " · Premium";
        out.icon = iconFor(module);
        out.bind = Keys.name(module.getKey());
        out.enabled = module.isEnabled();
        out.dim = true;
        out.desc = wrap(module.getDesc());
        out.toggle = module::toggle;
        out.state = module::isEnabled;
        out.bindSync = module::setKey;

        List<Model.Setting> settings = new ArrayList<>();
        for (Setting<?> setting : module.getSettings()) {
            Model.Setting mapped = setting(setting);
            if (mapped != null) {
                settings.add(mapped);
            }
        }
        out.settings = settings.toArray(new Model.Setting[0]);
        return out;
    }

    public static String iconFor(Module module) {
        String name = module.getName();
        if (name != null) {
            switch (name) {
                case "Aim Assist":
                case "Aim Bot":
                case "TriggerBot":
                case "Free Camera":
                case "Free Look":
                case "OpenWalls":
                case "Block ESP":
                case "Entity Esp":
                case "Shader ESP":
                case "Target Esp":
                case "Warden ESP":
                case "Name Tag":
                case "Health Alert":
                case "No Render":
                case "Optimka":
                case "Globals":
                case "World Tweaks":
                    return "eye";
                case "Attack Aura":
                case "Criticals":
                case "Auto Tool":
                    return "sword";
                case "Auto Totem":
                case "Auto Accept":
                case "Auto Captcha":
                case "Auto Milk":
                case "DanjHelper":
                    return "check";
                case "Auto Swap":
                case "No Slot Change":
                case "Lock Slot":
                case "Auction Helper":
                case "Auto Storage":
                case "Chest Stealer":
                case "Item Scroller":
                case "KineticLyrics":
                case "Pioneer":
                    return "list";
                case "Anti Bot":
                case "No Friend Damage":
                case "No Push":
                case "Pvp Safe":
                case "Auto Leave":
                case "Fake Player":
                case "Name Protect":
                case "DiscordRPC":
                case "Click Helper":
                    return "user";
                case "Hit Boxes":
                case "Inventory Move":
                case "Click Gui":
                case "Auto Buy":
                case "Auto Resell":
                case "Auto Invest":
                case "Auto Clan Upgrade":
                    return "grid";
                case "Use Tracker":
                case "Use World Tracker":
                case "Auto Parser":
                case "AncientBot":
                case "Ancient Xray":
                case "KeyFinder":
                case "SP Joiner":
                case "Warden Helper":
                case "Scan World":
                    return "search";
                case "Speed":
                case "Sprint":
                case "No Slow":
                case "No Web":
                case "Spider":
                case "Air Stuck":
                case "Elytra Helper":
                case "No Delay":
                case "Arrows":
                case "Trajectories":
                case "BaritonePath":
                case "Swing Animation":
                    return "move";
                case "Atmosphere":
                case "Ambience":
                case "Particles":
                case "Trails":
                case "Svetoch":
                case "Jump Circle":
                case "Jump Cube":
                case "World Cubes":
                case "China Hat":
                case "Kill Effect":
                case "Hands":
                case "Glass Hands":
                case "Glass Block":
                case "Glass Vapor":
                case "Totem Ghost":
                case "Auto Eat":
                case "AutoBrewing":
                case "Nuker":
                case "Mine Assistant":
                case "Apple Farmer":
                case "Aura Crafter":
                case "CrystalAura":
                case "AnchorAura":
                    return "cube";
                default:
                    break;
            }
        }
        return categoryIcon(module.getCategory());
    }

    private static String categoryIcon(Category category) {
        if (category == null) {
            return "gear";
        }
        switch (category) {
            case COMBAT:
                return "crosshairs";
            case MOVEMENT:
                return "person-running";
            case PLAYER:
                return "user";
            case RENDER:
                return "eye";
            case PVE:
                return "cube";
            default:
                return "gear";
        }
    }

    private static String categoryTitle(Category category) {
        return category == Category.RENDER ? "Visuals" : category.getName();
    }

    private static String categoryDescription(Category category) {
        switch (category) {
            case COMBAT:
                return "Attack and defense modules";
            case MOVEMENT:
                return "Movement and travel modules";
            case PLAYER:
                return "Player automation modules";
            case RENDER:
                return "Visual modules and overlays";
            case PVE:
                return "Фарм и заработок";
            default:
                return "Utility and misc modules";
        }
    }

    private static Model.Setting setting(Setting<?> setting) {
        Model.Setting out = new Model.Setting();
        out.name = setting.getName();
        out.visible = () -> {
            try {
                return setting.getVisible() == null || setting.getVisible().get();
            } catch (Throwable t) {
                return true;
            }
        };

        if (setting instanceof BooleanSetting bool) {
            out.kind = "toggle";
            out.on = bool.isValue();
            out.sync = v -> bool.set(v.on);
            return out;
        }
        if (setting instanceof SliderSetting slider) {
            out.kind = "slider";
            out.min = slider.min;
            out.max = slider.max;
            out.step = slider.increment;
            out.value = slider.getValue() == null ? slider.min : slider.getValue();
            out.sync = v -> slider.set(v.value);
            return out;
        }
        if (setting instanceof ModeSetting mode) {
            out.kind = "mode";
            out.options = mode.values.toArray(new String[0]);
            out.index = mode.getIndex();
            out.sync = v -> {
                if (v.options.length > 0) {
                    mode.set(v.options[clamp(v.index, v.options.length)]);
                }
            };
            return out;
        }
        if (setting instanceof MultiBooleanSetting multi) {
            Collection<BooleanSetting> values = multi.getValues();
            out.kind = "multi";
            List<String> names = new ArrayList<>();
            List<Integer> selected = new ArrayList<>();
            int index = 0;
            for (BooleanSetting bool : values) {
                names.add(bool.getName());
                if (bool.isValue()) {
                    selected.add(index);
                }
                index++;
            }
            out.options = names.toArray(new String[0]);
            out.selected = selected.stream().mapToInt(Integer::intValue).toArray();
            out.sync = v -> {
                int i = 0;
                for (BooleanSetting bool : values) {
                    boolean on = false;
                    if (v.selected != null) {
                        for (int s : v.selected) {
                            if (s == i) {
                                on = true;
                                break;
                            }
                        }
                    }
                    if (bool.isValue() != on) {
                        bool.set(on);
                    }
                    i++;
                }
            };
            return out;
        }
        if (setting instanceof BindSetting bind) {
            out.kind = "bind";
            Integer key = bind.getValue();
            out.keyCode = key == null ? -1 : key;
            out.key = Keys.name(out.keyCode);
            out.sync = v -> bind.set(v.keyCode);
            return out;
        }
        if (setting instanceof ButtonSetting button) {
            out.kind = "button";
            out.sync = v -> button.press();
            return out;
        }
        if (setting instanceof ColorSetting color) {
            out.kind = "color";
            Integer value = color.getValue();
            out.color = value == null ? 0xFFFFFFFF : value;
            out.sync = v -> color.set(v.color);
            return out;
        }
        if (setting instanceof StringSetting text) {
            out.kind = "text";
            String value = text.getValue();
            out.text = value == null ? "" : value;
            out.sync = v -> text.set(v.text);
            return out;
        }
        if (setting instanceof ListSetting<?> list) {
            out.kind = "mode";
            List<?> values = list.values;
            out.options = values.stream().map(String::valueOf).toArray(String[]::new);
            out.index = list.getIndex();
            out.sync = v -> {
                if (!values.isEmpty()) {
                    list.setAsObject(values.get(clamp(v.index, values.size())));
                }
            };
            return out;
        }
        return null;
    }

    private static int clamp(int index, int size) {
        if (index < 0) {
            return 0;
        }
        return Math.min(index, size - 1);
    }

    private static String[] wrap(String desc) {
        if (desc == null || desc.isBlank()) {
            return new String[0];
        }
        List<String> lines = new ArrayList<>();
        String clean = desc.replace('\r', '\n').replace("\n\n", "\n");
        for (String raw : clean.split("\n")) {
            String line = raw.trim();
            while (line.length() > 46 && lines.size() < 3) {
                int cut = line.lastIndexOf(' ', 46);
                if (cut < 16) {
                    cut = 46;
                }
                lines.add(line.substring(0, cut).trim());
                line = line.substring(cut).trim();
            }
            if (!line.isEmpty() && lines.size() < 3) {
                lines.add(line);
            }
            if (lines.size() >= 3) {
                break;
            }
        }
        return lines.toArray(new String[0]);
    }
}
