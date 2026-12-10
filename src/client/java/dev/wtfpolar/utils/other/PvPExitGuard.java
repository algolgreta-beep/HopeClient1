package dev.wtfpolar.utils.other;

import dev.wtfpolar.mixin.BossBarHudAccessor;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.text.Text;

import java.util.Locale;
import java.util.Set;


public final class PvPExitGuard {
    private static final MinecraftClient CLIENT = MinecraftClient.getInstance();
    private static final String[] BOSS_BAR_KEYWORDS = {"pvp", "пвп", "combat", "в бою"};
    private static final Set<String> EXIT_COMMANDS = Set.of(
            "hub", "spawn", "lobby", "home", "warp", "rtp", "tpa", "tpahere", "tpaccept",
            "back", "leave", "l", "logout", "server", "kill", "suicide");
    private static boolean sendingConfirmedCommand;
    private static volatile boolean suppressed;

    private PvPExitGuard() {}

    public static void setSuppressed(boolean value) {
        suppressed = value;
    }

    public static boolean inCombat() {
        if (CLIENT.player == null || CLIENT.world == null || CLIENT.isInSingleplayer()) {
            return false;
        }

        for (ClientBossBar bossBar :
                ((BossBarHudAccessor) CLIENT.inGameHud.getBossBarHud()).getBossBars().values()) {
            String name = bossBar.getName().getString()
                    .replaceAll("(?i)§[0-9a-fk-or]", "")
                    .toLowerCase(Locale.ROOT);
            for (String keyword : BOSS_BAR_KEYWORDS) {
                if (name.contains(keyword)) {
                    return true;
                }
            }
        }

        return false;
    }


    public static boolean confirmCommand(ClientPlayNetworkHandler handler, String command) {
        if (suppressed || sendingConfirmedCommand || command == null || !inCombat()) {
            return false;
        }

        String normalized = command.strip();
        if (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        String name = normalized.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        int colon = name.indexOf(':');
        if (colon >= 0) {
            name = name.substring(colon + 1);
        }
        if (!EXIT_COMMANDS.contains(name)) {
            return false;
        }

        String confirmedCommand = normalized;

        CLIENT.send(() -> {
            if (CLIENT.getNetworkHandler() != handler || CLIENT.player == null
                    || CLIENT.currentScreen instanceof ConfirmScreen) {
                return;
            }
            showConfirmation(
                    "Выполнить /" + confirmedCommand + " во время PvP?",
                    "Всё равно выполнить",
                    () -> {
                        sendingConfirmedCommand = true;
                        try {
                            handler.sendChatCommand(confirmedCommand);
                        } finally {
                            sendingConfirmedCommand = false;
                        }
                    });
        });
        return true;
    }

    public static void confirmDisconnect(Runnable disconnect) {
        if (suppressed || !inCombat()) {
            disconnect.run();
            return;
        }
        showConfirmation("Выйти с сервера во время PvP?", "Всё равно выйти", disconnect);
    }

    private static void showConfirmation(String question, String confirmText, Runnable action) {
        Screen parent = CLIENT.currentScreen;
        ClientPlayNetworkHandler handler = CLIENT.getNetworkHandler();
        CLIENT.setScreen(new ConfirmScreen(
                confirmed -> {
                    if (CLIENT.getNetworkHandler() != handler || CLIENT.player == null) {
                        CLIENT.setScreen(null);
                        return;
                    }
                    CLIENT.setScreen(parent);
                    if (confirmed) {
                        action.run();
                    }
                },
                Text.literal("Активен режим PvP"),
                Text.literal(question + " Вы можете погибнуть и потерять вещи."),
                Text.literal(confirmText),
                Text.literal("Отмена")));
    }
}
