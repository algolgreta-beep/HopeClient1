package dev.wtfpolar.module.impl.player;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;

@ModuleInfo(name = "Auto Eat", desc = "Ест при низком голоде и возвращает прежний слот", category = Category.PLAYER)
public final class AutoEat extends Module {
    private final SliderSetting hunger = new SliderSetting(this, "Есть при голоде", 14, 4, 18, 1);
    private int foodSlot = -1;
    private int previousSlot = -1;
    private boolean swapped;
    private boolean startedUsing;
    private int ticks;

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null || mc.interactionManager == null || mc.world == null) {
            clear();
            return;
        }
        if (foodSlot >= 0) {
            continueEating();
            return;
        }
        if (mc.currentScreen != null || mc.player.isUsingItem()
                || mc.options.useKey.isPressed() || mc.options.attackKey.isPressed()
                || mc.player.getHungerManager().getFoodLevel() > hunger.getValue()) return;

        int candidate = findFood();
        if (candidate < 0) return;
        previousSlot = mc.player.getInventory().getSelectedSlot();
        foodSlot = candidate;
        swapped = candidate >= 9;
        startedUsing = false;
        ticks = 0;
        if (swapped) {
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, candidate,
                    previousSlot, SlotActionType.SWAP, mc.player);
            mc.player.getInventory().setSelectedSlot(previousSlot);
        } else {
            mc.player.getInventory().setSelectedSlot(candidate);
        }
        mc.interactionManager.syncSelectedSlot();
    }

    private void continueEating() {
        if (mc.currentScreen != null || mc.player.getInventory().getSelectedSlot() != (swapped ? previousSlot : foodSlot)
                || mc.options.attackKey.isPressed()) {
            finish();
            return;
        }
        ticks++;
        mc.options.useKey.setPressed(true);
        if (mc.player.isUsingItem()) {
            startedUsing = true;
        } else if (startedUsing || ticks > 65) {
            finish();
        } else if (ticks == 1 || ticks % 5 == 0) {
            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        }
    }

    private int findFood() {
        int bestSlot = -1;
        int bestNutrition = -1;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isEmpty() || !stack.contains(DataComponentTypes.FOOD)
                    || stack.contains(DataComponentTypes.CUSTOM_NAME)
                    || stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)
                    || stack.isOf(Items.CHORUS_FRUIT) || stack.isOf(Items.PUFFERFISH)
                    || stack.isOf(Items.ROTTEN_FLESH) || stack.isOf(Items.SPIDER_EYE)
                    || stack.isOf(Items.POISONOUS_POTATO) || stack.isOf(Items.SUSPICIOUS_STEW)) continue;
            var food = stack.get(DataComponentTypes.FOOD);
            if (food != null && food.nutrition() > bestNutrition) {
                bestNutrition = food.nutrition();
                bestSlot = slot;
            }
        }
        return bestSlot;
    }

    private void finish() {
        mc.options.useKey.setPressed(false);
        if (mc.player != null) {
            if (mc.player.isUsingItem() && mc.interactionManager != null) {
                mc.interactionManager.stopUsingItem(mc.player);
            }
            if (swapped && mc.interactionManager != null) {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, foodSlot,
                        previousSlot, SlotActionType.SWAP, mc.player);
            }
            if (previousSlot >= 0) mc.player.getInventory().setSelectedSlot(previousSlot);
            if (mc.interactionManager != null) mc.interactionManager.syncSelectedSlot();
        }
        clear();
    }

    private void clear() {
        foodSlot = -1;
        previousSlot = -1;
        swapped = false;
        startedUsing = false;
        ticks = 0;
    }

    @Override
    protected void onDisable() {
        if (foodSlot >= 0) finish();
    }
}
