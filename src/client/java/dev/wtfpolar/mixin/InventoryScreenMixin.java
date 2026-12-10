package dev.wtfpolar.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.wtfpolar.Client;
import dev.wtfpolar.module.impl.player.LockSlot;

@Mixin(InventoryScreen.class)
public class InventoryScreenMixin {

    @Unique private static final int BTN_W = 100;
    @Unique private static final int BTN_H = 20;

    @Unique private static final long ARM_MS = 3000L;

    @Unique private int btnX, btnY;
    @Unique private boolean hovered = false;
    @Unique private long armedAt = 0L;

    @Unique
    private boolean isArmed() {
        return System.currentTimeMillis() - armedAt < ARM_MS;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void onRender(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        InventoryScreen self = (InventoryScreen) (Object) this;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;

        int screenX = ((HandledScreenAccessor) self).getScreenX();
        int screenY = ((HandledScreenAccessor) self).getScreenY();

        btnX = (self.width - BTN_W) / 2;
        btnY = screenY - 24;

        hovered = mouseX >= btnX && mouseX <= btnX + BTN_W
                && mouseY >= btnY && mouseY <= btnY + BTN_H;

        boolean armed = isArmed();
        int bg = armed ? (hovered ? 0xFFDD4444 : 0xFFAA2222)
                : (hovered ? 0xFFCC3333 : 0xFF882222);
        ctx.fill(btnX, btnY, btnX + BTN_W, btnY + BTN_H, bg);

        String label = armed ? "Точно? Жми ещё!" : "Выкинуть всё";
        int textW = mc.textRenderer.getWidth(label);
        int textX = btnX + (BTN_W - textW) / 2;
        int textY = btnY + (BTN_H - mc.textRenderer.fontHeight) / 2 + 1;
        ctx.drawText(mc.textRenderer, label, textX, textY, 0xFFFFFFFF, false);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(Click click, CallbackInfoReturnable<Boolean> cir) {
        if (click.button() != 0) return;
        if (!hovered) {
            armedAt = 0L;
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.interactionManager == null) return;

        if (!isArmed()) {
            armedAt = System.currentTimeMillis();
            cir.setReturnValue(true);
            cir.cancel();
            return;
        }
        armedAt = 0L;

        int syncId = mc.player.currentScreenHandler.syncId;
        int slotCount = mc.player.currentScreenHandler.slots.size();
        LockSlot lockSlot = Client.get().moduleManager().get(LockSlot.class);

        for (int i = 0; i < slotCount; i++) {

            if ((i >= 5 && i <= 8) || i == 45) continue;
            if (mc.player.currentScreenHandler.slots.get(i).hasStack()
                    && (lockSlot == null || !lockSlot.isDropProtected(
                    mc.player.currentScreenHandler.slots.get(i).getStack(),
                    toInventorySlot(i)))) {
                mc.interactionManager.clickSlot(syncId, i, 1, SlotActionType.THROW, mc.player);
            }
        }

        cir.setReturnValue(true);
        cir.cancel();
    }

    @Unique
    private static int toInventorySlot(int screenSlot) {
        if (screenSlot >= 36 && screenSlot <= 44) return screenSlot - 36;
        if (screenSlot >= 9 && screenSlot <= 35) return screenSlot;
        return -1;
    }
}
