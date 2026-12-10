package dev.wtfpolar.module.impl.movement;

import dev.wtfpolar.manager.event_impl.EventKey;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.InputEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.events.orbit.EventPriority;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.PiercingWeaponComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.function.Predicate;
import java.util.stream.IntStream;

@ModuleInfo(
        name = "SpearBoost",
        desc = "Бусты копьем с Lunge: быстрые удары с автопрыжком.",
        category = Category.MOVEMENT
)
public class SpearBoost extends Module {

    private static final int HOTBAR_LIMIT = 30;
    private static final int CYCLE_LENGTH = 2;

    private final BooleanSetting autoJump = new BooleanSetting(this, "auto-jump", true);
    private final BindSetting boostKey = new BindSetting(this, "boost-key");

    private boolean jumpRequest;
    private boolean keyHeld;

    private boolean latched;
    private boolean swapped;
    private boolean charging;
    private int cycle;
    private int releaseTicks;

    private int savedSlot = -1;
    private boolean slotChanged;
    private boolean restorePending;

    private static final Predicate<ItemStack> SPEAR = stack ->
            stack.get(DataComponentTypes.PIERCING_WEAPON) != null && enchantLevel(stack, Enchantments.LUNGE) > 0;

    @Override
    protected void onEnable() {
        jumpRequest = false;
        keyHeld = false;
        latched = false;
        charging = false;
        cycle = 0;
        releaseTicks = 0;
        swapped = false;
        slotChanged = false;
        restorePending = false;
        restoreSlot();
    }

    @Override
    protected void onDisable() {
        slotChanged = false;
        restorePending = false;
        swapped = false;
        restoreSlot();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (keyHeld && !isDown(boostKey.get())) {
            keyHeld = false;
        }

        boolean active = keyHeld || latched || cycle != 0;
        if (!active || !canBoost()) {
            restore();
            charging = false;
            latched = false;
            cycle = 0;
            releaseTicks = 0;
            return;
        }

        if (latched && !keyHeld) {
            releaseTicks++;
            if (releaseTicks > HOTBAR_LIMIT) {
                latched = false;
            }
        } else {
            releaseTicks = 0;
        }

        if (!charging) {
            if (canBoost() && chargeReady()) {
                fire();
                return;
            }
            charging = true;
        }

        if (cycle == 0) {
            prepare();
        } else if (canBoost()) {
            fire();
        }
        cycle = (cycle + 1) % CYCLE_LENGTH;
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (!jumpRequest && !keyHeld) {
            return;
        }
        if (autoJump.isValue() && hasSpear()) {
            event.setJumping(true);
        }
        jumpRequest = false;
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (event.getKey() == boostKey.get()) {
            keyHeld = true;
            latched = true;
        }
    }

    private boolean hasSpear() {
        return mc.player != null && findSpearSlot() != -1;
    }

    private boolean canBoost() {
        return hasSpear() && mc.player.canSprintAsVehicle();
    }

    private boolean chargeReady() {
        int slot = findSpearSlot();
        if (slot == -1) {
            return false;
        }
        return !mc.player.isBelowMinimumAttackCharge(mc.player.getInventory().getStack(slot), 0);
    }

    private void fire() {
        int slot = findSpearSlot();
        if (slot == -1) {
            return;
        }
        ItemStack stack = mc.player.getInventory().getStack(slot);
        PiercingWeaponComponent component = stack.get(DataComponentTypes.PIERCING_WEAPON);
        if (component == null) {
            return;
        }
        if (autoJump.isValue()) {
            jumpRequest = true;
        }
        select(slot);
        swapped = true;
        mc.interactionManager.attackWithPiercingWeapon(component);
        mc.player.swingHand(Hand.MAIN_HAND);
        charging = true;
        cycle = 0;
        releaseTicks = 0;
    }

    private void prepare() {
        int slot = bestSlot(findSpearSlot());
        if (slot != -1) {
            select(slot);
            swapped = true;
        }
    }

    private void restore() {
        if (!swapped) {
            return;
        }
        swapped = false;
        if (savedSlot != -1) {
            restorePending = true;
        }
    }

    private int findSpearSlot() {
        PlayerInventory inventory = mc.player.getInventory();
        for (int slot = 0; slot < PlayerInventory.getHotbarSize(); slot++) {
            if (SPEAR.test(inventory.getStack(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private int bestSlot(int exclude) {
        int current = mc.player.getInventory().getSelectedSlot();
        return IntStream.range(0, PlayerInventory.getHotbarSize())
                .filter(slot -> slot != exclude)
                .boxed()
                .max(Comparator.<Integer>comparingInt(slot -> -hotbarDistance(slot, current))
                        .thenComparingDouble(slot -> mainhandSpeed(mc.player.getInventory().getStack(slot))))
                .orElse(-1);
    }

    private int hotbarDistance(int slot, int other) {
        int delta = Math.abs(slot - other);
        return Math.min(delta, PlayerInventory.getHotbarSize() - delta);
    }

    private double mainhandSpeed(ItemStack stack) {
        return stack.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT)
                .modifiers()
                .stream()
                .filter(entry -> entry.attribute() == EntityAttributes.ATTACK_SPEED)
                .filter(entry -> entry.slot().matches(EquipmentSlot.MAINHAND))
                .filter(entry -> entry.modifier().operation() == EntityAttributeModifier.Operation.ADD_VALUE)
                .mapToDouble(entry -> entry.modifier().value())
                .sum();
    }

    private void select(int slot) {
        PlayerInventory inventory = mc.player.getInventory();
        if (savedSlot == -1) {
            savedSlot = inventory.getSelectedSlot();
        }
        inventory.setSelectedSlot(slot);
        mc.interactionManager.syncSelectedSlot();
        slotChanged = true;
    }

    private void restoreSlot() {
        if (savedSlot == -1 || mc.player == null) {
            savedSlot = -1;
            return;
        }
        mc.player.getInventory().setSelectedSlot(savedSlot);
        mc.interactionManager.syncSelectedSlot();
        savedSlot = -1;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwapFlush(EventTick event) {
        if (slotChanged) {
            slotChanged = false;
            return;
        }
        if (!restorePending) {
            return;
        }
        restorePending = false;
        restoreSlot();
    }

    private static int enchantLevel(ItemStack stack, RegistryKey<Enchantment> key) {
        ItemEnchantmentsComponent enchantments = stack.getEnchantments();
        for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<RegistryEntry<Enchantment>> entry
                : enchantments.getEnchantmentEntries()) {
            if (entry.getKey().matchesKey(key)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    private boolean isDown(int key) {
        if (key <= 0) {
            return false;
        }
        long handle = mc.getWindow().getHandle();
        if (key >= 1000) {
            return GLFW.glfwGetMouseButton(handle, key - 1000) == GLFW.GLFW_PRESS;
        }
        return GLFW.glfwGetKey(handle, key) == GLFW.GLFW_PRESS;
    }
}
