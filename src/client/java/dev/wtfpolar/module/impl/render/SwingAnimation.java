package dev.wtfpolar.module.impl.render;

import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.impl.combat.AttackAura;
import dev.wtfpolar.utils.other.Instance;
import net.minecraft.client.network.SequencedPacketCreator;
import net.minecraft.util.Hand;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;

@ModuleInfo(
        name = "Swing Animation",
        category = Category.RENDER,
        desc = "Анимации взмаха руки"
)
public class SwingAnimation extends Module {

    public static SwingAnimation instance;

    public SwingAnimation() {
        instance = this;
    }

    public static SwingAnimation get() {
        return Instance.get(SwingAnimation.class);
    }

    public ModeSetting swingMode = new ModeSetting(this, "Режим анимации", "HMI");

    public BooleanSetting auraOnly = new BooleanSetting(this, "Только с аурой", false);

    public static void interactItem(Hand hand) {
        mc.player.swingHand(Hand.MAIN_HAND);
        sendSequencedPacket(id ->
                new PlayerInteractItemC2SPacket(hand, id,
                        mc.player.getYaw(),
                        mc.player.getPitch())
        );
    }

    public static void sendSequencedPacket(SequencedPacketCreator packetCreator) {
        mc.interactionManager.sendSequencedPacket(mc.world, packetCreator);
    }

    public boolean auraCheck() {
        if (!auraOnly.getValue()) return true;
        AttackAura hitAura = AttackAura.get();
        return hitAura != null && hitAura.isEnabled() && AttackAura.target != null;
    }
}
