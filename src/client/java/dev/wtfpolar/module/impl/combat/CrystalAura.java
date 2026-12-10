package dev.wtfpolar.module.impl.combat;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.Client;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.aura.AuraActionUtil;
import dev.wtfpolar.utils.aura.AuraUtil;
import dev.wtfpolar.utils.aura.ExplosionUtil;
import dev.wtfpolar.utils.aura.StopWatch;

@ModuleInfo(
        name = "CrystalAura",
        desc = "Ставит энд-кристаллы на обсидиан и подрывает их",
        category = Category.COMBAT
)
public class CrystalAura extends Module {

    public final ModeSetting targetMode = new ModeSetting(this, "Кого бить", "Игроки", "Все");
    public final SliderSetting targetRange = new SliderSetting(this, "Дистанция цели", 8.0F, 3.0F, 16.0F, 0.5F);
    public final SliderSetting placeRange = new SliderSetting(this, "Дистанция установки", 4.5F, 1.5F, 6.0F, 0.1F);
    public final SliderSetting breakRange = new SliderSetting(this, "Дистанция подрыва", 4.5F, 1.5F, 6.0F, 0.1F);
    public final SliderSetting placeDelay = new SliderSetting(this, "Задержка установки", 120.0F, 0.0F, 1000.0F, 10.0F);
    public final SliderSetting breakDelay = new SliderSetting(this, "Задержка подрыва", 100.0F, 0.0F, 1000.0F, 10.0F);
    public final BooleanSetting autoPlace = new BooleanSetting(this, "Авто-установка", true);
    public final BooleanSetting autoBreak = new BooleanSetting(this, "Авто-подрыв", true);
    public final BooleanSetting onlyOnClick = new BooleanSetting(this, "Только по клику", false);
    public final BooleanSetting throughWalls = new BooleanSetting(this, "Через стены", false);
    public final BooleanSetting antiSuicide = new BooleanSetting(this, "Не убивать себя", true);
    public final BooleanSetting resetSlot = new BooleanSetting(this, "Возвращать слот", true);
    public final BooleanSetting rotate = new BooleanSetting(this, "Поворачиваться", true);

    private static final double CRYSTAL_RADIUS = 12.0D;
    private static final double CRYSTAL_POWER = 30.0D;

