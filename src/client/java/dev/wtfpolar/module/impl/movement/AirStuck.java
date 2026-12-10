package dev.wtfpolar.module.impl.movement;

import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.event_impl.InputEvent;
import dev.wtfpolar.manager.event_impl.MotionEvent;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.utils.other.Instance;

@ModuleInfo(name = "Air Stuck", category = Category.MOVEMENT, desc = "Заморозка персонажа в воздухе")
public class AirStuck extends Module {

    public final ModeSetting modeSetting = new ModeSetting(this, "Режим", "Пакетный");
    private Vec3d savedVelocity = Vec3d.ZERO;
    private boolean frozen;

    public static AirStuck getInstance() {
        return Instance.get(AirStuck.class);
    }

    public static boolean isActive() {
        AirStuck airStuck = getInstance();
        return airStuck != null && airStuck.isEnabled() && airStuck.frozen;
    }

    public boolean isHoldingPosition() {
        return isEnabled() && frozen;
    }

    public boolean isFrozen() {
        return isEnabled() && frozen;
    }

    public void setFrozen(boolean frozen) {
        this.frozen = frozen;
    }

    public static boolean isHoldingMace() {
        return mc.player != null && (mc.player.getMainHandStack().isOf(Items.MACE)
                || mc.player.getOffHandStack().isOf(Items.MACE));
    }

    @Override
    protected void onEnable() {
        frozen = false;
        savedVelocity = Vec3d.ZERO;
        if (mc.player != null && isHoldingMace()) {
            frozen = true;
            savedVelocity = mc.player.getVelocity();
            mc.player.setVelocity(0.0, 0.0, 0.0);
        }
    }

    @Override
    protected void onDisable() {
        if (mc.player != null && frozen) {
            mc.player.setVelocity(savedVelocity);
        }
        frozen = false;
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (isEnabled() && frozen && mc.player != null && event.isSend()
                && event.getPacket() instanceof PlayerMoveC2SPacket) {
            event.cancel();
        }
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        if (isEnabled() && frozen) {
            event.cancel();
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (isEnabled() && frozen) {
            event.inputNone();
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate event) {
        if (mc.player == null || mc.world == null) return;
        if (!mc.player.isAlive()) {
            if (isEnabled()) setEnabled(false);
            return;
        }
        boolean holdingMace = isHoldingMace();
        if (mc.player.isOnGround()) {
            if (!holdingMace && frozen) {
                frozen = false;
            } else if (frozen) {
                mc.player.setVelocity(0.0, 0.0, 0.0);
            }
        } else if (!frozen) {
            if (holdingMace || mc.player.fallDistance >= 0.6F && mc.player.getVelocity().y < -0.35) {
                frozen = true;
                savedVelocity = mc.player.getVelocity();
                mc.player.setVelocity(0.0, 0.0, 0.0);
            }
        } else {
            mc.player.setVelocity(0.0, 0.0, 0.0);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        if (isEnabled()) setEnabled(false);
    }
}
