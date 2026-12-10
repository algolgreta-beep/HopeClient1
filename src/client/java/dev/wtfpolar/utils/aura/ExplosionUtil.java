package dev.wtfpolar.utils.aura;

import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BucketItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.utils.annotation.IMinecraft;

import static net.minecraft.item.Items.GLOWSTONE;

public final class ExplosionUtil implements IMinecraft {
    private ExplosionUtil() {
    }

    public static int hotbarSlot(Item item) {
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) {
                return i;
            }
        }
        return -1;
    }

    public static int inventorySlot(Item item) {
        for (int i = 9; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) {
                return i;
            }
        }
        return -1;
    }

    public static boolean has(Item item) {
        return hotbarSlot(item) >= 0 || inventorySlot(item) >= 0;
    }

    public static boolean place(BlockHitResult hit, Item item, boolean restore) {
        int previous = mc.player.getInventory().getSelectedSlot();
        int hotbar = hotbarSlot(item);
        if (hotbar >= 0) {
            boolean swapped = hotbar != previous;
            if (swapped) {
                select(hotbar);
            }
            boolean result = interact(hit, Hand.MAIN_HAND);
            if (swapped && restore) {
                select(previous);
            }
            return result;
        }
        int slot = inventorySlot(item);
        if (slot < 0) {
            return false;
        }
        swap(slot, previous);
        boolean result = interact(hit, Hand.MAIN_HAND);
        if (restore) {
            swap(slot, previous);
        }
        return result;
    }

    public static boolean useOn(BlockPos pos, Item item, boolean throughWalls, boolean restore) {
        BlockHitResult hit = AuraActionUtil.blockHit(pos, throughWalls);
        return hit != null && place(hit, item, restore);
    }

    public static boolean detonate(BlockPos pos, boolean throughWalls, boolean restore) {
        BlockHitResult hit = AuraActionUtil.blockHit(pos, throughWalls);
        if (hit == null) {
            return false;
        }
        int previous = mc.player.getInventory().getSelectedSlot();
        int hotbar = detonateHotbar(previous);
        if (hotbar >= 0) {
            boolean swapped = hotbar != previous;
            if (swapped) {
                select(hotbar);
            }
            boolean result = interact(hit, Hand.MAIN_HAND);
            if (swapped && restore) {
                select(previous);
            }
            return result;
        }
        int slot = detonateInventory();
        if (slot >= 0) {
            swap(slot, previous);
            boolean result = interact(hit, Hand.MAIN_HAND);
            if (restore) {
                swap(slot, previous);
            }
            return result;
        }
        return suitable(mc.player.getOffHandStack()) && interact(hit, Hand.OFF_HAND);
    }

    public static float damage(Vec3d center, LivingEntity entity, double radius, double power) {
        double distance = Math.sqrt(AuraActionUtil.squaredDistance(entity.getBoundingBox(), center));
        if (distance >= radius) {
            return 0.0F;
        }
        return (float) ((1.0D - distance / radius) * power);
    }

    public static float selfDamage(Vec3d center, double radius, double power) {
        float raw = damage(center, mc.player, radius, power);
        float armor = Math.min(0.8F, mc.player.getArmor() * 0.04F);
        return raw * (1.0F - armor);
    }

    public static boolean lethal(Vec3d center, double radius, double power) {
        return selfDamage(center, radius, power) >= mc.player.getHealth() + mc.player.getAbsorptionAmount();
    }

    public static int charges(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        if (!state.contains(RespawnAnchorBlock.CHARGES)) {
            return 0;
        }
        return state.get(RespawnAnchorBlock.CHARGES);
    }

    private static boolean interact(BlockHitResult hit, Hand hand) {
        ActionResult result = mc.interactionManager.interactBlock(mc.player, hand, hit);
        if (result.isAccepted()) {
            mc.player.swingHand(hand);
            return true;
        }
        return false;
    }

    private static void select(int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
        mc.interactionManager.syncSelectedSlot();
    }

    private static void swap(int inventorySlot, int hotbarSlot) {
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, inventorySlot, hotbarSlot,
                SlotActionType.SWAP, mc.player);
    }

    private static int detonateHotbar(int selected) {
        if (empty(mc.player.getInventory().getStack(selected))) {
            return selected;
        }
        for (int i = 0; i < 9; i++) {
            if (empty(mc.player.getInventory().getStack(i))) {
                return i;
            }
        }
        for (int i = 0; i < 9; i++) {
            if (usable(mc.player.getInventory().getStack(i))) {
                return i;
            }
        }
        return -1;
    }

    private static int detonateInventory() {
        for (int i = 9; i < 36; i++) {
            if (empty(mc.player.getInventory().getStack(i))) {
                return i;
            }
        }
        for (int i = 9; i < 36; i++) {
            if (usable(mc.player.getInventory().getStack(i))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean empty(ItemStack stack) {
        return stack.isEmpty();
    }

    private static boolean usable(ItemStack stack) {
        if (stack.isOf(GLOWSTONE)) {
            return false;
        }
        return !(stack.getItem() instanceof BlockItem) && !(stack.getItem() instanceof BucketItem);
    }

    private static boolean suitable(ItemStack stack) {
        return empty(stack) || usable(stack);
    }
}