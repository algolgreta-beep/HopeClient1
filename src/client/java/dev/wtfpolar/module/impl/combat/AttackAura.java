package dev.wtfpolar.module.impl.combat;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.passive.*;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.wtfpolar.Client;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.utils.animation.Easings;
import dev.wtfpolar.manager.event_impl.*;
import dev.wtfpolar.manager.event_impl.EventMoveInput;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.impl.combat.aura.RotationAura;
import dev.wtfpolar.module.impl.combat.aura.RotationType;
import dev.wtfpolar.utils.aura.RayTraceUtil;
import dev.wtfpolar.module.impl.utils.FakePlayer;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.screen.Menu;
import dev.wtfpolar.utils.aura.AttackUtil;
import dev.wtfpolar.utils.aura.AuraUtil;
import dev.wtfpolar.utils.aura.UAttack;
import dev.wtfpolar.utils.aura.UBoxPoints;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.MathUtil;
import dev.wtfpolar.utils.math.ServerUtil;
import dev.wtfpolar.utils.other.Instance;
import dev.wtfpolar.utils.other.TimerUtil;
import dev.wtfpolar.utils.player.MoveUtil;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.sync.ItemStackHash;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import dev.wtfpolar.utils.render.RenderUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static net.minecraft.util.Hand.MAIN_HAND;

@ModuleInfo(
        name = "Attack Aura",
        desc = "Автоматический наводится и атакует цель",
        category = Category.COMBAT,
        key = GLFW.GLFW_KEY_R
)
public class AttackAura extends Module {

    public static AttackAura get() {
        return Instance.get(AttackAura.class);
    }

    public SliderSetting attackRange = new SliderSetting(this, "Радиус атаки", 3.0F, 2.5F, 6, 0.1F);
    public SliderSetting preRange = new SliderSetting(this, "Радиус обнаружения", 1.0F, 0.0F, 3, 0.1F);

    public MultiBooleanSetting targets = new MultiBooleanSetting(this, "Кого атаковать",
            new BooleanSetting("Игроков", true),
            new BooleanSetting("Голых игроков", true),
            new BooleanSetting("Мобов", false),
            new BooleanSetting("Друзей", false));

    public ModeSetting typeRotation = new ModeSetting(this,"Тип наведения", "Universal","FuntimeTEST","HolyWorld","Snap","HvH","SpookyTime");
    public BooleanSetting spookyTimeMace = new BooleanSetting(this, "Булава в тайминг", true);
    private final dev.wtfpolar.module.impl.combat.aura.spookytime.SpookyTimeCombat spookyTimeCombat = new dev.wtfpolar.module.impl.combat.aura.spookytime.SpookyTimeCombat();
    public BooleanSetting universalModel = new BooleanSetting(this, "Нейро-модель", true).setVisible(() -> typeRotation.is("Universal"));
    public ModeSetting typeSnap = new ModeSetting(this,"Режим снапа", "360","Fov").setVisible(() -> typeRotation.is("Snap"));
    public SliderSetting fov = new SliderSetting(this, "Fov", 50.0F, 25.0F, 90.0F, 1.0F).setVisible(() -> typeRotation.is("Snap") && typeSnap.is("Fov"));

    public BooleanSetting fovRender = new BooleanSetting(this,"Отображать Fov",false).setVisible(() -> typeRotation.is("Snap") && typeSnap.is("Fov"));

    public ModeSetting typeSprint = new ModeSetting(this,"Тип спринта", "Legit","Legit","Spooky");
    public ModeSetting typeMove = new ModeSetting(this,"Коррекция движения","Сфокусированная","Свободная","Фулл Таргет");

    public MultiBooleanSetting others = new MultiBooleanSetting(this, "Доп. проверки",
            new BooleanSetting("Умные криты", false),
            new BooleanSetting("Бить через блоки", false));
    public BooleanSetting maxDamage = new BooleanSetting(this, "Макс урон", false);

    public MultiBooleanSetting noattackto = new MultiBooleanSetting(this, "Не бить если",
            new BooleanSetting("Используешь еду", false),
            new BooleanSetting("Открыт контейнер", false));

    public static LivingEntity target = null;

    public float[] getRanges() {
        return new float[]{attackRange.getValue(), preRange.getValue()};
    }

