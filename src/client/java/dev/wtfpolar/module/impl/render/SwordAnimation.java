package dev.wtfpolar.module.impl.render;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import dev.wtfpolar.manager.event_impl.HandAnimationEvent;
import dev.wtfpolar.manager.event_impl.SwingDurationEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.impl.combat.AttackAura;

@ModuleInfo(name = "Sword Animation", category = Category.RENDER, desc = "Анимация взмаха меча")
public class SwordAnimation extends Module {

    private final ModeSetting swingType = new ModeSetting(this, "Тип взмаха",
            "Мод 1", "Выкл", "Мод 2", "Мод 3", "Мод 4", "Мод 5", "Мод 6", "Мод 7", "Мод 8", "Мод 9", "Мод 10", "Мод 11");
    public final SliderSetting swipePower = new SliderSetting(this, "Сила взмаха", 8.0F, 1.0F, 10.0F, 1.0F);
    public final SliderSetting swipeSpeed = new SliderSetting(this, "Плавность взмаха", 11.0F, 1.0F, 20.0F, 1.0F);
    public final SliderSetting transform = new SliderSetting(this, "Сила взмаха вниз", 0.0F, 0.0F, 1.0F, 0.1F);
    public final SliderSetting angle = new SliderSetting(this, "Угол", 100.0F, 0.0F, 360.0F, 1.0F)
            .setVisible(() -> !swingType.is("Мод 2") && !swingType.is("Мод 4"));
    private final BooleanSetting onlyAura = new BooleanSetting(this, "Если активна AttackAura", false);

    private boolean auraActive() {
        AttackAura aura = AttackAura.get();
        return aura != null && aura.isEnabled() && AttackAura.target != null;
    }

    @EventHandler
    public void onHandAnimation(HandAnimationEvent event) {
        if (!isEnabled() || swingType.is("Выкл") || event.getHand() != Hand.MAIN_HAND) return;
        if (onlyAura.getValue() && !auraActive()) return;
        applyCustomAnimation(event);
        event.cancel();
    }

    @EventHandler
    public void onSwingDuration(SwingDurationEvent event) {
        if (!isEnabled() || swingType.is("Выкл")) return;
        if (onlyAura.getValue() && !auraActive()) return;
        event.setAnimation(swipeSpeed.getValue() / 6.0F);
        event.cancel();
    }

    private void applyCustomAnimation(HandAnimationEvent event) {
        MatrixStack matrix = event.getMatrices();
        float swingProgress = event.getSwingProgress();
        int i = mc.player.getMainArm().equals(Arm.RIGHT) ? 1 : -1;
        float strength = swipePower.getValue() / 8.0F;
        float downTransform = transform.getValue() * -0.6F;
        matrix.translate(0.0F, downTransform, 0.0F);
        switch (swingType.getValue()) {
            case "Мод 1" -> {
                float swingSqrt = MathHelper.sqrt(swingProgress);
                float direction = i;
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(direction * (45.0F + MathHelper.sin(swingProgress * swingProgress * (float) Math.PI) / 4.0F * -20.0F)));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(direction * MathHelper.sin(swingSqrt * (float) Math.PI) * -20.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.sin(swingSqrt * (float) Math.PI) * -swipePower.getValue() * 10.0F));
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-direction * 45.0F));
            }
            case "Мод 2" -> {
                float anim = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
                matrix.translate(0.0F, 0.15F, -0.3F);
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i == -1 ? -90.0F : 90.0F));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i == -1 ? 60.0F : -60.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-angle.getValue() - swipePower.getValue() * 10.0F * anim));
            }
            case "Мод 3" -> {
                float anim = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swingProgress * (float) Math.PI - swipePower.getValue() * 10.0F * anim));
            }
            case "Мод 4" -> {
                float anim = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
                matrix.translate(0.0F, 0.15F, -0.3F);
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i == -1 ? -70.0F : 70.0F));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i == -1 ? 30.0F : -30.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-angle.getValue() - swipePower.getValue() * 10.0F * anim));
            }
            case "Мод 5" -> {
                float anim = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
                float direction = i;
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(direction * 45.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(anim * -20.0F));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(direction * anim * -20.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(anim * -80.0F));
                matrix.translate(direction * 0.4F, 0.2F, 0.2F);
                matrix.translate(direction * -0.5F, 0.08F, 0.0F);
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(direction * 20.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80.0F));
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(direction * 20.0F));
            }
            case "Мод 6" -> {
                float direction = i;
                float rotation = swingProgress * 360.0F * swipePower.getValue() / 5.0F;
                float swingSqrt = MathHelper.sqrt(swingProgress);
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(direction * (45.0F + MathHelper.sin(swingProgress * swingProgress * (float) Math.PI) * -20.0F)));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(direction * MathHelper.sin(swingSqrt * (float) Math.PI) * -20.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-rotation));
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(direction * -45.0F));
            }
            case "Мод 7" -> {
                float anim = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
                matrix.translate(0.4F, 0.0F, -0.5F);
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(anim * -(swipePower.getValue() * 5.0F) - 5.0F));
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0F));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-60.0F));
                matrix.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(-swipePower.getValue() * 2.0F * anim));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-40.0F + swipePower.getValue() * 2.0F * anim));
            }
            case "Мод 8" -> {
                float anim = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
                float direction = i;
                float backSwing = MathHelper.sin(swingProgress * (float) Math.PI * 0.5F);
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(direction * 30.0F));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(direction * 15.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(backSwing * swipePower.getValue() * 8.0F));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-direction * anim * swipePower.getValue() * 4.0F));
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-direction * 30.0F));
            }
            case "Мод 9" -> {
                float anim = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
                float direction = i;
                matrix.translate(0.0F, 0.1F, -0.25F);
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(direction * 60.0F));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(direction * -25.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-50.0F - swipePower.getValue() * 7.0F * anim));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(direction * anim * swipePower.getValue() * 3.0F));
            }
            case "Мод 10" -> {
                float direction = i;
                float thrust = MathHelper.sin(swingProgress * (float) Math.PI);
                matrix.translate(0.0F, -0.05F * thrust, -0.5F * thrust);
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(direction * 20.0F));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(direction * -10.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-swipePower.getValue() * 8.0F * thrust));
                matrix.translate(0.0F, -0.1F * thrust, -0.3F * thrust);
            }
            case "Мод 11" -> {
                float direction = i;
                float arc = MathHelper.sin(swingProgress * (float) Math.PI);
                float earlyArc = MathHelper.sin(MathHelper.sqrt(swingProgress) * (float) Math.PI);
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(direction * (25.0F - earlyArc * 70.0F)));
                matrix.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(direction * arc * -15.0F));
                matrix.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-earlyArc * swipePower.getValue() * 9.0F));
                matrix.translate(direction * 0.05F * arc, 0.1F * arc, -0.1F * arc);
                matrix.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-direction * 25.0F));
            }
        }
    }
}
