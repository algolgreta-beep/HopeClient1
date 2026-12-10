package dev.wtfpolar.manager.rotation;

import dev.wtfpolar.manager.event_impl.EventLook;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventRotation;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.utils.math.ServerUtil;
import net.minecraft.util.math.MathHelper;

public class FreeLookUtil extends Component {

    private boolean cameraDetached;

    public static boolean active;

    public static boolean forced;

    public static float freeYaw, freePitch;

    public static void setActive(boolean value) {
        if (!value && forced) return;
        active = value;
    }

    @EventHandler
    public void onEvent(EventLook event) {
        if (active || RotationProcess.isRotating() || AdvancedRotationProcess.isRotating()) {
            rotateTowards(event.getYaw(), event.getPitch());
            event.cancel();
        }
    }

    @EventHandler
    public void onEvent(EventRotation event) {
        boolean detached = active || RotationProcess.isRotating() || AdvancedRotationProcess.isRotating();
        if (detached) {
            event.setYaw(freeYaw);
            event.setPitch(freePitch);
        } else if (cameraDetached) {

            if (mc.player != null) {
                mc.player.setYaw(freeYaw);
                mc.player.headYaw = freeYaw;
                mc.player.setPitch(freePitch);
            }
            event.setYaw(freeYaw);
            event.setPitch(freePitch);
        } else {
            freeYaw = event.getYaw();
            freePitch = event.getPitch();
        }
        cameraDetached = detached;
    }
    @EventHandler
    public void onEvent(EventTick event) {
        ServerUtil.tick();
    }
    @EventHandler
    public void onPacket(EventPacket e) {
        ServerUtil.packet(e);
    }

    private void rotateTowards(double targetYaw, double targetPitch) {
        freePitch = MathHelper.clamp((float) (freePitch + targetPitch * 0.15D), -90.0F, 90.0F);
        freeYaw = (float) (freeYaw + targetYaw * 0.15D);
    }

}
