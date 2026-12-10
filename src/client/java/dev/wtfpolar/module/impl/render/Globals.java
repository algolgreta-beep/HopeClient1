package dev.wtfpolar.module.impl.render;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.cosmetic.SiteCosmetics;
import dev.wtfpolar.utils.irc.IrcChat;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.render.Draw;
import dev.wtfpolar.cosmetic.AccountLink;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.ButtonSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.voice.VoiceChat;
import dev.wtfpolar.utils.render.font.Fonts;
import org.lwjgl.glfw.GLFW;

@ModuleInfo(name = "Globals", desc = "Глобальные функции: IRC, косметика, метки читеров", category = Category.RENDER)
public class Globals extends Module {

    private static Globals instance;

    public final BooleanSetting irc;
    public final BooleanSetting cosmetics = new BooleanSetting(this, "Показывать косметику юзерам", true);
    public final BooleanSetting logoAboveUsers = new BooleanSetting(this, "Лого над юзерами чита", true);
    public final BooleanSetting voice = new BooleanSetting(this, "Голосовой чат", false)
            .onAction(() -> { if (!this.voice.getValue()) VoiceChat.get().stop(); });
    public final ModeSetting microphone = new ModeSetting(this, "Микрофон", VoiceChat.deviceNames(true))
            .setVisible(() -> voice.getValue());
    public final ModeSetting voiceOutput = new ModeSetting(this, "Устройство вывода", VoiceChat.deviceNames(false))
            .setVisible(() -> voice.getValue());
    public final BindSetting microphoneBind = new BindSetting(this, "Говорить (удерживать)", GLFW.GLFW_KEY_V, false)
            .setVisible(() -> voice.getValue());
    public final SliderSetting voiceVolume = new SliderSetting(this, "Громкость голосов", 80, 0, 100, 1)
            .setVisible(() -> voice.getValue());
    public final ButtonSetting refreshAudio = new ButtonSetting(this, "Обновить устройства звука", this::refreshAudioDevices)
            .setVisible(() -> voice.getValue());

    private static final Identifier GLOBALS_LOGO = Identifier.of("client", "textures/menu/logo.png");

    public Globals() {
        instance = this;
        irc = new BooleanSetting(this, "Включить IRC", false);
        irc.onAction(() -> IrcChat.get().setEnabled(irc.getValue()));
    }

    public static Globals get() {
        return instance;
    }

    @Override
    protected void onEnable() {
        if (irc.getValue()) IrcChat.get().setEnabled(true);
    }

    @Override
    protected void onDisable() {
        IrcChat.get().setEnabled(false);
        VoiceChat.get().stop();
    }

    private void refreshAudioDevices() {
        microphone.values = java.util.List.of(VoiceChat.deviceNames(true));
        voiceOutput.values = java.util.List.of(VoiceChat.deviceNames(false));
        if (!microphone.values.contains(microphone.getValue())) microphone.set(VoiceChat.DEFAULT_DEVICE);
        if (!voiceOutput.values.contains(voiceOutput.getValue())) voiceOutput.set(VoiceChat.DEFAULT_DEVICE);
        VoiceChat.get().stop();
    }

    @EventHandler
    public void onVoiceTick(EventTick event) {
        boolean active = voice.getValue() && mc.player != null && mc.world != null;
        if (!active) { VoiceChat.get().stop(); return; }
        int key = microphoneBind.getValue();
        long window = mc.getWindow().getHandle();
        boolean held = mc.currentScreen == null && GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE
                && key > 0 && key <= GLFW.GLFW_KEY_LAST && GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
        String endpoint = SiteCosmetics.API.replace("https://", "wss://").replace("http://", "ws://") + "/api/voice/ws";
        VoiceChat.get().update(new VoiceChat.Config(endpoint, AccountLink.token(), microphone.getValue(), voiceOutput.getValue()),
                true, held, voiceVolume.getValue() / 100F);
    }

    @EventHandler
    public void onVoiceWorldLoad(WorldLoadEvent event) { VoiceChat.get().stop(); }

    @EventHandler
    public void onVoiceDisplay(EventDisplay event) {
        if (!voice.getValue() || mc.player == null) return;
        String status = VoiceChat.get().status();
        float right = mc.getWindow().getFramebufferWidth() / 2F - 8;
        float y = 10;
        Fonts.sf_regular.draw(status, right - Fonts.sf_regular.getWidth(status, 7), y, 7, 0xFFE0E6EF);
        for (String name : VoiceChat.get().speakers()) {
            y += 11;
            String label = "Говорит: " + name;
            Fonts.sf_regular.draw(label, right - Fonts.sf_regular.getWidth(label, 7), y, 7, 0xFF80DFAE);
        }
    }

    public static boolean cosmeticsAllowed() {
        Globals g = instance;
        return g == null || g.cosmetics.getValue();
    }

    public static boolean logoAllowed(java.util.UUID uuid) {
        Globals g = instance;
        if (g == null || !g.isEnabled() || !g.logoAboveUsers.getValue()) return false;
        return (mc.player != null && uuid.equals(mc.player.getUuid()))
                || !SiteCosmetics.of(uuid).isEmpty()
                || (mc.getNetworkHandler() != null && mc.getNetworkHandler().getPlayerListEntry(uuid) != null
                    && SiteCosmetics.isAppleUser(mc.getNetworkHandler().getPlayerListEntry(uuid).getProfile().name()));
    }
}
