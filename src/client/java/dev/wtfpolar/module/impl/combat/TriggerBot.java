package dev.wtfpolar.module.impl.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.TridentItem;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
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
import dev.wtfpolar.utils.aura.AttackUtil;
import dev.wtfpolar.utils.aura.AuraUtil;
import dev.wtfpolar.utils.aura.TriggerUAttack;
import dev.wtfpolar.utils.aura.UAttack;

@ModuleInfo(
        name = "TriggerBot",
        desc = "Автоматически бьёт цель под прицелом",
        category = Category.COMBAT
)
public class TriggerBot extends Module {

    public final ModeSetting attackMode = new ModeSetting(this, "Режим атаки", "Обычный");
    public final ModeSetting targetMode = new ModeSetting(this, "Кого бить", "Невидимых", "Только игроки");
    public final ModeSetting hitConditions = new ModeSetting(this, "Условия удара", "Только криты", "Через траву");
    public final BooleanSetting weaponOnly = new BooleanSetting(this, "Только с оружием", true);
    public final SliderSetting reach = new SliderSetting(this, "Дистанция", 3.0F, 1.0F, 6.0F, 0.1F);
    public final BooleanSetting throughEntities = new BooleanSetting(this, "Через сущностей", false);
    public final BooleanSetting customCooldown = new BooleanSetting(this, "Свой кулдаун", false);
    public final SliderSetting customCooldownPercent = new SliderSetting(this, "Кулдаун (%)",
            100.0F, 0.0F, 100.0F, 1.0F).setVisible(() -> customCooldown.getValue());

    public final ModeSetting typeSprint = new ModeSetting(this, "Тип спринта", "Legit","Legit");
    public final BooleanSetting smartCrit = new BooleanSetting(this, "Умные криты", false);

    public static LivingEntity targets = null;

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        if (mc.currentScreen != null || mc.isPaused()) {
            return;
        }
        if (mc.interactionManager == null || mc.interactionManager.isBreakingBlock()) {
            return;
        }
        if (mc.player.isUsingItem()) {
            return;
        }
        if (mc.player.getMainHandStack().getItem() instanceof CrossbowItem) {
            return;
        }
        if (weaponOnly.getValue() && !isHoldingWeapon()) {
            return;
        }

        final LivingEntity target = this.resolveTarget();
        if (target == null || !this.canAttackTarget(target)) {
            return;
        }
        if (AuraUtil.getStrictDistance(target) > reach.getValue()) {
            return;
        }
        if (hitConditions.is("Только криты") && !AttackUtil.isPlayerInCriticalState()) {
            return;
        }
        if (!this.cooldownReady()) {
            return;
        }

        targets = target;
        this.attack(target);
    }

    public float[] getRanges() {
        return new float[]{reach.getValue(), reach.getValue()};
    }

    private void attack(LivingEntity target) {
        final float[] ranges = getRanges();

        if (typeSprint.is("Legit") && UAttack.forceSprintReset(mc.player)) {
            return;
        }

        TriggerUAttack.antiMissesHittingUpdate(target, false, true, false);

        if (!TriggerUAttack.shouldAttack(target, !throughEntities.getValue(), true, false, 0L, ranges)) {
            return;
        }

        final Runnable[] shieldBreak = TriggerUAttack.hitShieldBreakTaskForUse(target, true),
                shieldPressBypass = TriggerUAttack.resetShieldSilentTaskForUse(true);

        final Runnable preHitSendCodeSingleTick = () -> {
            shieldPressBypass[0].run();
            shieldBreak[0].run();
        }, postHitSendCodeSingleTick = () -> {
            shieldBreak[1].run();
            shieldPressBypass[1].run();
        };

        TriggerUAttack.useEntity(target, preHitSendCodeSingleTick, postHitSendCodeSingleTick,
                Hand.MAIN_HAND, false);
    }

    private LivingEntity resolveTarget() {
        if (throughEntities.getValue() || hitConditions.is("Через траву")) {
            return this.findByView();
        }

        if (mc.crosshairTarget instanceof EntityHitResult result
                && result.getEntity() instanceof LivingEntity living) {
            return living;
        }
        return null;
    }

    private LivingEntity findByView() {
        final Vec3d eyePos = mc.player.getEyePos();
        final Vec3d lookVec = mc.player.getRotationVec(1.0F).normalize();
        final double maxAngle = Math.toRadians(15.0D);

        LivingEntity best = null;
        double bestAngle = maxAngle;

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || living == mc.player) {
                continue;
            }
            if (AuraUtil.getStrictDistance(living) > reach.getValue()) {
                continue;
            }

            final Vec3d toTarget = living.getBoundingBox().getCenter().subtract(eyePos).normalize();
            final double cos = MathHelper.clamp(lookVec.dotProduct(toTarget), -1.0D, 1.0D);
            final double angle = Math.acos(cos);

            if (angle < bestAngle) {
                bestAngle = angle;
                best = living;
            }
        }
        return best;
    }

    private boolean canAttackTarget(LivingEntity target) {
        if (target == mc.player || target instanceof ArmorStandEntity) {
            return false;
        }
        if (!target.isAlive() || target.isInvulnerable() || target.getHealth() <= 0.0F) {
            return false;
        }

        if (target instanceof PlayerEntity player) {
            if (player.isCreative() || player.isSpectator()) {
                return false;
            }
            return !Client.get().friendManager().isFriend(player.getName().getString());
        }

        return targetMode.is("Невидимых");
    }

    private boolean cooldownReady() {
        if (customCooldown.getValue()) {
            return TriggerUAttack.msCooldownPC01() >= customCooldownPercent.getValue() / 100.0F;
        }
        return TriggerUAttack.msCooldownReached(0L);
    }

    private boolean isHoldingWeapon() {
        final ItemStack stack = mc.player.getMainHandStack();
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.isIn(ItemTags.SWORDS)
                || stack.isIn(ItemTags.AXES)
                || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof TridentItem
                || stack.getItem() == Items.MACE;
    }
}