    private Vec3d getTargetApproachPoint(double stopOffset) {
        if (target != null && mc.player != null) {
            double dx = mc.player.getX() - target.getX();
            double dz = mc.player.getZ() - target.getZ();
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len < 0.001) {
                return new Vec3d(target.getX(), target.getY(), target.getZ());
            }
            dx /= len;
            dz /= len;
            double edgeOffset = target.getWidth() * 0.5 + stopOffset;
            return new Vec3d(target.getX() + dx * edgeOffset, target.getY(), target.getZ() + dz * edgeOffset);
        }
        return mc.player != null
                ? new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ())
                : Vec3d.ZERO;
    }

    @EventHandler

    public void onEvent(EventUpdate e) {
        spookyTimeCombat.tick(this);

        if ((!typeRotation.is("FuntimeTEST") && !typeRotation.is("Universal")) || target == null) dev.wtfpolar.module.impl.combat.aura.rotation.AppleRotation.resetAll();
        if (!typeRotation.is("HolyWorld") || target == null)
            ((dev.wtfpolar.module.impl.combat.aura.rotation.AppleHolyWorldRotation) RotationType.HOLYWORLD.getRotation()).reset();
        if (!typeRotation.is("Universal") || target == null)
            ((dev.wtfpolar.module.impl.combat.aura.rotation.UniversalRotation) RotationType.UNIVERSAL.getRotation()).reset();
        LivingEntity prevTarget = target;
        if ((target == null || !isValidTarget(target))) {
            updateTarget();
        }

        if(stoptick != 0) {
            stoptick--;
        }

        if (!typeRotation.is("FuntimeTEST") && !checkToAttack() && target != null) {
            attackEntity();
        }

    }
    @EventHandler
    private void afterMovementSent(EventMovementSent event) {
        if (typeRotation.is("FuntimeTEST") && target != null && !checkToAttack()) {
            attackEntity();
        }
    }
    private boolean usesTimedCombat() {
        return typeRotation.is("SpookyTime") || (spookyTimeMace.getValue()
                && dev.wtfpolar.module.impl.combat.aura.spookytime.SpookyTimeCombat.maceActive());
    }

    private void ensureValidRotation() {
        if (!typeRotation.values.contains(typeRotation.getValue())) {
            typeRotation.set("Universal");
        }
    }

    private boolean checkToAttack() {

        boolean baseCheck = mc.player.isUsingItem() && noattackto.getValue("Используешь еду");

        boolean screenCheck = noattackto.getValue("Открыт контейнер") && mc.currentScreen != null  && !(mc.currentScreen instanceof Menu);

        return baseCheck ||  screenCheck;
    }

    public void attackEntity() {
        if (target == null || mc.player == null) return;
        if (typeRotation.is("FuntimeTEST") && ((dev.wtfpolar.module.impl.combat.aura.rotation.AppleRotation) activeRotation()).loadModelAsync() == null) return;
        if (typeRotation.is("HolyWorld") && dev.wtfpolar.module.impl.combat.aura.rotation.AppleHolyWorldRotation.loadModelAsync() == null) return;
        if (typeRotation.is("Universal")
                && !((dev.wtfpolar.module.impl.combat.aura.rotation.UniversalRotation) RotationType.UNIVERSAL.getRotation()).canHitNow()) return;
        if (System.currentTimeMillis() < legitSprintHoldUntil) return;
        if (mc.player.isDead() || mc.player.getHealth() <= 0.0F) return;
        if (target.isDead() || target.getHealth() <= 0.0F) {
            target = null;
            return;
        }
        ensureValidRotation();
        if (AuraUtil.getStrictDistance(target) >= attackRange.getValue()) return;
        if (dev.wtfpolar.module.impl.movement.AirStuck.getInstance().isHoldingPosition()) {
            float[] frozenRanges = {attackRange.getValue(), preRange.getValue(), attackRange.getValue() + preRange.getValue()};
            if (!UAttack.shouldAttack(target, true, true, false, attackDelay, frozenRanges)) return;
            if (UAttack.useEntity(target, this::beginMaxDamageSwap, this::endMaxDamageSwap, MAIN_HAND, false)) {
                if (usesTimedCombat()) spookyTimeCombat.attacked();
                if (typeRotation.is("FuntimeTEST") || typeRotation.is("Universal")) dev.wtfpolar.module.impl.combat.aura.rotation.AppleRotation.notifyAttack();
                justAttacked = true;
                attackDelay = activeRotation().nextAttackDelay();
            }
            return;
        }
        if (usesTimedCombat()) {
            if (spookyTimeCombat.canAttack(this, target)
                    && RayTraceUtil.rayTraceEntity(mc.player.getYaw(), mc.player.getPitch(), attackRange.getValue(), target)
                    && UAttack.useEntity(target, () -> {}, () -> {}, MAIN_HAND, false)) {
                spookyTimeCombat.attacked();
                if (typeRotation.is("FuntimeTEST") || typeRotation.is("Universal")) dev.wtfpolar.module.impl.combat.aura.rotation.AppleRotation.notifyAttack();
                justAttacked = true;
                attackDelay = 0;
            }
            return;
        }
        float[] ranges = getRanges();
        ranges = new float[]{ranges[0], ranges[1], ranges[0] + ranges[1]};

        if (target == null) {

            return;
        }

        boolean checkFall = true;
        UAttack.antiMissesHittingUpdate(target, false, true, false);

        boolean canAttack = UAttack.shouldAttack(target, !typeRotation.is("HvH"), true, checkFall, attackDelay, ranges);

        if (canAttack) {

            final Runnable[] shieldBreak = UAttack.hitShieldBreakTaskForUse(target, true),
                    shieldPressBypass = UAttack.resetShieldSilentTaskForUse(true);
            final Runnable preHitSendCodeSingleTick = () -> {
                shieldPressBypass[0].run();
                shieldBreak[0].run();
                beginMaxDamageSwap();
            }, postHitSendCodeSingleTick = () -> {
                endMaxDamageSwap();
                shieldBreak[1].run();
                shieldPressBypass[1].run();
            };

            boolean missedSwing = false;
            if (typeRotation.is("Universal")) {
                double hitChance = ThreadLocalRandom.current().nextDouble(0.90, 0.95);
                missedSwing = ThreadLocalRandom.current().nextDouble() >= hitChance;
            }
            if (missedSwing) {
                mc.player.swingHand(MAIN_HAND);
                UAttack.getCooldownTimer().reset();
            } else {
                UAttack.useEntity(target, preHitSendCodeSingleTick, postHitSendCodeSingleTick, MAIN_HAND, false);
            }

            if (typeRotation.is("FuntimeTEST") || typeRotation.is("Universal")) dev.wtfpolar.module.impl.combat.aura.rotation.AppleRotation.notifyAttack();
                justAttacked = true;
            attackFlickAt = System.currentTimeMillis() + 250;

            count = (count + 1) % 2;
            attackDelay = activeRotation().nextAttackDelay();
        }

    }

    private int swapDamageSlot = -1;
    private PlayerInput swapSavedInput = PlayerInput.DEFAULT;

    private void beginMaxDamageSwap() {
        if (!maxDamage.getValue() || mc.player == null || mc.interactionManager == null) return;
        if (mc.player.isSprinting()) return;
        if (AutoTotem.isStopping() || mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler == null) return;
        Slot damageSlot = findBestDamageSlot();
        if (damageSlot == null || damageSlot.id == 45) return;
        PlayerInput input = mc.player.input != null ? mc.player.input.playerInput : PlayerInput.DEFAULT;
        swapDamageSlot = damageSlot.id;
        swapSavedInput = input;
        sendSwapPacket(handler, input, damageSlot.id);
    }

    private void endMaxDamageSwap() {
        if (swapDamageSlot < 0) return;
        ScreenHandler handler = mc.player != null ? mc.player.currentScreenHandler : null;
        if (handler != null) sendSwapPacket(handler, swapSavedInput, swapDamageSlot);
        swapDamageSlot = -1;
        swapSavedInput = PlayerInput.DEFAULT;
    }

    private void sendSwapPacket(ScreenHandler handler, PlayerInput input, int slotId) {
        if (mc.player == null || mc.getNetworkHandler() == null
                || mc.getNetworkHandler().getConnection() == null) return;
        mc.getNetworkHandler().sendPacket(new PlayerInputC2SPacket(PlayerInput.DEFAULT));
        mc.getNetworkHandler().getConnection().send(
                new ClickSlotC2SPacket(handler.syncId, handler.getRevision(), (short) 0, (byte) 0,
                        SlotActionType.PICKUP, Int2ObjectMaps.emptyMap(), ItemStackHash.EMPTY), null);
        mc.getNetworkHandler().getConnection().send(
                new ClickSlotC2SPacket(handler.syncId, handler.getRevision(), (short) slotId, (byte) 40,
                        SlotActionType.SWAP, Int2ObjectMaps.emptyMap(), ItemStackHash.EMPTY), null);
        mc.getNetworkHandler().sendPacket(new CloseHandledScreenC2SPacket(0));
        mc.getNetworkHandler().sendPacket(new PlayerInputC2SPacket(input));
    }

    public static double getItemAttackDamage(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0;
        AttributeModifiersComponent component = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (component == null) return 0.0;
        double damage = 0.0;
        for (var entry : component.modifiers()) {
            if (entry.attribute().matches(EntityAttributes.ATTACK_DAMAGE)) {
                damage += entry.modifier().value();
            }
        }
        return damage;
    }

    public static List<Slot> getPlayerInventorySlots() {
        if (mc.player == null || mc.player.currentScreenHandler == null) return List.of();
        ScreenHandler handler = mc.player.currentScreenHandler;
        int size = handler.slots.size();
        if (size < 37) return List.of();
        List<Slot> slots = new ArrayList<>();
        for (int i = size - 37; i < size; i++) {
            slots.add(handler.getSlot(i));
        }
        return slots;
    }

    public static Slot findBestDamageSlot() {
        if (mc.player == null || mc.player.currentScreenHandler == null) return null;
        return getPlayerInventorySlots().stream()
                .filter(slot -> slot.getStack().isOf(Items.PLAYER_HEAD)
                        || slot.getStack().isOf(Items.TOTEM_OF_UNDYING))
                .filter(slot -> getItemAttackDamage(slot.getStack()) > 0.0)
                .max(Comparator.comparingDouble(slot -> getItemAttackDamage(slot.getStack())))
                .orElse(null);
    }

    public static int stoptick = 0;
    private long legitSprintHoldUntil;
    private int spookySprintTicks;
    private boolean spookySprintReady = true;

    @EventHandler
    private void setCorrection(EventMoveInput eventMoveInput) {

        if (!typeSprint.values.contains(typeSprint.getValue())) {
            typeSprint.set("Legit");
        }

        if (target != null && mc.player != null && mc.world != null) {
            boolean sprintReset = UAttack.resetSprintTick(target, getRanges()) && !AttackUtil.hasMovementRestrictions();
            if (sprintReset && typeSprint.is("Legit")) {
                eventMoveInput.setForward(0);
                eventMoveInput.setStrafe(0);
                if (UAttack.forceSprintReset(mc.player)) {
                    legitSprintHoldUntil = System.currentTimeMillis() + 50L;
                }
            }
            if (typeSprint.is("Spooky")) {
                if (spookySprintTicks > 0) {
                    eventMoveInput.setForward(0);
                    eventMoveInput.setStrafe(0);
                    spookySprintTicks--;
                } else if (sprintReset && spookySprintReady) {
                    spookySprintReady = false;
                    spookySprintTicks = 2;
                    eventMoveInput.setForward(0);
                    eventMoveInput.setStrafe(0);
                    spookySprintTicks--;
                } else if (!sprintReset) {
                    spookySprintReady = true;
                }
            }
        }
        if (target != null && mc.player != null && mc.world != null && typeMove.is("Свободная")) {

            MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), mc.gameRenderer.getCamera().getYaw());
        }

        if (typeMove.is("Фулл Таргет") && target != null && mc.player != null) {
            MoveUtil.moveToPosition(eventMoveInput, getTargetApproachPoint(0.0), mc.player.getYaw());
        }

            if (target != null && mc.player != null && mc.world != null && typeMove.is("Сфокусированная") && ServerUtil.isFunTime()) {
                if (!mc.player.isSubmergedInWater()) {
                    if (ServerUtil.isCopyTime()) {

                        Vec3d vec3d = AuraUtil.getVector2(target);
                        float yaw = (float) Math.toDegrees(Math.atan2(-vec3d.x, vec3d.z));
                        MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), yaw);

                    } else {
                        Vec3d vec = target.getEntityPos().subtract(mc.player.getEyePos()).normalize();

                        float yaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
                        MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), yaw);

                    }
                }
            }
            if (target != null && mc.player != null && mc.world != null && typeMove.is("Сфокусированная") && !ServerUtil.isFunTime()) {

                if (ServerUtil.isCopyTime()) {

                    Vec3d vec3d = AuraUtil.getVector2(target);
                    float yaw = (float) Math.toDegrees(Math.atan2(-vec3d.x, vec3d.z));
                    MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), yaw);

                } else {
                    Vec3d vec = target.getEntityPos().subtract(mc.player.getEyePos()).normalize();

                    float yaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
                    MoveUtil.fixMovement(eventMoveInput, mc.player.getYaw(), yaw);

                }

        }
    }

    public static long lastAttackTime = 0L;

    public float tick = 0;
    public static float lastYaw;
    public static float lastPitch;
    public Vec3d targetPoint;
    public Vec3d currentPoint;
    private int count;
    private long attackDelay;
    public boolean justAttacked = false;
    public long attackFlickAt = 0;

    private int hitCount = 0;
    private int pitchFlickThreshold = ThreadLocalRandom.current().nextInt(14,19);
    public boolean pitchFlickActive = false;
    public long pitchFlickEndTime = 0;

    public TimerUtil timeSped1 = new TimerUtil();
    public TimerUtil timeSped2 = new TimerUtil();

    @EventHandler

    public void onRotate(EventTick e) {
        if (target == null || mc.player == null || mc.world == null) {
            return;
        }
        ensureValidRotation();
        float[] ranges = getRanges();
        ranges = new float[]{ranges[0], ranges[1], ranges[0] + ranges[1]};
        boolean canAttack = usesTimedCombat()
                ? spookyTimeCombat.canAttack(this, target)
                : UAttack.shouldAttack(target, false, true, true, -350, ranges);

        activeRotation().onRotation(this, target, ranges, canAttack);
    }

    public RotationAura activeRotation() {
        for (RotationType type : RotationType.values()) {
            if (typeRotation.is(type.getName())) {
                return type.getRotation();
            }
        }
        return RotationType.UNIVERSAL.getRotation();
    }

    @EventHandler
    private void onResetOnWorld(WorldLoadEvent event) {
        dev.wtfpolar.module.impl.combat.aura.rotation.AppleRotation.resetAll();
        ((dev.wtfpolar.module.impl.combat.aura.rotation.AppleHolyWorldRotation) RotationType.HOLYWORLD.getRotation()).reset();
        if(mc.player != null && mc.gameRenderer.getCamera() != null && mc.world != null) {
            lastPitch = mc.gameRenderer.getCamera().getPitch();
            lastYaw = mc.gameRenderer.getCamera().getYaw();

        }
        target = null;
        targetPoint = null;
        currentPoint = null;
        hitCount = 0;
        pitchFlickActive = false;
        attackDelay = 0L;
        spookySprintTicks = 0;
        spookySprintReady = true;

    }

    @Override

    public void onDisable() {
        super.onDisable();
        dev.wtfpolar.module.impl.combat.aura.rotation.AppleRotation.resetAll();
        ((dev.wtfpolar.module.impl.combat.aura.rotation.AppleHolyWorldRotation) RotationType.HOLYWORLD.getRotation()).reset();
        spookyTimeCombat.reset();
        for (RotationType type : RotationType.values()) {
            if (type.getRotation() instanceof dev.wtfpolar.module.impl.combat.aura.spookytime.SpookyTimeRotation rotation) rotation.reset();
        }
        if(mc.player != null && mc.gameRenderer.getCamera() != null && mc.world != null) {
            lastPitch = mc.gameRenderer.getCamera().getPitch();
            lastYaw = mc.gameRenderer.getCamera().getYaw();
        }
        target = null;
        targetPoint = null;
        currentPoint = null;
        hitCount = 0;
        pitchFlickActive = false;
        attackDelay = 0L;
        spookySprintTicks = 0;
        spookySprintReady = true;

    }

    private void updateTarget() {
        if (FakePlayer.fakePlayer != null
                && FakePlayer.fakePlayer.isAlive()
                && mc.player.distanceTo(FakePlayer.fakePlayer) <= auraDist()) {
            target = FakePlayer.fakePlayer;
            return;
        }

        LivingEntity bestTarget = null;
        double bestAngle = Double.MAX_VALUE;
        Vec3d eyePos = mc.player.getEyePos();
        Vec3d lookVec = mc.player.getRotationVec(1.0F).normalize();
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (!isValidTarget(living)) continue;
            Vec3d targetPos = living.getEntityPos().add(0, living.getHeight() * 0.5, 0);
            Vec3d toTarget = targetPos.subtract(eyePos).normalize();
            double angle = Math.acos(MathHelper.clamp(lookVec.dotProduct(toTarget), -1.0, 1.0));
            if (angle < bestAngle) {
                bestAngle = angle;
                bestTarget = living;
            }
        }
        target = bestTarget;
    }

    private float auraDist() {
        return attackRange.getValue() + preRange.getValue();
    }

    public double getTargetFov(LivingEntity entity) {
        Vec3d targetPos = entity.getEntityPos().add(0, entity.getHeight() * 0.5, 0);
        Vec3d vec = targetPos.subtract(mc.player.getEyePos());

        float yaw = (float) Math.toDegrees(Math.atan2(-vec.x, vec.z));
        float pitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(vec.y, Math.hypot(vec.x, vec.z))), -90F, 90F);

        float yawDelta = MathHelper.wrapDegrees(yaw - Rotation.cameraYaw());
        float pitchDelta = pitch - Rotation.cameraPitch();
        return Math.hypot(yawDelta, pitchDelta);
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (entity instanceof ClientPlayerEntity) return false;

        if (mc.player.distanceTo(entity) > auraDist()) return false;

        if (!others.getValue("Бить через блоки")) {
            if (!mc.player.canSee(entity)) return false;
        }

        if (entity instanceof PlayerEntity p) {
            if (AntiBot.getInstance().isBot(p)) return false;
            if (Client.get().friendManager().isFriend(p.getName().getString()) && !targets.getValue("Друзей")) return false;
        }
        if (entity instanceof PlayerEntity && !targets.getValue("Игроков")) return false;

        if (entity instanceof PlayerEntity && entity.getArmorVisibility() <= 0 && !targets.getValue("Голых игроков")) return false;

        if (entity instanceof PlayerEntity && ((PlayerEntity) entity).isCreative()) return false;

        if ((entity instanceof Monster
                || entity instanceof SlimeEntity
                || entity instanceof VillagerEntity
                || entity instanceof AnimalEntity
                || entity instanceof FishEntity
                || entity instanceof SchoolingFishEntity
                || entity instanceof CodEntity
                || entity instanceof SalmonEntity
                || entity instanceof TropicalFishEntity
                || entity instanceof PufferfishEntity
                || entity instanceof SquidEntity
                || entity instanceof GlowSquidEntity
                || entity instanceof DolphinEntity
                || entity instanceof TurtleEntity
                || entity instanceof AxolotlEntity)
                && !targets.getValue("Мобов")) {
            return false;
        }

        return !entity.isInvulnerable() && entity.isAlive() && entity.getHealth() > 0.0F
                && !entity.isDead() && !(entity instanceof ArmorStandEntity);
    }

    @EventHandler
    public void onDisplay(VisualRotEvent e) {

    }

    @EventHandler
    public void onDisplay(EventDisplay e) {

        if ((mc.player != null && mc.world != null && target != null)) {

            if (!(typeRotation.is("Snap") && typeSnap.is("Fov") &&  fovRender.getValue() ) || mc.player == null || mc.world == null) return;

            float targetScale = 2F;
            float currentScale = (float) mc.getWindow().getScaleFactor();
            float scaleFix = targetScale / currentScale;

            int screenWidth = (int) (mc.getWindow().getScaledWidth() / scaleFix);
            int screenHeight = (int) (mc.getWindow().getScaledHeight() / scaleFix);

            float screenW = screenWidth;
            float screenH = screenHeight;
            float cx = screenW / 2f;
            float cy = screenH / 2f;

            float m00 = RenderUtil.Render3D.lastProjMat.m00();
            int hurtTicks = target.hurtTime;
            float hurtPC = (float) Math.sin((double) hurtTicks * (Math.PI / 10D));
            int redColor = ColorUtil.getColor(255, 100, 100, (int) (255.0F));
            float pixelRadius = (float) (Math.tan(Math.toRadians(fov.getValue() - 15)) * (screenW / 2f) * m00);
            float diameter = pixelRadius * 2f ;
            float x = cx - pixelRadius;
            float y = cy - pixelRadius;

            boolean hasTarget = target != null;
            int baseAlpha = 255;

            int color = ColorUtil.overCol(ColorUtil.multAlpha(ColorUtil.getColor(255), 255), redColor, hurtPC);

            RenderUtil.Render2D.outline(x, y, diameter, diameter, 1, ColorUtil.replAlpha(color, 0.1F), pixelRadius);
        }
    }
}

