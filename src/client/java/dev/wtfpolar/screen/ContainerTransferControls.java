package dev.wtfpolar.screen;

import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ShulkerBoxScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import dev.wtfpolar.mixin.HandledScreenAccessor;

public final class ContainerTransferControls {
    private final HandledScreen<?> screen;
    private final int containerSize;
    private final ButtonWidget fold, take, drop;

    public static ContainerTransferControls create(HandledScreen<?> screen, Consumer<ButtonWidget> add) {
        var handler=screen.getScreenHandler();
        int size=handler instanceof GenericContainerScreenHandler chest ? chest.getRows()*9
            : handler instanceof ShulkerBoxScreenHandler ? 27 : 0;
        return size==0 ? null : new ContainerTransferControls(screen,size,add);
    }

    private ContainerTransferControls(HandledScreen<?> screen,int size,Consumer<ButtonWidget> add) {
        this.screen=screen;
        this.containerSize=size;
        fold=ButtonWidget.builder(Text.literal("Сложить"),b->move(true,false)).dimensions(0,0,100,20).build();
        take=ButtonWidget.builder(Text.literal("Забрать"),b->move(false,false)).dimensions(0,0,100,20).build();
        drop=ButtonWidget.builder(Text.literal("Выкинуть"),b->move(false,true)).dimensions(0,0,100,20).build();
        add.accept(fold);add.accept(take);add.accept(drop);
        update();
    }

    public void update() {
        boolean auction=screen instanceof net.minecraft.client.gui.screen.ingame.GenericContainerScreen container
            &&dev.wtfpolar.module.impl.utils.DeltaAutoBuy.isAuction(container);
        for(var button:java.util.List.of(fold,take,drop))button.visible=!auction;
        if(auction)return;
        var bounds=(HandledScreenAccessor)screen;
        int x=(screen.width+bounds.getBackgroundWidth())/2+5;
        int y=(screen.height-bounds.getBackgroundHeight())/2;
        fold.setX(x);fold.setY(y);
        take.setX(x);take.setY(y+24);
        drop.setX(x);drop.setY(y+48);
        var slots=screen.getScreenHandler().slots;
        fold.active=slots.subList(containerSize,slots.size()).stream().anyMatch(slot->slot.hasStack());
        boolean containsItems=slots.subList(0,containerSize).stream().anyMatch(slot->slot.hasStack());
        take.active=containsItems;
        drop.active=containsItems;
    }

    private void move(boolean fromPlayer,boolean throwStacks) {
        var mc=MinecraftClient.getInstance();
        var handler=screen.getScreenHandler();
        if(mc.player==null||mc.interactionManager==null||mc.currentScreen!=screen
            ||mc.player.currentScreenHandler!=handler)return;
        int start=fromPlayer?containerSize:0;
        int end=fromPlayer?handler.slots.size():containerSize;
        for(int i=start;i<end;i++) {
            var slot=handler.slots.get(i);
            if(slot.hasStack())mc.interactionManager.clickSlot(handler.syncId,slot.id,
                throwStacks?1:0,throwStacks?SlotActionType.THROW:SlotActionType.QUICK_MOVE,mc.player);
        }
    }
}
