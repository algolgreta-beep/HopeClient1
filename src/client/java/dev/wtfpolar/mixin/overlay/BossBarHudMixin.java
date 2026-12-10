package dev.wtfpolar.mixin.overlay;

import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.ClientBossBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BossBarHud.class)
public interface BossBarHudMixin {
   @Accessor("bossBars")
   Map<UUID, ClientBossBar> getEvents();
}
