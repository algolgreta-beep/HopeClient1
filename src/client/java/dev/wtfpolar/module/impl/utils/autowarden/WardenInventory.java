package dev.wtfpolar.module.impl.utils.autowarden;

import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

final class WardenInventory {
    private static final int PLAYER_SLOTS = 36;
    private static final Set<Item> FOOD = Set.of(
            Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN, Items.COOKED_MUTTON,
            Items.COOKED_RABBIT, Items.GOLDEN_CARROT, Items.CARROT, Items.BREAD, Items.BAKED_POTATO);

    private WardenInventory() {
    }

    static int countInvisibility(ClientPlayerEntity player) {
        return count(player, WardenInventory::isInvisibility);
    }

    static int countSpeed(ClientPlayerEntity player) {
        return count(player, WardenInventory::isSpeed);
    }

    static int countFood(ClientPlayerEntity player) {
        return count(player, WardenInventory::isFood);
    }

    static int freeSlots(ClientPlayerEntity player) {
        int free = 0;
        for (int i = 0; i < PLAYER_SLOTS; i++) {
            if (player.getInventory().getStack(i).isEmpty()) free++;
        }
        return free;
    }

    static boolean carryingValuables(ClientPlayerEntity player) {
        for (int i = 0; i < PLAYER_SLOTS; i++) {
            if (isValuable(player.getInventory().getStack(i))) return true;
        }
        return false;
    }

    static boolean[] occupiedSlots(ClientPlayerEntity player) {
        boolean[] own = new boolean[PLAYER_SLOTS];
        for (int i = 0; i < PLAYER_SLOTS; i++) own[i] = !player.getInventory().getStack(i).isEmpty();
        return own;
    }

    static boolean carryingLoot(ClientPlayerEntity player, boolean[] own) {
        for (int i = 0; i < PLAYER_SLOTS; i++) {
            if (!own[i] && isValuable(player.getInventory().getStack(i))) return true;
        }
        return false;
    }

    static boolean putLoot(ScreenHandler handler, ClientPlayerEntity player, boolean[] own) {
        for (int id = containerSlots(handler); id < handler.slots.size(); id++) {
            Slot slot = handler.getSlot(id);
            if (slot.inventory != player.getInventory()) continue;
            int index = slot.getIndex();
            if (index < 0 || index >= PLAYER_SLOTS || own[index]) continue;
            if (slot.hasStack() && isValuable(slot.getStack())) {
                quickMove(handler, id);
                return true;
            }
        }
        return false;
    }

    static boolean isInvisibility(ItemStack stack) {
        return potionWith(stack, StatusEffects.INVISIBILITY, true);
    }

    static boolean isSpeed(ItemStack stack) {
        return potionWith(stack, StatusEffects.SPEED, true);
    }

    static boolean isFood(ItemStack stack) {
        return stack != null && !stack.isEmpty() && FOOD.contains(stack.getItem());
    }

    static boolean isSupply(ItemStack stack) {
        return isInvisibility(stack) || isSpeed(stack) || isFood(stack);
    }

    static boolean isValuable(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && !stack.isOf(Items.TRIPWIRE_HOOK) && !stack.isOf(Items.GLASS_BOTTLE)
                && !isSupply(stack);
    }

    static int containerSlots(ScreenHandler handler) {
        return Math.max(0, handler.slots.size() - PLAYER_SLOTS);
    }

    static boolean takeFirst(ScreenHandler handler, Predicate<ItemStack> predicate) {
        int slots = containerSlots(handler);
        for (int id = 0; id < slots; id++) {
            Slot slot = handler.getSlot(id);
            if (slot.hasStack() && predicate.test(slot.getStack())) {
                quickMove(handler, id);
                return true;
            }
        }
        return false;
    }

    static boolean takeUpTo(ScreenHandler handler, Predicate<ItemStack> predicate, int need) {
        if (need <= 0) return false;
        int slots = containerSlots(handler);
        for (int id = 0; id < slots; id++) {
            Slot slot = handler.getSlot(id);
            if (!slot.hasStack() || !predicate.test(slot.getStack())) continue;
            if (slot.getStack().getCount() <= need) {
                quickMove(handler, id);
                return true;
            }
            int empty = -1;
            for (int j = slots; j < handler.slots.size(); j++) {
                if (!handler.getSlot(j).hasStack()) {
                    empty = j;
                    break;
                }
            }
            if (empty < 0) return false;
            click(handler, id, 0, SlotActionType.PICKUP);
            for (int k = 0; k < need; k++) click(handler, empty, 1, SlotActionType.PICKUP);
            click(handler, id, 0, SlotActionType.PICKUP);
            return true;
        }
        return false;
    }

    static int findSlot(ClientPlayerEntity player, Predicate<ItemStack> predicate, int from, int to) {
        for (int i = from; i < to; i++) {
            if (predicate.test(player.getInventory().getStack(i))) return i;
        }
        return -1;
    }

    private static void click(ScreenHandler handler, int slotId, int button, SlotActionType type) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.interactionManager != null && mc.player != null) {
            mc.interactionManager.clickSlot(handler.syncId, slotId, button, type, mc.player);
        }
    }

    static boolean putFirst(ScreenHandler handler, Predicate<ItemStack> predicate) {
        for (int id = containerSlots(handler); id < handler.slots.size(); id++) {
            Slot slot = handler.getSlot(id);
            if (slot.hasStack() && predicate.test(slot.getStack())) {
                quickMove(handler, id);
                return true;
            }
        }
        return false;
    }

    private static void quickMove(ScreenHandler handler, int slotId) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.interactionManager != null && mc.player != null) {
            mc.interactionManager.clickSlot(handler.syncId, slotId, 0, SlotActionType.QUICK_MOVE, mc.player);
        }
    }

    private static int count(ClientPlayerEntity player, Predicate<ItemStack> predicate) {
        int count = 0;
        for (int i = 0; i < PLAYER_SLOTS; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (predicate.test(stack)) count += stack.getCount();
        }
        return count;
    }

    private static boolean potionWith(ItemStack stack, RegistryEntry<StatusEffect> wanted, boolean drinkableOnly) {
        if (stack == null || stack.isEmpty()) return false;
        boolean potion = stack.isOf(Items.POTION);
        if (drinkableOnly ? !potion : !(potion || stack.isOf(Items.SPLASH_POTION) || stack.isOf(Items.LINGERING_POTION))) {
            return false;
        }
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        for (StatusEffectInstance effect : contents.getEffects()) {
            if (effect.getEffectType().equals(wanted)) return true;
        }
        return false;
    }
}
