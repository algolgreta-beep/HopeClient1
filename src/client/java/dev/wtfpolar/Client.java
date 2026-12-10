package dev.wtfpolar;

import net.fabricmc.api.ClientModInitializer;
import dev.wtfpolar.command.CommandManager;
import dev.wtfpolar.config.ConfigManager;
import dev.wtfpolar.friend.FriendManager;
import dev.wtfpolar.inventorypreset.InventoryPresetManager;
import dev.wtfpolar.manager.GuiManager;
import dev.wtfpolar.manager.events.orbit.EventBus;
import dev.wtfpolar.manager.rotation.ComponentManager;
import dev.wtfpolar.module.api.ModuleManager;
import dev.wtfpolar.screen.DropdownScreen;
import dev.wtfpolar.screen.Menu;

import dev.wtfpolar.utils.render.Render2D;
import dev.wtfpolar.utils.render.font.FontInitializer;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.experimental.FieldDefaults;

import java.lang.invoke.MethodHandles;

@Getter
@Accessors(fluent = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Client implements ClientModInitializer {

    public static Client get;

    public static Client get() {
        return Client.get;
    }

    @Getter
    private static final EventBus eventHandler = EventBus.threadSafe();

    public void start() {
        eventHandler.registerLambdaFactory("", (lookupInMethod,
                                                klass) -> (MethodHandles.Lookup) lookupInMethod.invoke(null, klass, MethodHandles.lookup()));

        FontInitializer.register();
    }

    private ModuleManager moduleManager;
    private Render2D render2D;
    private Menu clickGuiScreen;
    private ComponentManager componentManager;
    private CommandManager commandManager;
    private ConfigManager configManager;
    private FriendManager friendManager;
    private InventoryPresetManager inventoryPresetManager;
    public static String build = "5.0";
    private GuiManager guiManager;

    private dev.wtfpolar.recorder.PlayerRecorder playerRecorder;

    @Override
    public void onInitializeClient() {

        boolean compatibility = net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()
                || Client.class.getResource("/assets/client/compatibility-mode") != null;
        if (!compatibility && !dev.wtfpolar.utils.security.AnalysisToolNotice.start()) return;

        // наша лицензия (hopeguard): без валидного ключа клиент не стартует.
        // пока ENFORCE выключен - не мешает, включить после деплоя сервера лицензий.
        if (!compatibility && dev.hope.guard.License.ENFORCE && !dev.hope.guard.License.check()) {
            System.out.println("[Hope] Лицензия не подтверждена, запуск остановлен");
            return;
        }

        System.out.print("Вход");

        get = this;

        System.out.println("[Apple] Using original TLauncher Baritone API 1.17.0");

        if (!compatibility) dev.wtfpolar.utils.security.RuntimeShield.start();

        dev.wtfpolar.lang.Lang.init();

        start();

        this.configManager = new ConfigManager();
        this.configManager.setup();

        this.friendManager = new FriendManager();
        this.friendManager.init();

        this.inventoryPresetManager = new InventoryPresetManager();
        this.inventoryPresetManager.init();

        this.moduleManager = new ModuleManager();
        this.moduleManager.init();

        dev.wtfpolar.cosmetic.SiteCosmetics.init();

        dev.wtfpolar.cloud.CloudBridge.start();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(
                client -> dev.wtfpolar.cloud.CloudConfigs.tick());

        dev.wtfpolar.cosmetic.AccountLink.checkAsync();
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
            if (entityRenderer instanceof net.minecraft.client.render.entity.PlayerEntityRenderer playerRenderer) {
                registrationHelper.register(new dev.wtfpolar.cosmetic.CosmeticFeatureRenderer(playerRenderer));
            }
        });

        dev.wtfpolar.autobuy.items.BuyItems.init();
        dev.wtfpolar.autobuy.BuyConfig.load();

        try {
            dev.wtfpolar.media.MediaScreen.get().init();
        } catch (Throwable ignored) {
        }

        this.componentManager = new ComponentManager();
        this.componentManager.init();

        this.commandManager = new CommandManager();
        this.commandManager.init();

        this.configManager.init();

        this.guiManager = new GuiManager();
        this.guiManager.init();

        this.playerRecorder = new dev.wtfpolar.recorder.PlayerRecorder();

        this.render2D = new Render2D();
        this.clickGuiScreen = new DropdownScreen();

        Menu.selectedTheme = guiManager.getCurrentTheme();
        Menu.preSelectedTheme = guiManager.getCurrentTheme();

        dev.wtfpolar.overlay.OverlayHud.init();

        dev.wtfpolar.utils.discord.DiscordPresence.start();

        Runtime.getRuntime().addShutdownHook(new Thread(this::unload));
    }

    public void unload() {
        dev.wtfpolar.utils.discord.DiscordPresence.stop();
        if (configManager != null) {
            configManager.autoSave();
        }
    }

}
