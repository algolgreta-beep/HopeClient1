package dev.wtfpolar.config;

import com.google.gson.*;
import dev.wtfpolar.Client;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.settings.Setting;
import dev.wtfpolar.module.api.settings.impl.*;
import dev.wtfpolar.module.impl.display.InterFace;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class ConfigManager {
    public static final String AUTO_CONFIG = "auto";

    public static final String RESET_CONFIG = "reset";
    private static final Path CONFIG_DIR = Path.of("C:/AppleDlc/Apple/config");

    public static Path directory() {
        return CONFIG_DIR;
    }
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private int tickTimer = 0;

    public void setup() {
        try {
            Files.createDirectories(CONFIG_DIR);
        } catch (IOException e) {
            e.printStackTrace();
        }
        Client.eventHandler().subscribe(this);
    }

    public void init() {
        ensureReset();
        load(AUTO_CONFIG);
    }

    private void ensureReset() {
        try {
            Files.createDirectories(CONFIG_DIR);
            if (!Files.exists(CONFIG_DIR.resolve(RESET_CONFIG + ".json"))) {
                save(RESET_CONFIG);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {

    }

    @EventHandler
    public void onTick(EventTick event) {
        if (++tickTimer >= 1200) {
            tickTimer = 0;
            final JsonObject root = buildRoot();
            AUTOSAVE_IO.execute(() -> {
                String json = GSON.toJson(root);
                if (json.equals(lastAutoJson)) return;
                lastAutoJson = json;
                try {
                    Files.writeString(CONFIG_DIR.resolve(AUTO_CONFIG + ".json"), json, StandardCharsets.UTF_8);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            });
        }
    }

    private static final java.util.concurrent.ExecutorService AUTOSAVE_IO =
            java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "Apple-ConfigAutosave");
                t.setDaemon(true);
                return t;
            });
    private volatile String lastAutoJson;

    public void autoSave() {
        save(AUTO_CONFIG);
    }

    public void save(String name) {
        JsonObject root = buildRoot();
        if (AUTO_CONFIG.equals(name)) lastAutoJson = null;

        Path file = CONFIG_DIR.resolve(name + ".json");
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(file.toFile()), StandardCharsets.UTF_8)) {
            GSON.toJson(root, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private JsonObject buildRoot() {
        JsonObject root = new JsonObject();
        JsonObject modules = new JsonObject();

        for (Module module : Client.get().moduleManager().values()) {
            JsonObject moduleObj = new JsonObject();
            moduleObj.addProperty("enabled", module.isEnabled());
            moduleObj.addProperty("key", module.getKey());

            JsonObject settings = new JsonObject();
            for (Setting<?> setting : module.getSettings()) {
                serializeSetting(settings, setting);
            }
            moduleObj.add("settings", settings);
            modules.add(module.getName(), moduleObj);
        }

        root.add("modules", modules);
        return root;
    }

    public boolean load(String name) {
        Path file = CONFIG_DIR.resolve(name + ".json");
        if (!Files.exists(file)) return false;

        try (Reader reader = new InputStreamReader(new FileInputStream(file.toFile()), StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject modules = root.getAsJsonObject("modules");

            for (Module module : Client.get().moduleManager().values()) {
                if (!modules.has(module.getName())) continue;
                JsonObject moduleObj = modules.getAsJsonObject(module.getName());

                if (moduleObj.has("enabled")) {
                    module.setEnabled(moduleObj.get("enabled").getAsBoolean(), false);
                }

                if (moduleObj.has("key")) {
                    module.setKey(moduleObj.get("key").getAsInt());
                }

                if (moduleObj.has("settings")) {
                    JsonObject settings = moduleObj.getAsJsonObject("settings");
                    for (Setting<?> setting : module.getSettings()) {
                        deserializeSetting(settings, setting);
                    }
                }
            }
            InterFace.syncBlurToggle();
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    public Path getConfigDir() { return CONFIG_DIR; }

    public boolean delete(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        try {
            return Files.deleteIfExists(CONFIG_DIR.resolve(name + ".json"));
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<String> listConfigs() {
        List<String> configs = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(CONFIG_DIR, "*.json")) {
            for (Path path : stream) {
                String fileName = path.getFileName().toString();
                configs.add(fileName.substring(0, fileName.length() - 5));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return configs;
    }

    private void serializeSetting(JsonObject obj, Setting<?> setting) {
        if (setting instanceof DragSetting drag) {
            JsonObject vec = new JsonObject();
            vec.addProperty("x", drag.position.x);
            vec.addProperty("y", drag.position.y);
            obj.add(setting.getName(), vec);
            return;
        }
        if (setting instanceof MultiBooleanSetting ms) {
            JsonObject msObj = new JsonObject();
            for (BooleanSetting val : ms.getValues()) {
                msObj.addProperty(val.getName().toLowerCase(), val.getValue());
            }
            obj.add(setting.getName(), msObj);
            return;
        }
        if (setting instanceof BlockListSetting bl) {
            JsonArray arr = new JsonArray();
            for (String id : bl.getIds()) arr.add(id);
            obj.add(setting.getName(), arr);
            return;
        }
        if (setting instanceof PixelGridSetting grid) {
            JsonArray arr = new JsonArray();
            for (String row : grid.toRows()) arr.add(row);
            obj.add(setting.getName(), arr);
            return;
        }
        Object value = setting.getValue();
        if (value instanceof Boolean b)      obj.addProperty(setting.getName(), b);
        else if (value instanceof Float f)   obj.addProperty(setting.getName(), f);
        else if (value instanceof String s)  obj.addProperty(setting.getName(), s);
        else if (value instanceof Integer i) obj.addProperty(setting.getName(), i);
    }

    private void deserializeSetting(JsonObject obj, Setting<?> setting) {
        String settingKey = setting.getName();
        if (!obj.has(settingKey)) {
            settingKey = switch (settingKey) {
                case "Режим цвета" -> "Color mode";
                case "Цвет" -> "Color";
                case "Длительность" -> "Duration";
                case "Высота луча" -> "Beam height";
                case "Ширина луча" -> "Beam width";
                case "Цвет шахеда" -> "Цвет Shahed";
                case "Снап на 360°" -> "Legit Snap 360";
                case "Угол обзора" -> "Legit FOV";
                case "Скорость доводки" -> "Legit Aim Speed";
                case "Сила доводки" -> "Legit Aim Strength";
                case "Дрожание прицела" -> "Legit Aim Jitter";
                default -> settingKey;
            };
        }
        if (!obj.has(settingKey)) return;
        JsonElement el = obj.get(settingKey);

        if (setting instanceof DragSetting drag && el.isJsonObject()) {
            JsonObject vec = el.getAsJsonObject();
            drag.position.set(vec.get("x").getAsFloat(), vec.get("y").getAsFloat());
            drag.targetPosition.set(drag.position);
        } else if (setting instanceof MultiBooleanSetting ms && el.isJsonObject()) {
            JsonObject msObj = el.getAsJsonObject();
            for (BooleanSetting val : ms.getValues()) {
                String key = val.getName().toLowerCase();
                if (msObj.has(key)) val.set(msObj.get(key).getAsBoolean());
            }
        } else if (setting instanceof BlockListSetting bl && el.isJsonArray()) {
            bl.getIds().clear();
            for (JsonElement e : el.getAsJsonArray()) {
                String id = e.getAsString();
                if (!bl.getIds().contains(id)) bl.getIds().add(id);
            }
        } else if (setting instanceof PixelGridSetting grid && el.isJsonArray()) {
            List<String> rows = new ArrayList<>();
            for (JsonElement e : el.getAsJsonArray()) rows.add(e.getAsString());
            grid.fromRows(rows);
        } else if (setting instanceof BooleanSetting bs)      bs.set(el.getAsBoolean());
        else if (setting instanceof BooleanSettingHud bs)      bs.set(el.getAsBoolean());
        else if (setting instanceof SliderSetting ss)  ss.set(el.getAsFloat());
        else if (setting instanceof ModeSetting ms)    ms.set(el.getAsString());
        else if (setting instanceof ModeSettingHud ms)    ms.set(el.getAsString());
        else if (setting instanceof BindSetting bind)  bind.set(el.getAsInt());
        else if (setting instanceof ColorSetting cs)   cs.set(el.getAsInt());
        else if (setting instanceof StringSetting str) str.set(el.getAsString());
    }
}
