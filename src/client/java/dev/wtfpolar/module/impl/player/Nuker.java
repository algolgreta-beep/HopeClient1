package dev.wtfpolar.module.impl.player;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import dev.wtfpolar.manager.event_impl.EventMoveInput;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.rotation.FreeLookUtil;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.math.ChatUtils;
import dev.wtfpolar.utils.math.MathUtil;
import dev.wtfpolar.utils.math.ServerUtil;
import dev.wtfpolar.utils.player.MoveUtil;
import dev.wtfpolar.utils.render.RenderUtils3D;
import java.util.HashSet;
import java.util.Set;

@ModuleInfo(name = "Nuker", desc = "Автоматически разрушает блоки в радиусе досягаемости", category = Category.OTHER)
public class Nuker extends Module {

    private final ModeSetting mode = new ModeSetting(this, "Режим копания территории", "Шахта Фт-сп", "Общий");
    private final SliderSetting range = new SliderSetting(this, "Дистанция копания", 4.0f, 1.0f, 6.0f, 0.5f);
    private final SliderSetting speed = new SliderSetting(this, "Скорость копания", 1.0f, 1.0f, 5.0f, 1.0f);
    private final SliderSetting smoothing = new SliderSetting(this, "Плавность", 0.35f, 0.1f, 0.9f, 0.05f);
    private final BooleanSetting noDigBelow = new BooleanSetting(this, "Не копать под себя", true);

    private static final Set<Block> MINE_FILL = new HashSet<>();

    static {
        MINE_FILL.add(Blocks.DIAMOND_ORE);
        MINE_FILL.add(Blocks.DEEPSLATE_DIAMOND_ORE);
        MINE_FILL.add(Blocks.REDSTONE_ORE);
        MINE_FILL.add(Blocks.DEEPSLATE_REDSTONE_ORE);
        MINE_FILL.add(Blocks.IRON_ORE);
        MINE_FILL.add(Blocks.DEEPSLATE_IRON_ORE);
        MINE_FILL.add(Blocks.LAPIS_ORE);
        MINE_FILL.add(Blocks.DEEPSLATE_LAPIS_ORE);
        MINE_FILL.add(Blocks.GOLD_ORE);
        MINE_FILL.add(Blocks.DEEPSLATE_GOLD_ORE);
        MINE_FILL.add(Blocks.ANCIENT_DEBRIS);
        MINE_FILL.add(Blocks.COAL_ORE);
        MINE_FILL.add(Blocks.DEEPSLATE_COAL_ORE);
        MINE_FILL.add(Blocks.AIR);
        MINE_FILL.add(Blocks.STONE);
        MINE_FILL.add(Blocks.GRANITE);
        MINE_FILL.add(Blocks.COBBLESTONE);
    }

    private BlockPos targetPos;
    private Direction targetFace;
    private Box mineArea;
    private float smoothYaw;
    private float smoothPitch;
    private boolean smoothRotation;
    private int breakCooldown;

