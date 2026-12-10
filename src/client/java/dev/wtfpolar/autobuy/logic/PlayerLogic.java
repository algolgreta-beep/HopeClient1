package dev.wtfpolar.autobuy.logic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import dev.wtfpolar.autobuy.items.BuyItems;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class PlayerLogic {
    private static final double SELL_PERCENTAGE_MULTIPLIER = 1.15;
    private static final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public static void handlePostPurchaseAction(MinecraftClient mc) {

    }

    public static int countItemsInInventory(PlayerInventory inventory, String displayName) {
        int count = 0;
        String normTarget = AnLogic.normalizeName(displayName);
        for (int i = 0; i < 36; ++i) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isEmpty()) continue;
            String normName = AnLogic.normalizeName(stack.getName().getString());
            if (normTarget.isEmpty() || !normName.contains(normTarget)) continue;
            count += stack.getCount();
        }
        return count;
    }

    public static void recordPurchase(String itemId, int quantity, long unitPrice, List<PurchaseRecord> historyList) {
        BuyItems.BuyItem boughtItem = BuyItems.getById(itemId);
        String displayName = boughtItem != null ? boughtItem.getDisplayName() : itemId;
        long timestamp = System.currentTimeMillis();
        historyList.add(0, new PurchaseRecord(itemId, displayName, unitPrice, quantity, timestamp));
        if (historyList.size() > 200) {
            historyList.remove(historyList.size() - 1);
        }
        saveHistory(historyList);
    }

    public static void executeResellProcess(List<PurchaseRecord> historyList) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        AnLogic.setSellPaused(true);
        CompletableFuture.runAsync(() -> {
            try {
                mc.execute(() -> AnLogic.openAuction(mc));
                Thread.sleep(300L);

                CompletableFuture<Boolean> clickedStorage = new CompletableFuture<>();
                mc.execute(() -> {
                    if (mc.currentScreen instanceof GenericContainerScreen screen) {
                        if (screen.getScreenHandler() instanceof GenericContainerScreenHandler container) {
                            for (int i = 0; i < container.slots.size(); ++i) {
                                Slot slot = container.getSlot(i);
                                if (slot == null || !slot.hasStack() || !slot.getStack().getName().getString().contains("Хранилище"))
                                    continue;
                                AnLogic.clickSlot(mc, screen, i, 0, SlotActionType.PICKUP);
                                clickedStorage.complete(true);
                                return;
                            }
                        }
                    }
                    clickedStorage.complete(false);
                });

                if (!clickedStorage.get()) {
                    return;
                }
                Thread.sleep(300L);

                CompletableFuture<Boolean> clickedResell = new CompletableFuture<>();
                mc.execute(() -> {
                    if (mc.currentScreen instanceof GenericContainerScreen screen) {
                        if (screen.getScreenHandler() instanceof GenericContainerScreenHandler container) {
                            for (int i = 0; i < container.slots.size(); ++i) {
                                Slot slot = container.getSlot(i);
                                if (slot == null || !slot.hasStack() || !slot.getStack().getName().getString().contains("Перевыставить"))
                                    continue;
                                AnLogic.clickSlot(mc, screen, i, 0, SlotActionType.PICKUP);
                                clickedResell.complete(true);
                                return;
                            }
                        }
                    }
                    clickedResell.complete(false);
                });

                if (clickedResell.get()) {

                }
                Thread.sleep(300L);

                mc.execute(() -> {
                    if (mc.currentScreen != null) {
                        mc.currentScreen.close();
                    }
                });
                Thread.sleep(300L);
                mc.execute(() -> AnLogic.openAuction(mc));
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                AnLogic.setSellPaused(false);
            }
        });
    }

    public static void executeSellProcessForMessage(String originalText, List<PurchaseRecord> historyList) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        AnLogic.setSellPaused(true);
        CompletableFuture.runAsync(() -> {
            try {
                mc.execute(() -> {
                    if (mc.currentScreen != null) {
                        mc.currentScreen.close();
                    }
                });
                Thread.sleep(300L);

                if (historyList.isEmpty()) {
                    return;
                }

                List<PurchaseRecord> matchingRecords = new ArrayList<>();
                if (originalText != null) {
                    for (PurchaseRecord record : historyList) {
                        if (!originalText.contains(record.displayName)) continue;
                        matchingRecords.add(record);
                    }
                }
                if (matchingRecords.isEmpty()) {
                    matchingRecords.add(historyList.get(0));
                }

                AnLogic.loadPrices();
                JsonObject parsedPrices = AnLogic.getParsedPrices();

                for (PurchaseRecord lastPurchase : matchingRecords) {
                    long basePrice = lastPurchase.unitPrice;
                    if (parsedPrices.has(lastPurchase.id)) {
                        long parsePrice = parsedPrices.get(lastPurchase.id).getAsLong();
                        if (parsePrice > 0L) {
                            basePrice = parsePrice;
                        }
                    }

                    long sellPricePerUnit = (long) ((double) basePrice * 1.15);
                    long totalSellPrice = sellPricePerUnit * (long) lastPurchase.quantity;

                    CompletableFuture<Boolean> itemFoundAndMoved = new CompletableFuture<>();
                    mc.execute(() -> {
                        try {
                            PlayerInventory inventory = mc.player.getInventory();
                            int foundSlot = -1;
                            String normTargetName = AnLogic.normalizeName(lastPurchase.displayName);

                            for (int i = 0; i < 36; ++i) {
                                ItemStack stack = inventory.getStack(i);
                                if (stack.isEmpty() || normTargetName.isEmpty() ||
                                    !AnLogic.normalizeName(stack.getName().getString()).contains(normTargetName))
                                    continue;
                                foundSlot = i;
                                break;
                            }

                            if (foundSlot != -1) {
                                if (foundSlot < 9) {
                                    inventory.setSelectedSlot(foundSlot);
                                } else {
                                    inventory.setSelectedSlot(foundSlot % 9);
                                }
                                itemFoundAndMoved.complete(true);
                            } else {
                                itemFoundAndMoved.complete(false);
                            }
                        } catch (Exception e) {
                            itemFoundAndMoved.complete(false);
                        }
                    });

                    if (!itemFoundAndMoved.get()) continue;
                    Thread.sleep(200L);

                    mc.execute(() -> mc.player.networkHandler.sendChatCommand("ah sell " + totalSellPrice));
                    Thread.sleep(1000L);
                }
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                AnLogic.setSellPaused(false);
            }
        });
    }

    public static void saveHistory() {
        saveHistory(AnLogic.getHistory());
    }

    public static void saveHistory(List<PurchaseRecord> historyList) {
        File dir = new File("Apple" + File.separator + "autobuy");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File file = new File(dir, "history.json");
        JsonArray array = new JsonArray();
        for (PurchaseRecord record : historyList) {
            JsonObject obj = new JsonObject();
            obj.addProperty("id", record.id);
            obj.addProperty("name", record.displayName);
            obj.addProperty("price", record.unitPrice);
            obj.addProperty("quantity", record.quantity);
            obj.addProperty("timestamp", record.timestamp);
            array.add(obj);
        }
        try (FileWriter writer = new FileWriter(file)) {
            gson.toJson(array, writer);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void loadHistoryFromDisk() {
        loadHistoryFromDisk(AnLogic.getHistory());
    }

    public static void loadHistoryFromDisk(List<PurchaseRecord> historyList) {
        File file = new File("Apple" + File.separator + "autobuy" + File.separator + "history.json");
        if (!file.exists()) {
            return;
        }
        try (FileReader reader = new FileReader(file)) {
            JsonElement jsonElement = JsonParser.parseReader(reader);
            if (jsonElement.isJsonArray()) {
                for (JsonElement entry : jsonElement.getAsJsonArray()) {
                    JsonObject obj = entry.getAsJsonObject();
                    String id = obj.has("id") ? obj.get("id").getAsString() : "";
                    String name = obj.has("name") ? obj.get("name").getAsString() : "";
                    long price = obj.has("price") ? obj.get("price").getAsLong() : 0L;
                    int quantity = obj.has("quantity") ? obj.get("quantity").getAsInt() : 0;
                    long timestamp = obj.has("timestamp") ? obj.get("timestamp").getAsLong() : 0L;
                    historyList.add(new PurchaseRecord(id, name, price, quantity, timestamp));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static class PurchaseRecord {
        public final String id;
        public final String displayName;
        public final long unitPrice;
        public final int quantity;
        public final long timestamp;

        public PurchaseRecord(String id, String displayName, long unitPrice, int quantity, long timestamp) {
            this.id = id;
            this.displayName = displayName;
            this.unitPrice = unitPrice;
            this.quantity = quantity;
            this.timestamp = timestamp;
        }
    }

    public static class PendingPurchase {
        public final String itemId;
        public final String displayName;
        public final int quantity;
        public final long unitPrice;

        public PendingPurchase(String itemId, String displayName, int quantity, long unitPrice) {
            this.itemId = itemId;
            this.displayName = displayName;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }
    }
}
