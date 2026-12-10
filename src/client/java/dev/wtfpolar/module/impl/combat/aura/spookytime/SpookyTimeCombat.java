package dev.wtfpolar.module.impl.combat.aura.spookytime;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.item.MaceItem;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.*;
import dev.wtfpolar.module.impl.combat.AttackAura;
import dev.wtfpolar.utils.annotation.IMinecraft;

public final class SpookyTimeCombat implements IMinecraft {
    private int originalHotbar = -1, inventoryMace = -1;
    private boolean usedThisFall;
    private int attackAge = -100;
    private int predictionAge = -1;
    private double predictedFall;

    public static boolean maceActive() {
        return mc.player != null && mc.player.getMainHandStack().isOf(Items.MACE);
    }

    public void tick(AttackAura aura) {
        if (mc.player == null || mc.world == null) { reset(); return; }
        if (mc.player.isOnGround() || mc.player.getVelocity().y >= 0) {
            restore();
            usedThisFall = false;
        }
        if (!aura.spookyTimeMace.getValue()) { restore(); return; }
        if (aura.target == null || !aura.target.isAlive()) { restore(); return; }
        if (mc.currentScreen != null || mc.player.currentScreenHandler != mc.player.playerScreenHandler) return;
        if (originalHotbar >= 0 || usedThisFall || mc.player.isOnGround()
                || mc.player.isTouchingWater() || mc.player.isInLava() || aura.target == null) return;
        if (Math.hypot(aura.target.getX()-mc.player.getX(), aura.target.getZ()-mc.player.getZ()) > 6) return;
        if (predictFall() < 3.5) return;
        int slot = -1;
        for (int i=0;i<36;i++) {
            var stack = mc.player.getInventory().getStack(i);
            if (stack.isOf(Items.MACE) && !mc.player.getItemCooldownManager().isCoolingDown(stack)) {slot=i;break;}
        }
        if (slot < 0 || maceActive()) return;
        originalHotbar = mc.player.getInventory().getSelectedSlot();
        if (slot > 8) {
            inventoryMace = slot;
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId,slot,originalHotbar,SlotActionType.SWAP,mc.player);
        } else mc.player.getInventory().setSelectedSlot(slot);
    }

    public boolean canAttack(AttackAura aura, LivingEntity target) {
        if (mc.player==null || mc.world==null || target==null) return false;
        if (mc.player.getItemCooldownManager().isCoolingDown(mc.player.getMainHandStack())) return false;
        boolean smash = maceActive() && MaceItem.shouldDealAdditionalDamage(mc.player) && mc.player.getVelocity().y < 0;
        int elapsed = mc.player.age - attackAge;
        if (!smash && (mc.player.getAttackCooldownProgress(0.5F)<0.9F
                || elapsed < (mc.player.fallDistance>1.5 ? 4 : 10))) return false;
        if (smash) return elapsed >= 4;
        var fluid = mc.world.getFluidState(BlockPos.ofFloored(mc.player.getEyePos()));
        boolean canCrit = !mc.player.hasStatusEffect(StatusEffects.LEVITATION)
                && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                && !fluid.isIn(FluidTags.WATER) && !fluid.isIn(FluidTags.LAVA)
                && !mc.player.getAbilities().flying && !mc.player.isGliding()
                && !mc.player.isClimbing() && !mc.player.hasVehicle();
        double threshold = mc.player.fallDistance;
        if (!mc.player.isOnGround() && mc.player.getVelocity().y < -0.0784000015258789
                && !mc.world.getFluidState(mc.player.getBlockPos()).isIn(FluidTags.WATER)
                && !mc.world.getFluidState(mc.player.getBlockPos().up()).isIn(FluidTags.WATER)) threshold = -mc.player.getVelocity().y;
        return !canCrit || (!mc.player.isOnGround() && mc.player.fallDistance>threshold)
                || (aura.others.getValue("Умные криты") && mc.player.isOnGround() && !mc.player.input.playerInput.jump());
    }

    private double predictFall() {
        if (predictionAge==mc.player.age) return predictedFall;
        predictionAge=mc.player.age;
        predictedFall=mc.player.fallDistance;
        if (mc.player.getAbilities().flying || mc.player.isGliding() || mc.player.hasVehicle()
                || mc.player.isClimbing() || mc.player.hasStatusEffect(StatusEffects.LEVITATION)) return 0;
        Vec3d velocity=mc.player.getVelocity(), offset=Vec3d.ZERO;
        Box box=mc.player.getBoundingBox();
        for(int i=0;i<60;i++) {
            velocity=new Vec3d(velocity.x*0.9799995613681012,
                    (velocity.y-mc.player.getFinalGravity())*0.9799995613681012,velocity.z*0.9799995613681012);
            Vec3d actual=Entity.adjustMovementForCollisions(mc.player,velocity,box.offset(offset),mc.world,java.util.Collections.emptyList());
            offset=offset.add(actual);
            predictedFall=Math.max(predictedFall,mc.player.fallDistance-offset.y);
            if (velocity.y<0 && actual.y>velocity.y+0.0001) break;
            if (mc.world.getFluidState(BlockPos.ofFloored(mc.player.getEntityPos().add(offset))).isIn(FluidTags.WATER)) break;
            velocity=new Vec3d(actual.x,actual.y,actual.z);
        }
        return predictedFall;
    }

    public void attacked() { attackAge=mc.player.age; if(maceActive())usedThisFall=true; restore(); }
    private void restore() {
        if (originalHotbar<0) return;
        if (mc.player==null) {originalHotbar=inventoryMace=-1;return;}
        if (inventoryMace>=0) {
            if (mc.player.currentScreenHandler!=mc.player.playerScreenHandler) return;
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId,inventoryMace,originalHotbar,SlotActionType.SWAP,mc.player);
        }
        mc.player.getInventory().setSelectedSlot(originalHotbar);
        originalHotbar=inventoryMace=-1;
    }
    public void reset() { restore(); usedThisFall=false; predictionAge=-1; attackAge=-100; }
}
