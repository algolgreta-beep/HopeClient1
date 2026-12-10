package dev.wtfpolar.module.impl.combat;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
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
import dev.wtfpolar.utils.aura.ExplosionUtil;
import dev.wtfpolar.utils.aura.StopWatch;

@ModuleInfo(
        name = "AnchorAura",
        desc = "Ставит, заряжает и подрывает якоря возрождения",
        category = Category.COMBAT
)
public class AnchorAura extends Module {

    public final ModeSetting targetMode = new ModeSetting(this, "Кого бить", "Игроки", "Все");
    public final SliderSetting targetRange = new SliderSetting(this, "Дистанция цели", 8.0F, 3.0F, 16.0F, 0.5F);
    public final SliderSetting placeRange = new SliderSetting(this, "Дистанция установки", 4.5F, 1.5F, 6.0F, 0.1F);
    public final SliderSetting breakRange = new SliderSetting(this, "Дистанция подрыва", 4.5F, 1.5F, 6.0F, 0.1F);
    public final SliderSetting charges = new SliderSetting(this, "Заряды", 1.0F, 1.0F, 4.0F, 1.0F);
    public final SliderSetting placeDelay = new SliderSetting(this, "Задержка установки", 150.0F, 0.0F, 1000.0F, 10.0F);
    public final SliderSetting chargeDelay = new SliderSetting(this, "Задержка зарядки", 120.0F, 0.0F, 1000.0F, 10.0F);
    public final SliderSetting breakDelay = new SliderSetting(this, "Задержка подрыва", 100.0F, 0.0F, 1000.0F, 10.0F);
    public final BooleanSetting autoPlace = new BooleanSetting(this, "Авто-установка", true);
    public final BooleanSetting autoCharge = new BooleanSetting(this, "Авто-зарядка", true);
    public final BooleanSetting autoBreak = new BooleanSetting(this, "Авто-подрыв", true);
    public final BooleanSetting onlyOnClick = new BooleanSetting(this, "Только по клику", false);
    public final BooleanSetting throughWalls = new BooleanSetting(this, "Через стены", false);
    public final BooleanSetting antiSuicide = new BooleanSetting(this, "Не убивать себя", true);
    public final BooleanSetting resetSlot = new BooleanSetting(this, "Возвращать слот", true);
    public final BooleanSetting rotate = new BooleanSetting(this, "Поворачиваться", true);

    private static final double ANCHOR_RADIUS = 10.0D;
    private static final double ANCHOR_POWER = 25.0D;
    private static final long ANCHOR_TIMEOUT = 3500L;

