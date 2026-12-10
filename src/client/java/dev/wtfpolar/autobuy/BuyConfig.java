package dev.wtfpolar.autobuy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.*;

public class BuyConfig {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final File FILE = new File(mc.runDirectory, "Apple/autobuy/items.json");
    private static final File PRICES_FILE = new File(mc.runDirectory, "Apple/autobuy/prices.json");
    private static final File DISCOUNT_FILE = new File(mc.runDirectory, "Apple/autobuy/discount.json");
    private static final File SETTINGS_FILE = new File(mc.runDirectory, "Apple/autobuy/settings.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Set<String> enabledItems = new HashSet<>();
    private static final Map<String, Long> priceMap = new HashMap<>();
    private static int discountPercentage = 20;
    private static int targetAnarchy = 506;
    private static long unburnableAmount = 20000000L;
    private static int clanAnarchy = 506;

    private static int scanSpeed = 2;
    private static int minimumDurability = 85;
    private static int buyPercentage = 95;
    private static int sellPercentage = 115;
    private static int relistDiscount = 5;
    private static int reparseMinutes = 10;
    private static boolean autoParser;
    private static boolean autoSell;
    private static final Map<String, Long> sellPriceMap = new HashMap<>();

    public static void load() {

        try {
            if (!FILE.exists()) {
                FILE.getParentFile().mkdirs();
                save();
            } else {
                FileReader reader = new FileReader(FILE);
                Set<String> loaded = GSON.fromJson(reader, new TypeToken<Set<String>>() {}.getType());
                reader.close();
                if (loaded != null) {
                    enabledItems.clear();
                    enabledItems.addAll(loaded);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        try {
            if (!PRICES_FILE.exists()) {
                PRICES_FILE.getParentFile().mkdirs();
                savePrices();
            } else {
                FileReader reader = new FileReader(PRICES_FILE);
                Map<String, Long> loaded = GSON.fromJson(reader, new TypeToken<Map<String, Long>>() {}.getType());
                reader.close();
                if (loaded != null) {
                    priceMap.clear();
                    priceMap.putAll(loaded);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        try {
            if (!DISCOUNT_FILE.exists()) {
                DISCOUNT_FILE.getParentFile().mkdirs();
                saveDiscount();
            } else {
                FileReader reader = new FileReader(DISCOUNT_FILE);
                Integer loaded = GSON.fromJson(reader, Integer.class);
                reader.close();
                if (loaded != null) {
                    discountPercentage = loaded;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        try {
            if (!SETTINGS_FILE.exists()) {
                SETTINGS_FILE.getParentFile().mkdirs();
                saveSettings();
            } else {
                FileReader reader = new FileReader(SETTINGS_FILE);
                JsonObjectData loaded = GSON.fromJson(reader, JsonObjectData.class);
                reader.close();
                if (loaded != null) {
                    targetAnarchy = loaded.targetAnarchy;
                    unburnableAmount = loaded.unburnableAmount;
                    clanAnarchy = loaded.clanAnarchy;
                    scanSpeed = Math.max(0, Math.min(2, loaded.scanSpeed));
                    minimumDurability = Math.max(0, Math.min(100, loaded.minimumDurability));
                    buyPercentage = Math.max(10, Math.min(200, loaded.buyPercentage));
                    sellPercentage = Math.max(10, Math.min(400, loaded.sellPercentage));
                    relistDiscount = Math.max(1, Math.min(50, loaded.relistDiscount));
                    reparseMinutes = Math.max(0, Math.min(60, loaded.reparseMinutes));
                    autoParser = loaded.autoParser;
                    autoSell = loaded.autoSell;
                    if (loaded.sellPrices != null) sellPriceMap.putAll(loaded.sellPrices);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void save() {
        try {
            if (!FILE.getParentFile().exists()) {
                FILE.getParentFile().mkdirs();
            }
            FileWriter writer = new FileWriter(FILE);
            GSON.toJson(enabledItems, writer);
            writer.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
        saveDiscount();
        saveSettings();
    }

    private static void savePrices() {
        try {
            if (!PRICES_FILE.getParentFile().exists()) {
                PRICES_FILE.getParentFile().mkdirs();
            }
            FileWriter writer = new FileWriter(PRICES_FILE);
            GSON.toJson(priceMap, writer);
            writer.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void saveDiscount() {
        try {
            if (!DISCOUNT_FILE.getParentFile().exists()) {
                DISCOUNT_FILE.getParentFile().mkdirs();
            }
            FileWriter writer = new FileWriter(DISCOUNT_FILE);
            GSON.toJson(discountPercentage, writer);
            writer.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void saveSettings() {
        try {
            if (!SETTINGS_FILE.getParentFile().exists()) {
                SETTINGS_FILE.getParentFile().mkdirs();
            }
            FileWriter writer = new FileWriter(SETTINGS_FILE);
            JsonObjectData data = new JsonObjectData();
            data.targetAnarchy = targetAnarchy;
            data.unburnableAmount = unburnableAmount;
            data.clanAnarchy = clanAnarchy;
            data.scanSpeed = scanSpeed;
            data.minimumDurability = minimumDurability;
            data.buyPercentage = buyPercentage;
            data.sellPercentage = sellPercentage;
            data.relistDiscount = relistDiscount;
            data.reparseMinutes = reparseMinutes;
            data.autoParser = autoParser;
            data.autoSell = autoSell;
            data.sellPrices = new HashMap<>(sellPriceMap);
            GSON.toJson(data, writer);
            writer.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static boolean isEnabled(String id) {
        return enabledItems.contains(id);
    }

    public static void toggle(String id) {
        if (enabledItems.contains(id)) {
            enabledItems.remove(id);
        } else {
            enabledItems.add(id);
        }
        save();
    }

    public static long getPrice(String id) {
        Long price = priceMap.get(id);
        return price != null ? price : -1L;
    }

    public static void setPrice(String id, long price) {
        priceMap.put(id, price);
        savePrices();
    }

    public static void clearPrice(String id) {
        priceMap.remove(id);
        savePrices();
    }

    public static int getDiscountPercentage() {
        return discountPercentage;
    }

    public static void setDiscountPercentage(int value) {
        discountPercentage = Math.max(1, Math.min(99, value));
    }

    public static int getTargetAnarchy() {
        return targetAnarchy;
    }

    public static void setTargetAnarchy(int anarchy) {
        targetAnarchy = anarchy;
        saveSettings();
    }

    public static long getUnburnableAmount() {
        return unburnableAmount;
    }

    public static void setUnburnableAmount(long amount) {
        unburnableAmount = amount;
        saveSettings();
    }

    public static int getClanAnarchy() {
        return clanAnarchy;
    }

    public static void setClanAnarchy(int anarchy) {
        clanAnarchy = anarchy;
        saveSettings();
    }

    public static int getScanSpeed() { return scanSpeed; }
    public static void setScanSpeed(int value) { scanSpeed = Math.max(0, Math.min(2, value)); saveSettings(); }
    public static int getMinimumDurability() { return minimumDurability; }
    public static void setMinimumDurability(int value) { minimumDurability = Math.max(0, Math.min(100, value)); saveSettings(); }
    public static int getBuyPercentage() { return buyPercentage; }
    public static void setBuyPercentage(int value) { buyPercentage = Math.max(10, Math.min(200, value)); saveSettings(); }
    public static int getSellPercentage() { return sellPercentage; }
    public static void setSellPercentage(int value) { sellPercentage = Math.max(10, Math.min(400, value)); saveSettings(); }
    public static int getRelistDiscount() { return relistDiscount; }
    public static void setRelistDiscount(int value) { relistDiscount = Math.max(1, Math.min(50, value)); saveSettings(); }
    public static int getReparseMinutes() { return reparseMinutes; }
    public static void setReparseMinutes(int value) { reparseMinutes = Math.max(0, Math.min(60, value)); saveSettings(); }
    public static boolean isAutoParser() { return autoParser; }
    public static void setAutoParser(boolean value) { autoParser = value; saveSettings(); }
    public static boolean isAutoSell() { return autoSell; }
    public static void setAutoSell(boolean value) { autoSell = value; saveSettings(); }
    public static long getSellPrice(String id) { return sellPriceMap.getOrDefault(id, -1L); }
    public static void setSellPrice(String id, long price) { sellPriceMap.put(id, price); saveSettings(); }

    public static class JsonObjectData {
        public int targetAnarchy = 506;
        public long unburnableAmount = 20000000L;
        public int clanAnarchy = 506;
        public int scanSpeed = 2;
        public int minimumDurability = 85;
        public int buyPercentage = 95;
        public int sellPercentage = 115;
        public int relistDiscount = 5;
        public int reparseMinutes = 10;
        public boolean autoParser;
        public boolean autoSell;
        public Map<String, Long> sellPrices = new HashMap<>();
    }
}
