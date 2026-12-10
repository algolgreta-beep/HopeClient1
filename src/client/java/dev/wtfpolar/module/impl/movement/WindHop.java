package dev.wtfpolar.module.impl.movement;

import dev.wtfpolar.manager.event_impl.EventKey;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.impl.combat.AttackAura;
import dev.wtfpolar.module.impl.render.SwingAnimation;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;

@ModuleInfo(name = "Wind Hop", desc = "По бинду: взгляд вниз, прыжок и заряд ветра под ноги — буст вверх", category = Category.MOVEMENT)
public class WindHop extends Module {
    private final BindSetting key = new BindSetting(this, "Клавиша", -1);
    private final BooleanSetting jump = new BooleanSetting(this, "Прыгать перед броском", true);
    private final BooleanSetting fromInventory = new BooleanSetting(this, "Брать из инвентаря", true);

    private enum Stage { IDLE, AIM, THROW, RESTORE, CLOSE }

    private Stage stage = Stage.IDLE;
    private int slot = -1, oldSlot, ticks;
    private boolean jumped;

    @EventHandler
    public void onKey(EventKey e) {
        if (mc.player == null || mc.currentScreen != null || e.getKey() == -1 || e.getKey() != key.get()) return;
        if (stage != Stage.IDLE) return;
        slot = findCharge();
        if (slot < 0) {
            mc.player.sendMessage(Text.literal("Нет заряда ветра!").formatted(Formatting.RED), true);
            return;
        }
        if (mc.player.getItemCooldownManager().isCoolingDown(Items.WIND_CHARGE.getDefaultStack())) return;
        oldSlot = mc.player.getInventory().getSelectedSlot();
        stage = Stage.AIM;
        ticks = 0;
        jumped = false;
    }

    private int findCharge() {
        int limit = fromInventory.getValue() ? 36 : 9;
        for (int i = 0; i < limit; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.WIND_CHARGE)) return i;
        }
        return -1;
    }

    private void lookDown() {
        RotationProcess.update(new Rotation(mc.gameRenderer.getCamera().getYaw(), 90F), 360, 360, 4, 200);
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (mc.player == null || mc.interactionManager == null) {
            stage = Stage.IDLE;
            return;
        }
        if (stage == Stage.IDLE) return;
        AttackAura.stoptick = 3;
        ticks++;
        switch (stage) {
            case AIM -> {
                lookDown();
                if (slot < 9) {
                    mc.player.getInventory().setSelectedSlot(slot);
                    mc.interactionManager.syncSelectedSlot();
                } else if (ticks == 1) {
                    mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot, oldSlot, SlotActionType.SWAP, mc.player);
                }
                if (mc.player.getPitch() >= 82F || ticks >= 6) {
                    if (jump.getValue() && mc.player.isOnGround()) {
                        mc.player.jump();
                        jumped = true;
                    }
                    stage = Stage.THROW;
                }
            }
            case THROW -> {
                lookDown();
                SwingAnimation.interactItem(Hand.MAIN_HAND);
                stage = Stage.RESTORE;
            }
            case RESTORE -> {
                if (slot < 9) {
                    mc.player.getInventory().setSelectedSlot(oldSlot);
                    mc.interactionManager.syncSelectedSlot();
                    stage = Stage.IDLE;
                } else {
                    mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot, oldSlot, SlotActionType.SWAP, mc.player);
                    stage = Stage.CLOSE;
                }
            }
            case CLOSE -> {
                mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(mc.player.playerScreenHandler.syncId));
                stage = Stage.IDLE;
            }
            default -> stage = Stage.IDLE;
        }
    }

    @Override
    protected void onDisable() {
        stage = Stage.IDLE;
    }
}
