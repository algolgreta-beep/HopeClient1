package dev.wtfpolar.screen;

import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.item.Item;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import dev.wtfpolar.Client;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.mixin.HandledScreenAccessor;
import dev.wtfpolar.utils.math.ChatUtils;

public final class AnarchyFinder {
    private static final int[] MODES={1,2,3,5,10};
    private static final Pattern ONLINE=Pattern.compile("(?iu)(?:Онлайн(?: режима)?|Игроков)\\s*[:»]\\s*(\\d+)");
    private static final Pattern ANARCHY=Pattern.compile("(?iu)Анархия\\s*[-#]\\s*(\\d+)");
    private static AnarchyFinder instance;
    private final MinecraftClient mc=MinecraftClient.getInstance();
    private final List<Result> results=new ArrayList<>();
    private enum Phase { SELECT_MODE, SELECT_TYPE, COLLECT }
    private record Result(int mode,int number,int online) { }
    private boolean active;
    private int modeIndex;
    private Phase phase;
    private long nextAction,deadline;
    private int selectionSyncId,selectionRevision;

    private AnarchyFinder() {Client.eventHandler().subscribe(this);}
    private static AnarchyFinder get() {if(instance==null)instance=new AnarchyFinder();return instance;}
    private static String clean(String text) {return text.replaceAll("§.","").strip();}
    private static boolean selectionMenu(HandledScreen<?> screen) {
        String title=clean(screen.getTitle().getString()).toLowerCase(Locale.ROOT);
        if(title.contains("выберите режим")||title.contains("выберите тип режима")
                ||title.contains("выберите анархи")||title.contains("выберите сервер"))return true;
        var finder=get();
        if(screen instanceof GenericContainerScreen container) {
            int modes=0;
            for(int mode:MODES)if(finder.hasMode(container,mode))modes++;
            return modes>=2;
        }
        return false;
    }
    public static ButtonWidget createButton(HandledScreen<?> screen,Consumer<ButtonWidget> add) {
        var finder=get();
        var button=ButtonWidget.builder(Text.literal("Найти анархию"),b->finder.toggle())
            .dimensions(0,0,100,20).build();
        button.setTooltip(Tooltip.of(Text.literal("Поиск минимального онлайна среди х1, х2, х3, х5 и х10")));
        updateButton(screen,button);add.accept(button);return button;
    }
    public static void updateButton(HandledScreen<?> screen,ButtonWidget button) {
        button.visible=screen instanceof GenericContainerScreen&&selectionMenu(screen);
        button.active=button.visible;
        var bounds=(HandledScreenAccessor)screen;
        button.setX(Math.min(screen.width-102,bounds.getScreenX()+bounds.getBackgroundWidth()+5));
        button.setY(bounds.getScreenY()+72);
        button.setMessage(Text.literal(get().active?"Остановить поиск":"Найти анархию"));
    }
    private void toggle() {
        if(active) {stop("Поиск анархии остановлен");return;}
        var buy=dev.wtfpolar.module.impl.utils.DeltaAutoBuy.get();
        if(buy!=null&&buy.isEnabled())buy.setEnabled(false);
        active=true;modeIndex=0;results.clear();phase=Phase.SELECT_MODE;
        nextAction=0;deadline=System.currentTimeMillis()+10000;
        ChatUtils.addChatMessage("§7[Apple] §fИщу анархию с минимальным онлайном…");
    }
    private void stop(String message) {active=false;ChatUtils.addChatMessage("§7[Apple] §f"+message);}
    private void advance(Phase next,long now) {phase=next;nextAction=now+700;deadline=now+10000;}
    @EventHandler public void onTick(EventTick event) {
        if(!active)return;
        if(mc.player==null||mc.world==null||mc.interactionManager==null) {active=false;return;}
        long now=System.currentTimeMillis();
        if(now>deadline) {stop("Не удалось прочитать список анархий для х"+MODES[modeIndex]+". Поиск остановлен");return;}
        if(now<nextAction)return;
        if(mc.currentScreen==null)return;
        if(!(mc.currentScreen instanceof GenericContainerScreen screen)) {stop("Открыто другое окно — поиск остановлен");return;}
        if(!selectionMenu(screen)) {stop("Открыто другое меню — поиск остановлен");return;}
        switch(phase) {
            case SELECT_MODE -> {
                if(hasMode(screen,MODES[modeIndex]))advance(Phase.SELECT_TYPE,now);
                else if(clickNamed(screen,"Анархия 1.21.11"))advance(Phase.SELECT_TYPE,now);
            }
            case SELECT_TYPE -> {
                if(clickMode(screen,MODES[modeIndex]))advance(Phase.COLLECT,now);
            }
            case COLLECT -> collect(screen,now);
        }
    }
    private int topSlots(GenericContainerScreen screen) {return Math.max(0,screen.getScreenHandler().slots.size()-36);}
    private boolean modeName(String name,int mode) {
        return Pattern.compile("(?iu)(?<![\\p{L}\\d])[хx×]\\s*"+mode+"(?!\\d)").matcher(clean(name)).find();
    }
    private boolean hasMode(GenericContainerScreen screen,int mode) {
        for(int i=0;i<topSlots(screen);i++)if(modeName(screen.getScreenHandler().getSlot(i).getStack().getName().getString(),mode))return true;
        return false;
    }
    private void click(GenericContainerScreen screen,int slot) {
        if(mc.player.currentScreenHandler==screen.getScreenHandler())
            mc.interactionManager.clickSlot(screen.getScreenHandler().syncId,slot,0,SlotActionType.PICKUP,mc.player);
    }
    private boolean clickNamed(GenericContainerScreen screen,String text) {
        for(int i=0;i<topSlots(screen);i++) {
            var slot=screen.getScreenHandler().getSlot(i);
            if(clean(slot.getStack().getName().getString()).contains(text)) {click(screen,slot.id);return true;}
        }
        return false;
    }
    private boolean clickMode(GenericContainerScreen screen,int mode) {
        for(int i=0;i<topSlots(screen);i++) {
            var slot=screen.getScreenHandler().getSlot(i);
            if(modeName(slot.getStack().getName().getString(),mode)) {
                selectionSyncId=screen.getScreenHandler().syncId;
                selectionRevision=screen.getScreenHandler().getRevision();
                click(screen,slot.id);return true;
            }
        }
        return false;
    }
    private void collect(GenericContainerScreen screen,long now) {
        Result best=null;
        boolean selected=screen.getScreenHandler().syncId!=selectionSyncId
            ||screen.getScreenHandler().getRevision()!=selectionRevision;
        for(int i=0;i<topSlots(screen);i++) {
            var stack=screen.getScreenHandler().getSlot(i).getStack();
            if(stack.hasGlint()&&modeName(stack.getName().getString(),MODES[modeIndex]))selected=true;
            var an=ANARCHY.matcher(clean(stack.getName().getString()));
            if(!an.find())continue;
            int number;
            try {number=Integer.parseInt(an.group(1));}catch(NumberFormatException ignored) {continue;}
            for(var line:stack.getTooltip(Item.TooltipContext.DEFAULT,mc.player,TooltipType.BASIC)) {
                var online=ONLINE.matcher(clean(line.getString()));
                if(online.find()) {
                    try {
                        int count=Integer.parseInt(online.group(1));
                        if(best==null||count<best.online)best=new Result(MODES[modeIndex],number,count);
                    }catch(NumberFormatException ignored) { }
                    break;
                }
            }
        }
        if(!selected||best==null)return;
        results.add(best);
        ChatUtils.addChatMessage("§7[Apple] §fх"+best.mode+" §7— анархия §a"+best.number+"§7, онлайн §a"+best.online);
        if(++modeIndex<MODES.length) {advance(Phase.SELECT_TYPE,now);return;}
        active=false;
        var result=results.stream().min(Comparator.comparingInt(Result::online)).orElseThrow();
        mc.player.closeHandledScreen();
        mc.player.networkHandler.sendChatCommand("an"+result.number);
        ChatUtils.addChatMessage("§7[Apple] §fПодключаюсь к анархии §a"+result.number+"§7 (х"+result.mode+", онлайн "+result.online+")");
    }
}
