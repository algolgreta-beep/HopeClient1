package dev.wtfpolar.module.impl.player;

import net.minecraft.block.FallingBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.RaycastContext;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.MotionEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;

@ModuleInfo(name = "AutoPenis", desc = "Build a five-block sculpture on the selected surface", category = Category.PLAYER)
public final class AutoPenis extends Module {
    private final SliderSetting cps = new SliderSetting(this, "CPS", 30, 1, 30, 1);
    private BlockPos[] plan;
    private int index;
    private int slot = -1;
    private long lastTick;
    private long lastProgress;
    private double credit;
    private BlockHitResult aimedHit;
    private boolean aimedBeforeMovement;
    private int originalSlot;
    private net.minecraft.client.world.ClientWorld world;

    @Override
    public void onEnable() {
        plan = null;
        index = 0;
        slot = -1;
        world = mc.world;
        lastTick = lastProgress = System.nanoTime();
        credit = 1;
        aimedHit = null;
        aimedBeforeMovement = false;
        originalSlot = mc.player == null ? -1 : mc.player.getInventory().getSelectedSlot();
    }

    @Override
    public void onDisable() {
        if (mc.player != null && originalSlot >= 0 && slot >= 0
                && mc.player.getInventory().getSelectedSlot() == slot) {
            mc.player.getInventory().setSelectedSlot(originalSlot);
        }
        plan = null;
        world = null;
        credit = 0;
        aimedHit = null;
        aimedBeforeMovement = false;
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        aimedBeforeMovement = false;
        if (plan == null || index >= plan.length || mc.player == null || mc.world != world
                || mc.currentScreen != null || mc.player.isUsingItem()) return;
        aimedHit = placement(plan[index]);
        if (aimedHit == null) return;
        Vec3d delta = aimedHit.getPos().subtract(mc.player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z)));
        mc.player.setYaw(mc.player.getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(yaw - mc.player.getYaw()), -90, 90));
        mc.player.setPitch(mc.player.getPitch() + MathHelper.clamp(pitch - mc.player.getPitch(), -90, 90));
        event.setYaw(mc.player.getYaw());
        event.setPitch(mc.player.getPitch());
        aimedBeforeMovement = true;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null || mc.world == null || mc.world != world || mc.interactionManager == null
                || !mc.player.isAlive() || mc.player.isSpectator() || mc.currentScreen != null
                || mc.player.isUsingItem()) {
            setEnabled(false, false);
            return;
        }
        if (plan == null && !prepare()) {
            setEnabled(false, false);
            return;
        }
        long now = System.nanoTime();
        credit = Math.min(1, credit + (now - lastTick) / 1_000_000_000.0 * cps.getValue());
        lastTick = now;
        if (index < plan.length && credit >= 1 && aimedBeforeMovement && aimedHit != null) {
            BlockPos target = plan[index];
            if (!mc.world.getBlockState(target).isReplaceable()
                    || !usable(mc.player.getInventory().getStack(slot))) {
                setEnabled(false, false);
                return;
            }
            Vec3d eye = mc.player.getEyePos();
            BlockHitResult hit = mc.world.raycast(new RaycastContext(eye,
                    eye.add(mc.player.getRotationVec(1).multiply(mc.player.getBlockInteractionRange())),
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
            boolean aligned = hit.getType() == HitResult.Type.BLOCK
                    && hit.getBlockPos().equals(aimedHit.getBlockPos()) && hit.getSide() == aimedHit.getSide()
                    && hit.getBlockPos().offset(hit.getSide()).equals(target);
            if (aligned) {
                mc.player.getInventory().setSelectedSlot(slot);
                credit -= 1;
                if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) {
                    mc.player.swingHand(Hand.MAIN_HAND);
                    index++;
                    lastProgress = now;
                }
                aimedBeforeMovement = false;
                aimedHit = null;
            }
        }
        if (index == plan.length) {
            setEnabled(false, false);
        } else if (now - lastProgress > 3_000_000_000L) {
            mc.player.sendMessage(Text.literal("AutoPenis: no reachable placement face. Move closer or stand higher."), true);
            setEnabled(false, false);
        }
    }

    private boolean prepare() {
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || hit.getSide() != Direction.UP) return false;
        BlockPos center = hit.getBlockPos().up();
        Direction facing = mc.player.getHorizontalFacing();
        Direction across = facing == Direction.NORTH || facing == Direction.SOUTH ? Direction.EAST : Direction.SOUTH;
        plan = new BlockPos[]{center, center.offset(across), center.offset(across.getOpposite()), center.up(), center.up(2)};
        for (BlockPos target : plan) {
            if (!mc.world.isInBuildLimit(target) || !mc.world.getBlockState(target).isReplaceable()
                    || new Box(target).intersects(mc.player.getBoundingBox())) return false;
        }
        int selected = mc.player.getInventory().getSelectedSlot();
        if (usable(mc.player.getInventory().getStack(selected))
                && mc.player.getInventory().getStack(selected).getCount() >= plan.length) slot = selected;
        else for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (usable(stack) && stack.getCount() >= plan.length) { slot = i; break; }
        }
        return slot >= 0;
    }

    private boolean usable(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem item
                && !(item.getBlock() instanceof FallingBlock)
                && item.getBlock().getDefaultState().isFullCube(mc.world, BlockPos.ORIGIN)
                && !item.getBlock().getDefaultState().hasBlockEntity();
    }

    private BlockHitResult placement(BlockPos target) {
        if (new Box(target).intersects(mc.player.getBoundingBox())) return null;
        Vec3d eye = mc.player.getEyePos();
        double reach = mc.player.getBlockInteractionRange();
        for (Direction offset : Direction.values()) {
            BlockPos support = target.offset(offset);
            var state = mc.world.getBlockState(support);
            if (!state.isFullCube(mc.world, support) || state.hasBlockEntity()) continue;
            Direction face = offset.getOpposite();
            for (double height : new double[]{0.5, 0.9, 0.1}) {
                Vec3d point = Vec3d.ofCenter(support).add(face.getOffsetX() * 0.5,
                        face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
                if (face.getAxis().isHorizontal()) point = new Vec3d(point.x, support.getY() + height, point.z);
                if (eye.squaredDistanceTo(point) > reach * reach) continue;
                Vec3d end = point.add(Vec3d.ofCenter(support).subtract(point).normalize().multiply(0.001));
                BlockHitResult ray = mc.world.raycast(new RaycastContext(eye, end,
                        RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
                if (ray.getType() == HitResult.Type.BLOCK && ray.getBlockPos().equals(support)
                        && ray.getSide() == face) return ray;
            }
        }
        return null;
    }
}
