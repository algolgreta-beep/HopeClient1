package dev.wtfpolar.mixin;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.event.events.ChatEvent;
import dev.wtfpolar.Client;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatScreen.class)
public class ChatScreenMixin {

    @Inject(method = "sendMessage", at = @At("HEAD"), cancellable = true)
    private void interceptMessage(String message, boolean addToHistory, CallbackInfo ci) {
        if (message.isEmpty()) return;

        if (message.charAt(0) == '#') {

            try {
                IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
                if (baritone != null) {
                    ChatEvent event = new ChatEvent(message);
                    baritone.getGameEventHandler().onSendChatMessage(event);
                    if (event.isCancelled()) {
                        ci.cancel();
                        if (addToHistory) {
                            MinecraftClient.getInstance().inGameHud.getChatHud().addToMessageHistory(message);
                        }
                        return;
                    }

                    baritone.getCommandManager().execute(message.substring(1).trim());
                    ci.cancel();
                    if (addToHistory) {
                        MinecraftClient.getInstance().inGameHud.getChatHud().addToMessageHistory(message);
                    }
                    return;
                }
            } catch (Throwable ignored) {

            }
        }

        char prefix = Client.get().commandManager().getPrefix();
        if (message.charAt(0) != prefix) return;
        ci.cancel();

        if (addToHistory) {
            MinecraftClient.getInstance().inGameHud.getChatHud().addToMessageHistory(message);
        }
        Client.get().commandManager().handleMessage(message);
    }
}