    @Override
    public void onEnable() {
        super.onEnable();
        targetPos = null;
        mineArea = null;
        smoothRotation = false;
        breakCooldown = 0;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        targetPos = null;
        mineArea = null;
        smoothRotation = false;
        breakCooldown = 0;
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        BlockPos previousTarget = targetPos;
        targetPos = null;

        ItemStack tool = mc.player.getMainHandStack();
        if (tool.isDamageable() && tool.getMaxDamage() - tool.getDamage() < 50) {
            ChatUtils.addChatMessage("Работа прекращена во избежание поломки кирки.");
            setEnabled(false);
            return;
        }

        if (mode.is("Шахта Фт-сп") && ServerUtil.isFunTime()) {
            detectMineArea();
        }

        boolean pickaxe = Registries.ITEM.getId(tool.getItem()).getPath().contains("pickaxe");
        int minY = noDigBelow.getValue()
                ? mc.player.getBlockY() + ((pickaxe && tooltipHas(tool, "Бульдозер")) ? 1 : 0)
                : Integer.MIN_VALUE;

        float reach = range.getValue();
        Box scan = mc.player.getBoundingBox().expand(reach + 1.0f);
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = mc.player.getRotationVec(1.0f);

        double bestScore = Double.MAX_VALUE;
        Direction face = null;

        BlockPos from = BlockPos.ofFloored(scan.minX, scan.minY, scan.minZ);
        BlockPos to = BlockPos.ofFloored(scan.maxX, scan.maxY, scan.maxZ);
        for (BlockPos pos : BlockPos.iterate(from, to)) {
            if (pos.getY() < minY) continue;
            if (!isCandidate(pos, pickaxe)) continue;

            Vec3d center = Vec3d.ofCenter(pos);
            Vec3d diff = center.subtract(eye);
            double along = diff.dotProduct(look);
            Vec3d hit = along > 0.0 ? new Box(pos).raycast(eye, center).orElse(null) : null;
            if (hit == null) continue;
            if (eye.squaredDistanceTo(hit) > (double) reach * reach) continue;
            if (!isVisible(eye, pos)) continue;

            double score = diff.subtract(look.multiply(along)).lengthSquared();
            if (score < bestScore) {
                bestScore = score;
                targetPos = pos.toImmutable();
                face = Direction.getFacing(hit.x - center.x, hit.y - center.y, hit.z - center.z);
            }
        }

        if (previousTarget != null && isCandidate(previousTarget, pickaxe)
                && isVisible(eye, previousTarget)
                && eye.squaredDistanceTo(Vec3d.ofCenter(previousTarget)) <= (double) reach * reach) {
            targetPos = previousTarget;
            targetFace = targetFace == null ? Direction.UP : targetFace;
        }
        if (targetPos == null) {
            return;
        }
        if (targetFace == null || !targetPos.equals(previousTarget)) targetFace = face == null ? Direction.UP : face;

        Rotation base = rotationTo(eye, Vec3d.ofCenter(targetPos));
        float desiredYaw = MathHelper.wrapDegrees(base.getYaw() + MathUtil.random(-1.0f, 1.0f));
        float desiredPitch = MathHelper.clamp(base.getPitch() + MathUtil.random(-1.0f, 1.0f), -90.0f, 90.0f);
        if (!smoothRotation) {
            smoothYaw = mc.player.getYaw();
            smoothPitch = mc.player.getPitch();
            smoothRotation = true;
        }
        float factor = MathHelper.clamp(smoothing.getValue(), 0.1f, 0.9f);
        smoothYaw = MathHelper.lerp(factor, smoothYaw, desiredYaw);
        smoothPitch = MathHelper.lerp(factor, smoothPitch, desiredPitch);

        RotationProcess.update(new Rotation(smoothYaw, smoothPitch), 45.0f, 35.0f, 45.0f, 35.0f, 2, 5, false);

        if (new Rotation(mc.player).getDelta(new Rotation(smoothYaw, smoothPitch)) <= 14.0) {
            if (breakCooldown > 0) breakCooldown--;
            if (breakCooldown == 0) {
                int pulses = Math.max(1, Math.round(speed.getValue() * 0.5f));
                for (int i = 0; i < pulses; i++) {
                mc.interactionManager.updateBlockBreakingProgress(targetPos, targetFace);
                }
                breakCooldown = 1;
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        }
    }

    @EventHandler
    public void onInput(EventMoveInput event) {
        if (targetPos != null && mc.player != null) {
            MoveUtil.fixMovement(event, mc.player.getYaw(), FreeLookUtil.freeYaw);
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D e) {
        if (targetPos == null || mc.player == null || mc.world == null) return;
        double x0 = targetPos.getX(), y0 = targetPos.getY(), z0 = targetPos.getZ();
        double x1 = x0 + 1, y1 = y0 + 1, z1 = z0 + 1;
        Vec3d v000 = new Vec3d(x0, y0, z0), v100 = new Vec3d(x1, y0, z0);
        Vec3d v101 = new Vec3d(x1, y0, z1), v001 = new Vec3d(x0, y0, z1);
        Vec3d v010 = new Vec3d(x0, y1, z0), v110 = new Vec3d(x1, y1, z0);
        Vec3d v111 = new Vec3d(x1, y1, z1), v011 = new Vec3d(x0, y1, z1);
        int c = 0xFFFF0000;
        RenderUtils3D.drawLineNoDepth(v000, v100, c, 1f);
        RenderUtils3D.drawLineNoDepth(v100, v101, c, 1f);
        RenderUtils3D.drawLineNoDepth(v101, v001, c, 1f);
        RenderUtils3D.drawLineNoDepth(v001, v000, c, 1f);
        RenderUtils3D.drawLineNoDepth(v010, v110, c, 1f);
        RenderUtils3D.drawLineNoDepth(v110, v111, c, 1f);
        RenderUtils3D.drawLineNoDepth(v111, v011, c, 1f);
        RenderUtils3D.drawLineNoDepth(v011, v010, c, 1f);
        RenderUtils3D.drawLineNoDepth(v000, v010, c, 1f);
        RenderUtils3D.drawLineNoDepth(v100, v110, c, 1f);
        RenderUtils3D.drawLineNoDepth(v101, v111, c, 1f);
        RenderUtils3D.drawLineNoDepth(v001, v011, c, 1f);
    }

    private boolean isCandidate(BlockPos pos, boolean pickaxe) {
        BlockState state = mc.world.getBlockState(pos);
        if (state.isAir()) return false;
        if (!mode.is("Шахта Фт-сп")) return true;
        if (!pickaxe || mineArea == null) return false;
        if (!mineArea.contains(Vec3d.ofCenter(pos))) return false;
        return state.calcBlockBreakingDelta(mc.player, mc.world, pos) >= 1.0f;
    }

    private boolean isVisible(Vec3d eye, BlockPos pos) {
        Box box = new Box(pos).contract(0.05000000385685581);
        for (int i = -1; i < 8; i++) {
            Vec3d point = i < 0 ? box.getCenter() : new Vec3d(
                    (i & 1) == 0 ? box.minX : box.maxX,
                    (i & 2) == 0 ? box.minY : box.maxY,
                    (i & 4) == 0 ? box.minZ : box.maxZ);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, point,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) return true;
        }
        return false;
    }

    private void detectMineArea() {
        if (mc.world == null || mc.player == null) return;
        for (ArmorStandEntity stand : mc.world.getEntitiesByClass(ArmorStandEntity.class,
                mc.player.getBoundingBox().expand(256.0), e -> true)) {
            if (!stand.getName().getString().contains("Авто-Шахта")) continue;

            if (mineArea == null || mineArea.getAverageSideLength() <= 15.0) {
                int scanY = (int) Math.floor(stand.getY()) - 2;
                int startX = (int) Math.floor(stand.getX());
                int startZ = (int) Math.floor(stand.getZ());
                int minX = startX, maxX = startX, minZ = startZ, maxZ = startZ;

                int guard = 0;
                while (guard++ < 200 && MINE_FILL.contains(mc.world.getBlockState(new BlockPos(minX - 2, scanY, startZ)).getBlock())) minX--;
                guard = 0;
                while (guard++ < 200 && MINE_FILL.contains(mc.world.getBlockState(new BlockPos(maxX + 2, scanY, startZ)).getBlock())) maxX++;
                guard = 0;
                while (guard++ < 200 && MINE_FILL.contains(mc.world.getBlockState(new BlockPos(startX, scanY, minZ - 1)).getBlock())) minZ--;
                guard = 0;
                while (guard++ < 200 && MINE_FILL.contains(mc.world.getBlockState(new BlockPos(startX, scanY, maxZ + 1)).getBlock())) maxZ++;

                mineArea = new Box(minX, scanY + 1, minZ, maxX + 1, scanY - 8, maxZ + 1);
            }
            return;
        }
        mineArea = null;
    }

    private boolean tooltipHas(ItemStack stack, String needle) {
        return stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC)
                .stream().anyMatch(line -> line.getString().contains(needle));
    }

    public ModeSetting modeSetting() { return mode; }
    public SliderSetting rangeSetting() { return range; }

    private Rotation rotationTo(Vec3d eye, Vec3d point) {
        Vec3d diff = point.subtract(eye);
        double dist = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
        float yaw = (float) Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0f;
        float pitch = (float) (-Math.toDegrees(Math.atan2(diff.y, dist)));
        return new Rotation(MathHelper.wrapDegrees(yaw), MathHelper.clamp(pitch, -90.0f, 90.0f));
    }
}
