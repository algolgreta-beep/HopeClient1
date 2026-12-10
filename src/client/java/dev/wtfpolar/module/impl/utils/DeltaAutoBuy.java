package dev.wtfpolar.module.impl.utils;

import java.util.*;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Item;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import dev.wtfpolar.autobuy.delta.*;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.*;
import dev.wtfpolar.module.api.settings.impl.*;
import dev.wtfpolar.screen.AppleAutoBuyScreen;

@ModuleInfo(name="Auto Buy",desc="Каталог, автопокупка и парсер цен",category=Category.PVE)
public final class DeltaAutoBuy extends dev.wtfpolar.module.api.Module {
    public final ModeSetting server=new ModeSetting(this,"Сервер","SP","FT");
    public final BooleanSetting antiAfk=new BooleanSetting(this,"Анти-AFK",true);
    public final BooleanSetting swapAnarchy=new BooleanSetting(this,"Смена анархий (FT)",true);
    public final StringSetting anarchies=new StringSetting(this,"Анархии","220,221,213,105");
    public final ButtonSetting editor=new ButtonSetting(this,"Открыть AutoBuy",()->mc.setScreen(new AppleAutoBuyScreen(mc.currentScreen)));
    public final BooleanSetting humanization=new BooleanSetting(this,"Хуманизация",true);
    public final BooleanSetting relist=new BooleanSetting(this,"Авто-перевыставление вещей",false);
    public final SliderSetting buyDelayMin=new SliderSetting(this,"Покупка: минимум (мс)",350,100,3000,10);
    public final SliderSetting buyDelayMax=new SliderSetting(this,"Покупка: максимум (мс)",950,100,3000,10);
    public final SliderSetting parserDelayMin=new SliderSetting(this,"Парсер: минимум (мс)",250,100,6000,10);
    public final SliderSetting parserDelayMax=new SliderSetting(this,"Парсер: максимум (мс)",450,100,6000,10);
    public final SliderSetting refreshDelay=new SliderSetting(this,"Обновление аукциона (мс)",250,100,3000,10);
    public final SliderSetting parsePercent=new SliderSetting(this,"Цена от рынка (%)",85,10,100,1);
    public final List<PurchaseHistory.Purchase> history=PurchaseHistory.load();
    public final Map<AutoBuyEntry,Double> market=new EnumMap<>(AutoBuyEntry.class);
    public String status="Ожидание аукциона";
    private long nextAction,pendingUntil,relistAt,nextPurchaseAt,serverPauseUntil;
    private long lastReportedBalance=-1,balanceLimit=-1,pendingBalanceBefore;
    private void updateBalance() {
        long reported=-1;
        var scoreboard=mc.world.getScoreboard();
        var sidebar=scoreboard.getObjectiveForSlot(net.minecraft.scoreboard.ScoreboardDisplaySlot.SIDEBAR);
        if(sidebar!=null)for(var entry:scoreboard.getScoreboardEntries(sidebar)) {
            var team=scoreboard.getScoreHolderTeam(entry.owner());
            String line=(team==null?"":team.getPrefix().getString())+entry.owner()+(team==null?"":team.getSuffix().getString());
            long parsed=AuctionBalance.parse(line);
            if(parsed>=0) {reported=parsed;break;}
        }
        if(reported!=lastReportedBalance)balanceLimit=reported;
        lastReportedBalance=reported;
    }
    private boolean canAfford(long total) {return total>0&&balanceLimit>=total;}
    public void clearHistory() {history.clear();PurchaseHistory.save(history);}
    private long nextCameraTurn,cameraTurnStarted;
    private float cameraBaseYaw,cameraBasePitch,cameraLastYaw,cameraLastPitch;
    private String queuedSearch,lastSearch;
    private int searchRetries;
    private long searchSentAt;
    private static void say(String text) {dev.wtfpolar.utils.math.ChatUtils.addChatMessage("§7[AutoBuy] "+text);}
    private boolean confirmationSent;
    private long randomDelay(SliderSetting first,SliderSetting second) {
        long a=Math.round(first.getValue()),b=Math.round(second.getValue());
        long low=Math.max(100,Math.min(6000,Math.min(a,b)));
        long high=Math.max(low,Math.min(6000,Math.max(a,b)));
        return java.util.concurrent.ThreadLocalRandom.current().nextLong(low,high+1);
    }
    private boolean usesHumanization() { return server.is("FT"); }
    private long buyPause() { return usesHumanization()?randomDelay(buyDelayMin,buyDelayMax):400L; }
    private long parserPause() { return usesHumanization()?randomDelay(parserDelayMin,parserDelayMax):300L; }
    private long loadPause() { return java.util.concurrent.ThreadLocalRandom.current().nextLong(120,251); }
    private Pending pending;
    private Watched watched;
    private long reactionAt;
    private record Watched(int syncId,int slot,AutoBuyEntry entry,ItemStack stack,long total) { }
    private long refreshPause() {
        long base=Math.round(refreshDelay.getValue());
        long jitter=usesHumanization()?Math.max(1,base/5):0;
        return Math.max(150,base+java.util.concurrent.ThreadLocalRandom.current().nextLong(-jitter,jitter+1));
    }
    private int historyBefore,parseIndex,parsePages;
    private long parseWait;
    private List<AutoBuyEntry> parseQueue=List.of();
    private boolean parsing;
    private double parseMinimum;
    private int relistStage;
    private record Pending(AutoBuyEntry entry,ItemStack stack,long total,String seller) { }