    private final StopWatch placeTimer = new StopWatch();
    private final StopWatch breakTimer = new StopWatch();
    private Vec3d aimPoint;
    private long aimStart;

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }
        if (mc.currentScreen != null || mc.player.isDead() || mc.player.isSpectator()) {
            return;
        }
        if (onlyOnClick.getValue() && !mc.options.useKey.isPressed()) {
            return;
        }
        final LivingEntity target = findTarget();
        if (target == null) {
            aimPoint = null;
            return;
        }
        if (autoBreak.getValue() && tryBreak(target)) {
            return;
        }
        if (autoPlace.getValue()) {
            tryPlace(target);
        }
    }

    @Override
    protected void onEnable() {
        placeTimer.reset();
        breakTimer.reset();
        aimPoint = null;
    }

    @Override
    protected void onDisable() {
        aimPoint = null;
    }

    private LivingEntity findTarget() {
        LivingEntity best = null;
        double bestDistance = targetRange.getValue() * targetRange.getValue();
        if (targetMode.is("Игроки")) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (!valid(player)) {
                    continue;
                }
                double distance = mc.player.squaredDistanceTo(player);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = player;
                }
            }
            return best;
        }
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || !valid(living)) {
                continue;
            }
            double distance = mc.player.squaredDistanceTo(living);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = living;
            }
        }
        return best;
    }

    private boolean valid(LivingEntity entity) {
        if (entity == mc.player || !entity.isAlive() || entity.isSpectator()) {
            return false;
        }
        if (entity instanceof PlayerEntity player) {
            if (player.isCreative() || player.isSpectator()) {
                return false;
            }
            return !Client.get().friendManager().isFriend(player.getName().getString());
        }
        return true;
    }

    private boolean tryBreak(LivingEntity target) {
        if (!breakTimer.finished(breakDelay.getValue())) {
            return false;
        }
        final EndCrystalEntity crystal = findCrystal(target);
        if (crystal == null) {
            return false;
        }
        final Vec3d point = crystal.getBoundingBox().getCenter();
        if (!aim(point)) {
            return true;
        }
        if (!crystal.isAlive() || crystal.isRemoved()) {
            return true;
        }
        mc.interactionManager.attackEntity(mc.player, crystal);
        mc.player.swingHand(Hand.MAIN_HAND);
        breakTimer.reset();
        return true;
    }

    private EndCrystalEntity findCrystal(LivingEntity target) {
        EndCrystalEntity best = null;
        float bestDamage = 0.5F;
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EndCrystalEntity crystal) || !crystal.isAlive() || crystal.isRemoved()) {
                continue;
            }
            if (AuraUtil.getStrictDistance(crystal) > breakRange.getValue()) {
                continue;
            }
            final Vec3d center = crystal.getBoundingBox().getCenter();
            if (!throughWalls.getValue() && !AuraActionUtil.visible(center, breakRange.getValue())) {
                continue;
            }
            final float damage = ExplosionUtil.damage(center, target, CRYSTAL_RADIUS, CRYSTAL_POWER);
            if (damage <= bestDamage) {
                continue;
            }
            if (antiSuicide.getValue() && ExplosionUtil.lethal(center, CRYSTAL_RADIUS, CRYSTAL_POWER)) {
                continue;
            }
            bestDamage = damage;
            best = crystal;
        }
        return best;
    }

    private void tryPlace(LivingEntity target) {
        if (!placeTimer.finished(placeDelay.getValue()) || !ExplosionUtil.has(Items.END_CRYSTAL)) {
            return;
        }
        final Base base = findBase(target);
        if (base == null) {
            return;
        }
        if (!aim(base.hit.getPos())) {
            return;
        }
        if (ExplosionUtil.place(base.hit, Items.END_CRYSTAL, resetSlot.getValue())) {
            placeTimer.reset();
        }
    }

    private Base findBase(LivingEntity target) {
        final double range = placeRange.getValue();
        final Vec3d eye = mc.player.getEyePos();
        final BlockPos playerPos = mc.player.getBlockPos();
        final int radius = (int) Math.ceil(range);
        Base best = null;
        float bestDamage = 0.5F;
        for (BlockPos base : BlockPos.iterate(playerPos.add(-radius, -radius, -radius),
                playerPos.add(radius, radius, radius))) {
            if (!validBase(base)) {
                continue;
            }
            final BlockHitResult hit = AuraActionUtil.topHit(base, throughWalls.getValue());
            if (hit == null || eye.squaredDistanceTo(hit.getPos()) > range * range) {
                continue;
            }
            final Vec3d center = crystalCenter(base);
            final float damage = ExplosionUtil.damage(center, target, CRYSTAL_RADIUS, CRYSTAL_POWER);
            if (damage <= bestDamage) {
                continue;
            }
            if (antiSuicide.getValue() && ExplosionUtil.lethal(center, CRYSTAL_RADIUS, CRYSTAL_POWER)) {
                continue;
            }
            bestDamage = damage;
            best = new Base(new BlockPos(base.getX(), base.getY(), base.getZ()), hit);
        }
        return best;
    }

    private boolean validBase(BlockPos base) {
        final var state = mc.world.getBlockState(base);
        if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) {
            return false;
        }
        final BlockPos above = base.up();
        if (!mc.world.getBlockState(above).isAir() || !mc.world.getBlockState(above.up()).isAir()) {
            return false;
        }
        final Box space = new Box(above.getX(), above.getY(), above.getZ(),
                above.getX() + 1.0D, above.getY() + 2.0D, above.getZ() + 1.0D);
        return mc.world.getOtherEntities(null, space).isEmpty();
    }

    private Vec3d crystalCenter(BlockPos base) {
        return new Vec3d(base.getX() + 0.5D, base.getY() + 1.5D, base.getZ() + 0.5D);
    }

    private boolean aim(Vec3d point) {
        if (!rotate.getValue()) {
            aimPoint = null;
            return true;
        }
        if (aimPoint == null || aimPoint.squaredDistanceTo(point) > 0.01D) {
            aimPoint = point;
            aimStart = System.currentTimeMillis();
        }
        AuraActionUtil.aim(point);
        if (AuraActionUtil.isAimed(point) || System.currentTimeMillis() - aimStart > 700L) {
            aimPoint = null;
            return true;
        }
        return false;
    }

    private record Base(BlockPos pos, BlockHitResult hit) {
    }
}