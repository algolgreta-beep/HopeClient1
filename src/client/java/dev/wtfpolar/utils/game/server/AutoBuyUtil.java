package dev.wtfpolar.utils.game.server;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import lombok.Generated;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.ComponentChanges;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.text.Text;

public final class AutoBuyUtil {
    private static Pattern patternFuntime = Pattern.compile("\\$\\s*([0-9][\\d\\s,._]*)");
    private static Pattern loosePricePattern = Pattern.compile("([0-9][0-9\\s,._]*)");
    private static Pattern patternHollyWorld = Pattern.compile("Цена:(?:.*?\\{\"text\":\"([\\d ]+)\")");
    private static final Map<ItemStack, NbtCompound> nbtCompoundMap = Collections.synchronizedMap(new WeakHashMap<>());

    public static int getPrice(String nbt) {
        Matcher matcher = patternFuntime.matcher(nbt);
        if (matcher.find()) {
            String group = matcher.group(1);
            String digits = group.replaceAll("[\\s,._]", "");
            try {
                long value = Long.parseLong(digits);
                return value > 2147483647L ? Integer.MAX_VALUE : (int) value;
            } catch (NumberFormatException ignored) {
                return Integer.MAX_VALUE;
            }
        } else {
            matcher = patternHollyWorld.matcher(nbt);
            if (matcher.find()) {
                String digits = matcher.group(1).replaceAll(" ", "");
                return Integer.parseInt(digits);
            } else {
                return Integer.MAX_VALUE;
            }
        }
    }

    public static boolean checkDon(ItemStack itemStack) {
        return itemStack.getCustomName().getString().contains("★");
    }

    public static int getPrice(ItemStack itemStack) {
        return getPrice(getNBT(itemStack));
    }

    public static int getPriceLoose(ItemStack itemStack) {
        if (itemStack != null && !itemStack.isEmpty()) {
            int price = getPrice(itemStack);
            if (price > 0 && price != Integer.MAX_VALUE) {
                return price;
            } else {
                LoreComponent lore = itemStack.get(DataComponentTypes.LORE);
                if (lore != null && !lore.lines().isEmpty()) {
                    for (Text line : lore.lines()) {
                        price = getPriceLoose(line.getString());
                        if (price > 0 && price != Integer.MAX_VALUE) {
                            return price;
                        }
                    }
                }
                return getPriceLoose(getNBT(itemStack));
            }
        } else {
            return Integer.MAX_VALUE;
        }
    }

    private static int getPriceLoose(String text) {
        if (text != null && !text.isEmpty()) {
            String stripped = text.replaceAll("(?i)§[0-9A-FK-OR]", "").toLowerCase();
            if (!stripped.contains("$")
                && !stripped.contains("price")
                && !stripped.contains("цена")
                && !stripped.contains("стоим")
                && !stripped.contains("монет")
                && !stripped.contains("купить")
                && !stripped.contains("за штуку")) {
                return Integer.MAX_VALUE;
            } else {
                Matcher matcher = loosePricePattern.matcher(stripped);
                while (matcher.find()) {
                    String digits = matcher.group(1).replaceAll("[\\s,._]", "");
                    if (!digits.isEmpty()) {
                        try {
                            long value = Long.parseLong(digits);
                            return value > 2147483647L ? Integer.MAX_VALUE : (int) value;
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
                return Integer.MAX_VALUE;
            }
        } else {
            return Integer.MAX_VALUE;
        }
    }

    public static String getNBT(ItemStack itemStack) {
        return getTag(itemStack).toString();
    }

    public static String getKey(ItemStack itemStack) {
        NbtComponent custom = itemStack.get(DataComponentTypes.CUSTOM_DATA);
        if (custom != null) {
            NbtCompound data = custom.copyNbt();
            if (data.contains("kringeItems")) {
                return data.get("kringeItems").toString();
            }
        }
        return "";
    }

    public static NbtCompound getTag(ItemStack stack) {
        ComponentChanges changes = stack.getComponentChanges();
        ClientWorld world = MinecraftClient.getInstance().world;
        return world == null
            ? new NbtCompound()
            : nbtCompoundMap.computeIfAbsent(
                stack, itemStack -> (NbtCompound) ComponentChanges.CODEC.encodeStart(world.getRegistryManager().getOps(NbtOps.INSTANCE), changes).getOrThrow()
            );
    }

    public static boolean isAuction(ScreenHandler handledScreen) {
        return !(handledScreen.slots.size() == 90 && handledScreen.getSlot(49).getStack().getItem() == Items.NETHER_STAR);
    }

    public static boolean isWaitBuy(ScreenHandler handledScreen) {
        return !(handledScreen.slots.size() == 63 && handledScreen.getSlot(0).getStack().getItem() == Items.LIME_STAINED_GLASS_PANE);
    }

    @Generated
    private AutoBuyUtil() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }
}