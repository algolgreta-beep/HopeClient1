package dev.wtfpolar.module.impl.player;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.BlockItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;

import java.util.HashSet;
import java.util.Set;

@ModuleInfo(
        name = "OpenWalls",
        desc = "Открывает сундуки и другие блоки с интерфейсом через стены",
        category = Category.PLAYER
)
public final class OpenWalls extends Module {
    private final SliderSetting distance = new SliderSetting(this, "Дистанция", 4.8F, 1.0F, 6.0F, 0.1F);
    private final SliderSetting delay = new SliderSetting(this, "Задержка", 200, 50, 1000, 10);
    private final BooleanSetting swing = new BooleanSetting(this, "Анимация руки", true);

    private long lastInteract;

    public boolean isBypassing() {
        return isEnabled() && mc.player != null && mc.world != null
                && mc.currentScreen == null
                && mc.options.useKey.isPressed()
                && !mc.player.isSneaking()
                && !(mc.player.getMainHandStack().getItem() instanceof BlockItem);
    }

    private BlockPos findTarget() {
        if (mc.player == null || mc.world == null) return null;
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = mc.player.getRotationVec(1.0F);
        Set<BlockPos> visited = new HashSet<>();
        for (double step = 0.1; step <= distance.getValue(); step += 0.1) {
            BlockPos pos = BlockPos.ofFloored(eye.add(look.multiply(step)));
            if (!visited.add(pos)) continue;
            BlockEntity blockEntity = mc.world.getBlockEntity(pos);
            if (blockEntity instanceof Inventory) return pos;
        }
        return null;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (!isBypassing() || mc.interactionManager == null) return;
        BlockPos target = findTarget();
        if (target == null || System.currentTimeMillis() - lastInteract < delay.getValue()) return;
        Vec3d eye = mc.player.getEyePos();

        Vec3d center = new Vec3d(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
        Direction face = Direction.getFacing(eye.x - center.x, eye.y - center.y, eye.z - center.z);
        Vec3d hitPos = center.add(
                face.getOffsetX() * 0.5,
                face.getOffsetY() * 0.5,
                face.getOffsetZ() * 0.5
        );
        BlockHitResult hit = new BlockHitResult(hitPos, face, target, false);
        if (swing.getValue()) mc.player.swingHand(Hand.MAIN_HAND);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        lastInteract = System.currentTimeMillis();
    }
}
