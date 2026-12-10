package dev.wtfpolar.module.impl.render.hmi;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import dev.wtfpolar.module.impl.render.SwingAnimation;

public final class HmiBridge {
    private HmiBridge() {}

    public static boolean isActive() {
        SwingAnimation swing = SwingAnimation.instance;
        MinecraftClient mc = MinecraftClient.getInstance();
        return swing != null && swing.isEnabled() && swing.swingMode.is("HMI")
                && swing.auraCheck() && mc.player != null
                && FabricLoader.getInstance().isModLoaded("holdmyitems");
    }
}