    private final StopWatch placeTimer = new StopWatch();
    private final StopWatch chargeTimer = new StopWatch();
    private final StopWatch breakTimer = new StopWatch();
    private final StopWatch anchorTimer = new StopWatch();
    private BlockPos anchorPos;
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
            anchorPos = null;
            aimPoint = null;
            return;
        }
        if (anchorPos != null) {
            handleAnchor(target);
            return;
        }
        if (!placeTimer.finished(placeDelay.getValue())) {
            return;
        }
        placeTimer.reset();
        if (autoBreak.getValue() || autoCharge.getValue()) {
            final BlockPos found = findAnchor(target);
            if (found != null) {
                anchorPos = found;
                anchorTimer.reset();
                return;
            }
        }
        if (autoPlace.getValue()) {
            placeAnchor(target);
        }
    }

    @Override
    protected void onEnable() {
        placeTimer.reset();
        chargeTimer.reset();
        breakTimer.reset();
        anchorTimer.reset();
        anchorPos = null;
        aimPoint = null;
    }

    @Override
    protected void onDisable() {
        anchorPos = null;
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

    private void handleAnchor(LivingEntity target) {
        if (!mc.world.getBlockState(anchorPos).isOf(Blocks.RESPAWN_ANCHOR)) {
            forgetAnchor();
            return;
        }
        if (anchorTimer.elapsedTime() > ANCHOR_TIMEOUT) {
            forgetAnchor();
            return;
        }
        final Vec3d center = Vec3d.ofCenter(anchorPos);
        final int current = ExplosionUtil.charges(anchorPos);
        final int wanted = wantedCharges();
        final boolean canCharge = ExplosionUtil.has(Items.GLOWSTONE);

        if (ExplosionUtil.damage(center, target, ANCHOR_RADIUS, ANCHOR_POWER) <= 1.0F) {
            forgetAnchor();
            return;
        }
        final float selfDamage = ExplosionUtil.selfDamage(center, ANCHOR_RADIUS, ANCHOR_POWER);
        if (antiSuicide.getValue() && selfDamage >= mc.player.getHealth() + mc.player.getAbsorptionAmount()) {
            forgetAnchor();
            return;
        }
        if (current >= wanted) {
            if (!autoBreak.getValue()) {
                return;
            }
            if (breakTimer.finished(breakDelay.getValue()) && aim(center)) {
                if (ExplosionUtil.detonate(anchorPos, throughWalls.getValue(), resetSlot.getValue())) {
                    anchorPos = null;
                    placeTimer.reset();
                    breakTimer.reset();
                }
            }
            return;
        }
        if (autoCharge.getValue() && canCharge) {
            if (chargeTimer.finished(chargeDelay.getValue()) && aim(center)) {
                if (ExplosionUtil.useOn(anchorPos, Items.GLOWSTONE, throughWalls.getValue(),
                        resetSlot.getValue())) {
                    chargeTimer.reset();
                }
            }
            return;
        }
        if (current <= 0) {
            forgetAnchor();
        }
    }

    private void forgetAnchor() {
        anchorPos = null;
        placeTimer.reset();
    }

    private void placeAnchor(LivingEntity target) {
        if (!ExplosionUtil.has(Items.RESPAWN_ANCHOR)) {
            return;
        }
        if (autoCharge.getValue() && !ExplosionUtil.has(Items.GLOWSTONE)) {
            return;
        }
        final Placement placement = findPlacement(target);
        if (placement == null) {
            return;
        }
        if (!aim(placement.hit.getPos())) {
            return;
        }
        if (ExplosionUtil.place(placement.hit, Items.RESPAWN_ANCHOR, resetSlot.getValue())) {
            anchorPos = placement.pos;
            anchorTimer.reset();
            placeTimer.reset();
            chargeTimer.reset();
            breakTimer.reset();
        }
    }

    private BlockPos findAnchor(LivingEntity target) {
        final double range = breakRange.getValue();
        final Vec3d eye = mc.player.getEyePos();
        final BlockPos base = mc.player.getBlockPos();
        final int radius = (int) Math.ceil(range);
        final boolean canCharge = ExplosionUtil.has(Items.GLOWSTONE);
        BlockPos best = null;
        float bestDamage = 1.0F;
        for (BlockPos pos : BlockPos.iterate(base.add(-radius, -radius, -radius),
                base.add(radius, radius, radius))) {
            if (!mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR)) {
                continue;
            }
            final Vec3d center = Vec3d.ofCenter(pos);
            if (eye.squaredDistanceTo(center) > range * range) {
                continue;
            }
            if (!throughWalls.getValue() && AuraActionUtil.blockHit(pos, false) == null) {
                continue;
            }
            final int charge = ExplosionUtil.charges(pos);
            if (charge <= 0 && (!autoCharge.getValue() || !canCharge)) {
                continue;
            }
            final float damage = ExplosionUtil.damage(center, target, ANCHOR_RADIUS, ANCHOR_POWER);
            if (damage <= bestDamage) {
                continue;
            }
            if (antiSuicide.getValue() && ExplosionUtil.lethal(center, ANCHOR_RADIUS, ANCHOR_POWER)) {
                continue;
            }
            bestDamage = damage;
            best = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
        }
        return best;
    }

    private Placement findPlacement(LivingEntity target) {
        final double range = placeRange.getValue();
        final Vec3d eye = mc.player.getEyePos();
        final BlockPos center = target.getBlockPos();
        Placement best = null;
        float bestDamage = 1.5F;
        for (BlockPos pos : BlockPos.iterate(center.add(-3, -2, -3), center.add(3, 1, 3))) {
            if (!validPlacement(pos)) {
                continue;
            }
            final BlockHitResult hit = AuraActionUtil.placementHit(pos, throughWalls.getValue());
            if (hit == null || eye.squaredDistanceTo(hit.getPos()) > range * range) {
                continue;
            }
            final Vec3d anchorCenter = Vec3d.ofCenter(pos);
            final float damage = ExplosionUtil.damage(anchorCenter, target, ANCHOR_RADIUS, ANCHOR_POWER);
            if (damage <= bestDamage) {
                continue;
            }
            if (antiSuicide.getValue() && ExplosionUtil.lethal(anchorCenter, ANCHOR_RADIUS, ANCHOR_POWER)) {
                continue;
            }
            bestDamage = damage;
            best = new Placement(new BlockPos(pos.getX(), pos.getY(), pos.getZ()), hit);
        }
        return best;
    }

    private boolean validPlacement(BlockPos pos) {
        final var state = mc.world.getBlockState(pos);
        if (!state.isAir() && !state.isReplaceable()) {
            return false;
        }
        final BlockPos below = pos.down();
        if (!mc.world.getBlockState(below).isSolidBlock(mc.world, below)) {
            return false;
        }
        return mc.world.getOtherEntities(null, new Box(pos)).isEmpty();
    }

    private int wantedCharges() {
        return Math.max(1, Math.min(4, Math.round(charges.getValue())));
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

    private record Placement(BlockPos pos, BlockHitResult hit) {
    }
}