    public static DeltaAutoBuy get() { return dev.wtfpolar.utils.other.Instance.get(DeltaAutoBuy.class); }
    public DeltaAutoBuy() {
        for(var setting:List.of(humanization,buyDelayMin,buyDelayMax,parserDelayMin,parserDelayMax,refreshDelay,parsePercent))
            setting.setVisible(()->false);
        swapAnarchy.setVisible(()->server.is("FT"));
        anarchies.setVisible(()->server.is("FT")&&swapAnarchy.getValue());
        AutoBuyStore.ensureLoaded();
        try {int discount=Integer.parseInt(java.nio.file.Files.readString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("apple/autobuy-discount.txt")).strip());parsePercent.set((float)(100-Math.max(0,Math.min(90,discount))));}
        catch(Exception ignored) { }
    }
    @Override protected void onEnable() {
        lastReportedBalance=balanceLimit=-1;
        humanization.set(usesHumanization());
        buyDelayMin.set(350f);buyDelayMax.set(950f);
        parserDelayMin.set(250f);parserDelayMax.set(450f);refreshDelay.set(250f);
        AutoParser parser=AutoParser.get();if(parser!=null&&parser.isEnabled())parser.setEnabled(false);
        reset();status="Ожидание аукциона";
    }
    @Override protected void onDisable() { reset();status="Остановлено"; }
    private long nextSwap,swapDeadline;
    private int swapStage,swapTarget,swapTries;
    private long swapInterval() { return java.util.concurrent.ThreadLocalRandom.current().nextLong(203_000,210_001); }
    private int[] anarchyList() {
        return Arrays.stream((anarchies.getValue()==null?"":anarchies.getValue()).split("[^0-9]+"))
            .filter(v->!v.isEmpty()).mapToInt(v->{try{return Integer.parseInt(v);}catch(NumberFormatException e){return -1;}})
            .filter(v->v>0).toArray();
    }
    private int nextAnarchy(int current) {
        int[] list=anarchyList();if(list.length==0)return -1;
        for(int i=0;i<list.length;i++)if(list[i]==current)return list[(i+1)%list.length];
        return list[0];
    }
    private boolean tickAnarchySwap(long now) {
        if(!server.is("FT")||!swapAnarchy.getValue()||parsing||pending!=null) {swapStage=0;nextSwap=0;return false;}
        if(nextSwap==0) {nextSwap=now+swapInterval();return false;}
        int current=dev.wtfpolar.utils.math.ServerUtil.getAnarchy();
        switch(swapStage) {
            case 0 -> {
                if(now<nextSwap)return false;
                swapTarget=nextAnarchy(current);
                if(swapTarget<=0||swapTarget==current&&anarchyList().length<2) {nextSwap=now+swapInterval();return false;}
                watched=null;
                if(mc.currentScreen!=null)mc.player.closeHandledScreen();
                mc.player.networkHandler.sendChatCommand("an"+swapTarget);
                swapStage=1;swapTries=1;swapDeadline=now+8000;
                status="Перехожу на анархию "+swapTarget;
                say("§fПерехожу на анархию "+swapTarget);
                return true;
            }
            case 1 -> {
                if(current==swapTarget) {
                    swapStage=2;swapDeadline=now+5500+java.util.concurrent.ThreadLocalRandom.current().nextLong(0,1501);
                    status="На анархии "+swapTarget+", жду аукцион";
                } else if(now>swapDeadline) {
                    if(swapTries>=3) {say("§cНе зашёл на анархию "+swapTarget+", пробую следующую");swapTarget=nextAnarchy(swapTarget);swapTries=0;}
                    mc.player.networkHandler.sendChatCommand("an"+swapTarget);swapTries++;swapDeadline=now+8000;
                }
                return true;
            }
            case 2 -> {
                if(now<swapDeadline)return true;
                mc.player.networkHandler.sendChatCommand("ah");
                swapStage=3;swapTries=1;swapDeadline=now+4000;
                return true;
            }
            default -> {
                if(mc.currentScreen instanceof GenericContainerScreen) {
                    swapStage=0;nextSwap=now+swapInterval();nextAction=now+refreshPause();status="Ожидание аукциона";return false;
                }
                if(now>swapDeadline) {
                    if(swapTries>=3) {swapStage=0;nextSwap=now+swapInterval();status="Аукцион не открылся после смены анархии";return false;}
                    mc.player.networkHandler.sendChatCommand("ah");swapTries++;swapDeadline=now+4000;
                }
                return true;
            }
        }
    }
    private void reset() { swapStage=0;nextSwap=0;watched=null;pending=null;serverPauseUntil=0;parsing=false;parseQueue=List.of();nextAction=0;nextPurchaseAt=System.currentTimeMillis()+buyPause();queuedSearch=null;confirmationSent=false;relistStage=0;relistAt=System.currentTimeMillis()+30000;cameraTurnStarted=0;nextCameraTurn=0; }
    private void scheduleCameraTurn(long now) {
        cameraTurnStarted=0;
        nextCameraTurn=now+java.util.concurrent.ThreadLocalRandom.current().nextLong(20000,35001);
    }
    private void updateAntiAfk(long now) {
        if(!antiAfk.getValue()||!(mc.currentScreen instanceof GenericContainerScreen screen)||!isAuction(screen)) {
            cameraTurnStarted=0;nextCameraTurn=0;return;
        }
        if(nextCameraTurn==0) {scheduleCameraTurn(now);return;}
        if(cameraTurnStarted==0) {
            if(now<nextCameraTurn)return;
            cameraTurnStarted=now;
            cameraBaseYaw=cameraLastYaw=mc.player.getYaw();
            cameraBasePitch=cameraLastPitch=mc.player.getPitch();
        } else if(Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(mc.player.getYaw()-cameraLastYaw))>.1f
                ||Math.abs(mc.player.getPitch()-cameraLastPitch)>.1f) {
            scheduleCameraTurn(now);return;
        }
        float progress=Math.min(1f,(now-cameraTurnStarted)/2600f);
        double angle=progress*Math.PI*2;
        float offset=(float)((1-Math.cos(angle))*.5);
        cameraLastYaw=cameraBaseYaw+offset*6f;
        cameraLastPitch=net.minecraft.util.math.MathHelper.clamp(cameraBasePitch+offset*1.5f,-90,90);
        mc.player.setYaw(cameraLastYaw);mc.player.setPitch(cameraLastPitch);
        if(progress>=1f)scheduleCameraTurn(now);
    }
    public boolean buying() { return isEnabled()&&!parsing; }
    public void toggleBuying() {
        if(parsing) {stopParser();watched=null;nextAction=System.currentTimeMillis()+buyPause();status="Автопокупка включена";}
        else setEnabled(!isEnabled());
    }
    public void toggleParser() {
        if(parsing) {setEnabled(false);status="Парсер остановлен. AutoBuy выключен";}
        else startParser(Arrays.stream(AutoBuyEntry.values()).filter(AutoBuyEntry::enabled).toList());
    }
    public int parserDiscount() {return Math.round(100-parsePercent.getValue());}
    public void setParserDiscount(int discount) {
        parsePercent.set((float)(100-Math.max(0,Math.min(90,discount))));
        for(var entry:market.entrySet())entry.getKey().setPrice(AuctionPrice.discountedUnitPrice(entry.getValue(),parserDiscount()));
        AutoBuyStore.save();
        try {var path=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("apple/autobuy-discount.txt");java.nio.file.Files.createDirectories(path.getParent());java.nio.file.Files.writeString(path,Integer.toString(parserDiscount()));}
        catch(Exception e) {status="Не удалось сохранить скидку";}
    }
    public boolean parsing() { return parsing; }
    public void stopParser() { queuedSearch=null;parsing=false;parseQueue=List.of();status="Парсер остановлен"; }
    public void startParser(List<AutoBuyEntry> entries) {
        if(mc.player==null||mc.world==null) {status="Сначала зайди на сервер";return;}
        if(entries.isEmpty()) {status="Сначала выбери предметы";return;}
        if(!isEnabled())setEnabled(true);
        parserDelayMin.set(250f);parserDelayMax.set(450f);
        watched=null;pending=null;parsing=true;parseQueue=List.copyOf(entries);parseIndex=0;
        mc.setScreen(null);searchNext();
    }
    private void searchNext() {
        if(parseIndex>=parseQueue.size()) {String saved=AutoBuyStore.save();setEnabled(false);status="Парсер завершён. AutoBuy выключен. "+saved;say("§aПарсер завершён");return;}
        AutoBuyEntry entry=parseQueue.get(parseIndex);parseMinimum=Double.POSITIVE_INFINITY;parsePages=0;
        String query=entry.getDisplayName().replaceAll("\\[[^]]*]","").strip();
        queuedSearch=lastSearch="ah search "+query;searchRetries=0;
        parseWait=System.currentTimeMillis()+parserPause();nextAction=parseWait;
        status="Парсинг "+(parseIndex+1)+"/"+parseQueue.size()+": "+entry.getDisplayName();
    }
    public static long lotPrice(ItemStack stack) {
        for(var line:stack.getTooltip(Item.TooltipContext.DEFAULT,mc.player,TooltipType.BASIC)) {
            long value=AuctionPrice.parse(line.getString());if(value>0)return value;
        }
        return -1;
    }
    public static boolean isAuction(GenericContainerScreen screen) {
        String title=screen.getTitle().getString().replaceAll("§.","").toLowerCase(Locale.ROOT);
        if(title.contains("аукцион")||title.contains("auction"))return true;
        int slots=screen.getScreenHandler().slots.size()-36;
        if(slots<54)return false;
        String refresh=screen.getScreenHandler().getSlot(49).getStack().getName().getString().toLowerCase(Locale.ROOT);
        if(!refresh.contains("обнов"))return false;
        for(int i=0;i<45;i++)if(lotPrice(screen.getScreenHandler().getSlot(i).getStack())>0)return true;
        return false;
    }
    private static String seller(ItemStack stack) {
        for(var line:stack.getTooltip(Item.TooltipContext.DEFAULT,mc.player,TooltipType.BASIC)) {
            String text=line.getString().replaceAll("§.","");
            var match=java.util.regex.Pattern.compile("(?iu)(?:продавец|владелец|seller)\\s*[:»➜-]?\\s*([A-Za-z0-9_]{3,16})").matcher(text);
            if(match.find())return match.group(1);
        }
        return "Не указан";
    }
    private static int countInventory(ItemStack sample) {
        int count=0;for(int i=0;i<36;i++) {var s=mc.player.getInventory().getStack(i);if(s.isOf(sample.getItem())&&s.getName().equals(sample.getName()))count+=s.getCount();}
        return count;
    }
    private boolean hasSpace(ItemStack stack) {
        for(int i=0;i<36;i++) {var s=mc.player.getInventory().getStack(i);if(s.isEmpty()||(ItemStack.areItemsAndComponentsEqual(s,stack)&&s.getCount()+stack.getCount()<=s.getMaxCount()))return true;}
        return false;
    }
    private void click(GenericContainerScreen screen,int slot,SlotActionType action) {
        if(mc.player==null||mc.interactionManager==null||mc.currentScreen!=screen
                ||mc.player.currentScreenHandler!=screen.getScreenHandler())return;
        if(slot<0||slot>=screen.getScreenHandler().slots.size()-36)return;
        mc.interactionManager.clickSlot(screen.getScreenHandler().syncId,slot,0,action,mc.player);
        nextAction=System.currentTimeMillis()+150L;
    }
    private void parseTick(GenericContainerScreen screen,String title,long now) {
        if(now<parseWait)return;
        if(!isAuction(screen)&&!title.contains("поиск")) {
            if(now>parseWait+4000)searchFailed(now);return;
        }
        AutoBuyEntry entry=parseQueue.get(parseIndex);int top=Math.min(45,screen.getScreenHandler().slots.size()-36);
        int lots=0;for(int i=0;i<top;i++)if(lotPrice(screen.getScreenHandler().getSlot(i).getStack())>0)lots++;
        if(lots==0&&now<searchSentAt+1500) {parseWait=now+60;return;}
        for(int i=0;i<top;i++) {ItemStack stack=screen.getScreenHandler().getSlot(i).getStack();
            if(!stack.isEmpty()&&sameCatalogName(entry.getDisplayName(),stack.getName().getString())&&entry.matches(stack)) {
                long total=lotPrice(stack);if(total>0)parseMinimum=Math.min(parseMinimum,total/(double)stack.getCount());
            }}
        if(++parsePages<3&&lots>=top&&screen.getScreenHandler().slots.size()-36>49) {
            click(screen,49,SlotActionType.PICKUP);parseWait=now+parserPause();nextAction=parseWait;searchSentAt=now;return;
        }
        if(Double.isFinite(parseMinimum)) {
            market.put(entry,parseMinimum);entry.setPrice(AuctionPrice.discountedUnitPrice(parseMinimum,parserDiscount()));
            dev.wtfpolar.utils.math.ChatUtils.addChatMessage("§7[AutoBuy] §f"+entry.getDisplayName()
                +" §7→ §a"+String.format(Locale.US,"%,d",(long)entry.maxUnitPrice())+" $/шт."
                +" §7(рынок: "+String.format(Locale.US,"%,.0f",parseMinimum)+" $, скидка "+parserDiscount()+"%)");
        } else {
            dev.wtfpolar.utils.math.ChatUtils.addChatMessage("§7[AutoBuy] §f"+entry.getDisplayName()+" §7— лотов нет, цена оставлена прежней");
        }
        parseIndex++;searchNext();
    }
    private void searchFailed(long now) {
        AutoBuyEntry entry=parseQueue.get(parseIndex);
        if(searchRetries<2&&lastSearch!=null) {
            searchRetries++;queuedSearch=lastSearch;parseWait=now+parserPause();nextAction=parseWait;
            status="Аукцион не открылся, повтор "+searchRetries+": "+entry.getDisplayName();
            return;
        }
        say("§f"+entry.getDisplayName()+" §c— аукцион не открылся, пропускаю");
        parseIndex++;searchNext();
    }
    private static boolean sameCatalogName(String expected,String actual) {
        return catalogName(expected).equals(catalogName(actual));
    }
    private static String catalogName(String text) {
        return text.replaceAll("§.","").replaceAll("\\[[^]]*]","")
            .replace('ё','е').replace('Ё','Е').strip().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT);
    }
    @EventHandler public void onTick(EventTick event) {
        if(mc.player==null||mc.world==null||mc.interactionManager==null) {reset();return;}
        long now=System.currentTimeMillis();
        updateBalance();
        updateAntiAfk(now);
        if(now<serverPauseUntil)return;
        if(tickAnarchySwap(now))return;
        if(pending!=null) {
            if(countInventory(pending.stack)>=historyBefore+pending.stack.getCount()) {
                if(balanceLimit>=0)balanceLimit=Math.min(balanceLimit,Math.max(0,pendingBalanceBefore-pending.total));
                history.add(0,PurchaseHistory.capture(pending.stack,pending.total,pending.seller));
                if(history.size()>100)history.removeLast();PurchaseHistory.save(history);
                status="Куплено: "+pending.entry.getDisplayName();pending=null;
            } else if(now>pendingUntil) {
                pending=null;watched=null;nextAction=nextPurchaseAt=now+buyPause();
                status="Покупка не подтверждена сервером";
            }
        }
        if(parsing&&queuedSearch!=null) {
            if(now<parseWait)return;
            mc.player.networkHandler.sendChatCommand(queuedSearch);queuedSearch=null;
            parseWait=now+loadPause();nextAction=parseWait;searchSentAt=now;
            return;
        }
        if(now<nextAction)return;
        if(!(mc.currentScreen instanceof GenericContainerScreen screen)) {
            watched=null;
            if(parsing&&now>parseWait+6000)searchFailed(now);return;
        }
        String title=screen.getTitle().getString().replaceAll("§.","").toLowerCase(Locale.ROOT);
        if(parsing) {parseTick(screen,title,now);return;}
        int slots=screen.getScreenHandler().slots.size()-36;
        if(pending!=null) {
            if(title.contains("подтверждение")||title.contains("подозрительная цена")) {
                boolean valid=false;int confirm=-1;
                for(int i=0;i<slots;i++) {
                    ItemStack stack=screen.getScreenHandler().getSlot(i).getStack();long price=lotPrice(stack);
                    if(pending.entry.matches(stack)&&stack.getCount()==pending.stack.getCount()&&stack.getName().equals(pending.stack.getName())&&price>0&&price<=pending.total&&AuctionPrice.withinLimit(price,stack.getCount(),pending.entry.maxUnitPrice()))valid=true;
                    String name=stack.getName().getString().toLowerCase(Locale.ROOT);
                    if(name.contains("подтверд")||name.contains("купить"))confirm=i;
                }
                if(valid&&confirm>=0&&!confirmationSent&&canAfford(pending.total)) {
                    click(screen,confirm,SlotActionType.PICKUP);confirmationSent=true;
                    nextAction=now+buyPause();nextPurchaseAt=Math.max(nextPurchaseAt,nextAction);pendingUntil=now+2500;
                }
                else if(!confirmationSent) status="Подтверждение: не удалось проверить предмет и цену";
            }
            return;
        }
        if(relist.getValue()&&relistStage>0) {
            if(title.contains("хранилище")&&slots>52) {
                click(screen,relistStage==1?52:46,SlotActionType.PICKUP);relistStage++;nextAction=now+500;
                if(relistStage>2) {relistStage=0;relistAt=now+30000;}
            } else if(now>relistAt+5000) {relistStage=0;relistAt=now+30000;}
            return;
        }
        if(!isAuction(screen)) {watched=null;return;}
        if(balanceLimit<0) {watched=null;status="Баланс не найден — покупки приостановлены";return;}
        if(relist.getValue()&&now>=relistAt&&slots>49) {click(screen,46,SlotActionType.PICKUP);relistStage=1;return;}
        if(watched!=null) {
            Watched lot=watched;
            if(screen.getScreenHandler().syncId!=lot.syncId||lot.slot>=Math.min(45,slots)) {watched=null;return;}
            if(now<reactionAt||now<nextPurchaseAt)return;
            watched=null;
            ItemStack current=screen.getScreenHandler().getSlot(lot.slot).getStack();
            long total=lotPrice(current);
            if(!lot.entry.enabled()||total!=lot.total||current.getCount()!=lot.stack.getCount()
                    ||!current.getName().equals(lot.stack.getName())||!lot.entry.matches(current)
                    ||!AuctionPrice.withinLimit(total,current.getCount(),lot.entry.maxUnitPrice())||!hasSpace(current)||!canAfford(total)) {
                status="Лот изменился — проверяю следующий";return;
            }
            confirmationSent=false;pendingBalanceBefore=balanceLimit;pending=new Pending(lot.entry,current.copy(),total,seller(current));
            historyBefore=countInventory(current);click(screen,lot.slot,SlotActionType.QUICK_MOVE);
            nextAction=now+buyPause();nextPurchaseAt=nextAction;pendingUntil=nextAction+2500;
            status="Покупка: "+lot.entry.getDisplayName();return;
        }
        for(AutoBuyEntry entry:AutoBuyEntry.values()) {
            if(!entry.enabled())continue;
            List<Watched> lots=new ArrayList<>();
            for(int i=0;i<Math.min(45,slots);i++) {
                ItemStack stack=screen.getScreenHandler().getSlot(i).getStack();if(stack.isEmpty())continue;
                long total=lotPrice(stack);
                if(canAfford(total)&&AuctionPrice.withinLimit(total,stack.getCount(),entry.maxUnitPrice())&&entry.matches(stack)&&hasSpace(stack))
                    lots.add(new Watched(screen.getScreenHandler().syncId,i,entry,stack.copy(),total));
            }
            if(lots.isEmpty())continue;
            lots.sort(Comparator.comparingDouble(l->l.total/(double)l.stack.getCount()));
            double cheapest=lots.getFirst().total/(double)lots.getFirst().stack.getCount();
            List<Watched> equivalent=lots.stream().filter(l->Double.compare(l.total/(double)l.stack.getCount(),cheapest)==0).toList();
            watched=usesHumanization()?equivalent.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(equivalent.size())):lots.getFirst();
            reactionAt=now+(usesHumanization()?java.util.concurrent.ThreadLocalRandom.current().nextLong(160,361):0);
            status="Проверяю лот: "+entry.getDisplayName();return;
        }
        if(slots>49) {click(screen,49,SlotActionType.PICKUP);nextAction=now+refreshPause();status="Поиск подходящих лотов";}

    }
    @EventHandler public void onPacket(EventPacket event) {
        if(event.isReceive()&&event.getPacket() instanceof GameMessageS2CPacket packet) {
            String msg=packet.content().getString().toLowerCase(Locale.ROOT);
            boolean waitMessage=msg.contains("подожд")||msg.contains("слишком часто")
                    ||msg.contains("повторите через")||(msg.contains("покуп")&&msg.contains("раз в"));
            if(waitMessage) {
                var time=java.util.regex.Pattern.compile("(\\d{1,3})\\s*(?:сек|second)").matcher(msg);
                long seconds=time.find()?Math.max(1,Math.min(120,Long.parseLong(time.group(1)))):10;
                mc.execute(()-> {
                    serverPauseUntil=System.currentTimeMillis()+seconds*1000+java.util.concurrent.ThreadLocalRandom.current().nextLong(250,651);
                    nextAction=nextPurchaseAt=serverPauseUntil;watched=null;pending=null;
                    if(parsing) {
                        parseWait=Math.max(parseWait,serverPauseUntil);
                        if(lastSearch!=null&&!(mc.currentScreen instanceof GenericContainerScreen))queuedSearch=lastSearch;
                    }
                    status="Пауза сервера: "+seconds+" сек.";
                });
                return;
            }
            if(msg.contains("команды не существует")||msg.contains("неизвестная команда")||msg.contains("unknown command")) {
                mc.execute(()->{
                    if(!parsing||lastSearch==null)return;
                    stopParser();setEnabled(false);
                    status="Аукцион недоступен — зайди на режим";
                    say("§c/ah тут недоступен. Зайди на режим (анархию), подожди пару секунд и запусти парсер снова.");
                });
                return;
            }
            if(msg.contains("недостаточно")||msg.contains("уже куплен")||msg.contains("не удалось купить")) {
                mc.execute(()->{
                    pending=null;watched=null;status="Сервер отклонил покупку";
                    nextAction=nextPurchaseAt=System.currentTimeMillis()+Math.max(700,buyPause());
                });
            }
        }
    }
}
