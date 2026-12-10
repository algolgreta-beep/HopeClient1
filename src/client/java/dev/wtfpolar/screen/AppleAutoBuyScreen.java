package dev.wtfpolar.screen;

import java.util.*;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import dev.wtfpolar.autobuy.delta.*;
import dev.wtfpolar.module.impl.utils.DeltaAutoBuy;
import dev.wtfpolar.menu.gfx.*;

public final class AppleAutoBuyScreen extends Screen {
    private final Screen parent;
    private AutoBuyEntry selected;
    private String search="",price="",message="";
    private boolean searchFocus,priceFocus,selectedOnly;
    private int category;
    private float scroll,scale,ox,oy,mx,my;
    private final List<Hit> hits=new ArrayList<>();
    private final List<ItemHit> itemHits=new ArrayList<>();
    private record Hit(float x,float y,float w,float h,Runnable action) { }
    private record ItemHit(float x,float y,AutoBuyEntry entry) { }
    public AppleAutoBuyScreen(Screen parent) {super(Text.literal("Apple AutoBuy"));this.parent=parent instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?> ? parent : null;AutoBuyStore.ensureLoaded();select(AutoBuyEntry.values()[0]);}
    @Override protected void init() { }
    private void select(AutoBuyEntry entry) {commit();selected=entry;price=Long.toString((long)entry.maxUnitPrice());priceFocus=false;}
    private void commit() {
        try {double value=price.isEmpty()?0:Double.parseDouble(price);if(selected!=null&&Double.isFinite(value)&&value>=0&&value<=1e15)selected.setPrice(value);}
        catch(NumberFormatException ignored) { }
    }
    private void text(String text,float x,float y,float size,int color) {TextCache.draw(TextCache.Face.MEDIUM,size,text,x,y,color,TextCache.Align.LEFT);}
    private String fit(String text,float size,float width) {if(TextCache.measure(TextCache.Face.MEDIUM,size,text)<=width)return text;String s=text;while(!s.isEmpty()&&TextCache.measure(TextCache.Face.MEDIUM,size,s+"…")>width)s=s.substring(0,s.length()-1);return s+"…";}
    private boolean inside(float x,float y,float w,float h) {return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    private static final int BG=0xF00F131B,EDGE=0xFF262E3B,SURF=0xFF161C27,SURF2=0xFF1D2533,ACC=0xFF5B8CFF,ACC_H=0xFF76A0FF,
        TXT=0xFFEEF2F8,MUTED=0xFF8592A6,GREEN=0xFF4FD18B;
    private void button(String title,float x,float y,float w,Runnable action,boolean accent) {button(title,x,y,w,20,action,accent);}
    private void button(String title,float x,float y,float w,float h,Runnable action,boolean accent) {
        boolean hover=inside(x,y,w,h);
        MenuGL.rect(x,y,w,h,6).fill(accent?(hover?ACC_H:ACC):(hover?0xFF262F40:SURF2)).border(accent?0x40FFFFFF:EDGE,1).draw();
        String label=fit(title,9,w-12);
        TextCache.drawMiddle(TextCache.Face.SEMIBOLD,9,label,x+w/2,y+h/2,accent?0xFFFFFFFF:TXT,TextCache.Align.CENTER);
        hits.add(new Hit(x,y,w,h,action));
    }
    private List<AutoBuyEntry> filtered() {
        String query=search.toLowerCase(Locale.ROOT);
        return Arrays.stream(AutoBuyEntry.values()).filter(e->!selectedOnly||e.enabled())
            .filter(e->e.getDisplayName().toLowerCase(Locale.ROOT).contains(query)||e.name().toLowerCase(Locale.ROOT).contains(query))
            .filter(e->category==0||(category==1?e.getPotionProcessor()!=null:category==2?e.getAttributeProcessor()!=null:e.getEnchantmentProcessor()!=null)).toList();
    }
    @Override public void renderBackground(DrawContext context,int mouseX,int mouseY,float delta) { }
    static void renderWorldBackdrop() {
        var mc=net.minecraft.client.MinecraftClient.getInstance();
        dev.wtfpolar.utils.render.ScreenBlur.captureForced(1);
        if(dev.wtfpolar.utils.render.ScreenBlur.isReady()) {
            dev.wtfpolar.Client.get().render2D().getBlurPipeline().drawBlur(0,0,
                mc.getWindow().getFramebufferWidth()/2f,mc.getWindow().getFramebufferHeight()/2f,
                1f,new float[]{0,0,0,0},0x20000000);
            dev.wtfpolar.utils.render.Draw.flush();
        }
    }
    @Override public void render(DrawContext context,int mouseX,int mouseY,float delta) {
        renderWorldBackdrop();
        scale=Math.min(1f,Math.min(width*.70f/425f,height*.78f/278f));
        ox=(width-425*scale)/2;oy=(height-278*scale)/2;
        mx=(mouseX-ox)/scale;my=(mouseY-oy)/scale;hits.clear();itemHits.clear();
        List<AutoBuyEntry> entries=filtered();
        scroll=Math.max(0,Math.min(scroll,Math.max(0,((entries.size()+9)/10-7)*24)));
        float pixelScale=(float)client.getWindow().getFramebufferWidth()/width;
        MenuGL.scale=scale*pixelScale;
        MenuGL.offsetX=ox*pixelScale;MenuGL.offsetY=oy*client.getWindow().getFramebufferHeight()/height;
        if(MenuGL.begin())try {
            MenuGL.rect(0,0,425,278,10).fill(BG).border(EDGE,1).shadow(0x80000000,24,0,8,0).draw();
            MenuGL.texture(LogoTexture.get(),11,9,16,16,0xFFFFFFFF,2,-1,true);
            TextCache.draw(TextCache.Face.SEMIBOLD,11.5F,"AutoBuy",33,21,TXT,TextCache.Align.LEFT);
            long picked=Arrays.stream(AutoBuyEntry.values()).filter(AutoBuyEntry::enabled).count();
            String chip="выбрано "+picked;float cw=TextCache.measure(TextCache.Face.MEDIUM,7.5F,chip)+12;
            MenuGL.rect(82,11,cw,13,6.5F).fill(picked>0?0x335B8CFF:SURF2).draw();
            TextCache.drawMiddle(TextCache.Face.MEDIUM,7.5F,chip,82+cw/2,17.5F,picked>0?ACC_H:MUTED,TextCache.Align.CENTER);
            boolean closeHover=inside(395,8,20,20);
            MenuGL.rect(395,8,20,20,10).fill(closeHover?0xFF3A2228:SURF2).border(EDGE,1).draw();
            TextCache.drawMiddle(TextCache.Face.MEDIUM,13,"×",405,17.5F,closeHover?0xFFFF8A94:MUTED,TextCache.Align.CENTER);
            hits.add(new Hit(395,8,20,20,this::close));

            MenuGL.rect(10,34,236,20,6).fill(SURF).border(searchFocus?ACC:EDGE,1).draw();
            TextCache.icon(TextCache.Face.FA,61442,8,19,44,searchFocus?ACC_H:MUTED);
            text(search.isEmpty()?"Поиск предмета…":fit(search+(searchFocus&&System.currentTimeMillis()/500%2==0?"|":""),9,205),28,47,9,search.isEmpty()?MUTED:TXT);
            hits.add(new Hit(10,34,236,20,()->{commit();searchFocus=true;priceFocus=false;}));

            String[] tabs={"Все","Зелья","Талисманы","Броня"};
            MenuGL.rect(10,58,236,19,6).fill(SURF).border(EDGE,1).draw();
            for(int i=0;i<tabs.length;i++){
                final int c=i;float tx=12+i*58,tw=56;boolean on=category==i,hv=inside(tx,60,tw,15);
                if(on)MenuGL.rect(tx,60,tw,15,5).fill(ACC).draw();else if(hv)MenuGL.rect(tx,60,tw,15,5).fill(SURF2).draw();
                TextCache.drawMiddle(TextCache.Face.SEMIBOLD,8.5F,tabs[i],tx+tw/2,67.5F,on?0xFFFFFFFF:(hv?TXT:MUTED),TextCache.Align.CENTER);
                hits.add(new Hit(tx,60,tw,15,()->{category=c;scroll=0;}));
            }

            for(int i=0;i<entries.size();i++) {
                AutoBuyEntry entry=entries.get(i);float x=10+(i%10)*24,y=81+(i/10)*24-scroll;
                if(y<80||y+20>246)continue;
                boolean hv=inside(x,y,20,20),on=entry.enabled(),sel=entry==selected;
                MenuGL.rect(x,y,20,20,5).fill(on?0xFF22314D:hv?0xFF232B39:SURF)
                    .border(sel?0xFFC9D6EC:on?ACC:hv?0xFF3A4558:EDGE,sel?1.4F:1).draw();
                if(on)MenuGL.rect(x+15,y+2,3,3,1.5F).fill(GREEN).draw();
                itemHits.add(new ItemHit(x,y,entry));
            }

            MenuGL.rect(254,34,161,208,8).fill(SURF).border(EDGE,1).draw();
            MenuGL.rect(264,44,36,36,8).fill(selected.enabled()?0xFF22314D:SURF2).border(selected.enabled()?ACC:EDGE,1).draw();
            TextCache.draw(TextCache.Face.SEMIBOLD,10,fit(selected.getDisplayName(),10,100),307,57,TXT,TextCache.Align.LEFT);
            String badge=selected.enabled()?"В закупке":"Не выбран";
            float bw=TextCache.measure(TextCache.Face.MEDIUM,7.5F,badge)+14;
            MenuGL.rect(307,64,bw,13,6.5F).fill(selected.enabled()?0x264FD18B:SURF2).draw();
            MenuGL.rect(312,69,3,3,1.5F).fill(selected.enabled()?GREEN:MUTED).draw();
            TextCache.drawMiddle(TextCache.Face.MEDIUM,7.5F,badge,318,70.5F,selected.enabled()?GREEN:MUTED,TextCache.Align.LEFT);

            text("Цена за 1 шт.",264,98,8,MUTED);
            MenuGL.rect(264,104,141,22,6).fill(0xFF0C1018).border(priceFocus?ACC:EDGE,1).draw();
            String shownPrice=price.isEmpty()?"0":price;
            if(priceFocus&&System.currentTimeMillis()/500%2==0)shownPrice+="|";
            text(shownPrice,271,118.5F,10,TXT);
            TextCache.draw(TextCache.Face.SEMIBOLD,10,"$",398,118.5F,MUTED,TextCache.Align.RIGHT);
            hits.add(new Hit(264,104,141,22,()->{searchFocus=false;priceFocus=true;}));

            MenuGL.rect(264,134,141,30,6).fill(SURF2).draw();
            TextCache.draw(TextCache.Face.MEDIUM,7.5F,"Парсер ставит цену",271,146,MUTED,TextCache.Align.LEFT);
            TextCache.draw(TextCache.Face.SEMIBOLD,8.5F,DeltaAutoBuy.get().parsePercent.getValue().intValue()+"% от рынка",271,158,TXT,TextCache.Align.LEFT);

            button("Парсить предмет",264,180,141,22,()->{commit();DeltaAutoBuy.get().startParser(List.of(selected));},true);
            button("Сохранить",264,208,68,()->{commit();message=AutoBuyStore.save();},false);
            button("Загрузить",337,208,68,()->{message=AutoBuyStore.load();price=Long.toString((long)selected.maxUnitPrice());},false);
            TextCache.draw(TextCache.Face.MEDIUM,7,"ПКМ — добавить · ЛКМ — убрать",334.5F,237,0xFF5F6B7E,TextCache.Align.CENTER);

            MenuGL.rect(10,246,405,1,0).fill(EDGE).draw();
            boolean buying=DeltaAutoBuy.get().buying(),swHover=inside(10,251,92,20);
            MenuGL.rect(10,251,92,20,6).fill(swHover?0xFF262F40:SURF2).border(EDGE,1).draw();
            TextCache.drawMiddle(TextCache.Face.SEMIBOLD,9,"AutoBuy",18,261,TXT,TextCache.Align.LEFT);
            MenuGL.rect(72,255,24,12,6).fill(buying?GREEN:0xFF39424F).draw();
            MenuGL.rect(buying?85:74,257,8,8,4).fill(0xFFFFFFFF).draw();
            hits.add(new Hit(10,251,92,20,()->{commit();AutoBuyStore.save();DeltaAutoBuy.get().toggleBuying();}));
            button(selectedOnly?"Все вещи":"Только выбранные",108,251,92,()->{selectedOnly=!selectedOnly;scroll=0;},selectedOnly);
            text(fit(message.isEmpty()?DeltaAutoBuy.get().status:message,8,205),208,264,8,MUTED);
        } finally {MenuGL.end();}
        {
            var matrices=context.getMatrices();matrices.pushMatrix();
            matrices.translate(ox+266*scale,oy+46*scale);matrices.scale(scale*2,scale*2);
            context.drawItem(selected.icon(),0,0);matrices.popMatrix();
        }
        for(int i=0;i<entries.size();i++) {
            float x=10+(i%10)*24,y=81+(i/10)*24-scroll;
            if(y<80||y+20>246)continue;
            var matrices=context.getMatrices();matrices.pushMatrix();
            matrices.translate(ox+(x+2)*scale,oy+(y+2)*scale);matrices.scale(scale,scale);
            context.drawItem(entries.get(i).icon(),0,0);matrices.popMatrix();
            if(inside(x,y,20,20))context.drawTooltip(client.textRenderer,Text.literal(entries.get(i).getDisplayName()+" · "+(long)entries.get(i).maxUnitPrice()+" / шт. · ПКМ: добавить, ЛКМ: убрать"),mouseX,mouseY);
        }
    }

    @Override public boolean mouseClicked(Click click,boolean doubled) {
        if(click.button()!=0&&click.button()!=1)return false;
        mx=((float)click.x()-ox)/scale;my=((float)click.y()-oy)/scale;
        for(ItemHit hit:itemHits) {
            if(inside(hit.x,hit.y,20,20)) {
                select(hit.entry);
                searchFocus=false;
                selected.setActive(click.button()==1);
                message=AutoBuyStore.save();
                return true;
            }
        }
        if(click.button()!=0)return false;
        for(int i=hits.size()-1;i>=0;i--){Hit hit=hits.get(i);if(inside(hit.x,hit.y,hit.w,hit.h)){hit.action.run();return true;}}
        commit();searchFocus=priceFocus=false;return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {if((x-ox)/scale<250)scroll-=(float)vertical*24;return true;}
    @Override public boolean charTyped(CharInput input) {
        if(priceFocus&&Character.isDigit(input.codepoint())&&price.length()<15)price+=Character.toString(input.codepoint());
        else if(searchFocus&&search.length()<48)search+=Character.toString(input.codepoint());
        return true;
    }
    @Override public boolean keyPressed(KeyInput input) {
        if(input.key()==256){close();return true;}
        if(input.key()==259) {if(priceFocus&&!price.isEmpty())price=price.substring(0,price.length()-1);if(searchFocus&&!search.isEmpty())search=search.substring(0,search.length()-1);}
        if(input.key()==257){commit();message=AutoBuyStore.save();priceFocus=false;}
        if((input.modifiers()&2)!=0&&input.key()==65){if(priceFocus)price="";if(searchFocus)search="";}
        if((input.modifiers()&2)!=0&&input.key()==86){String pasted=client.keyboard.getClipboard();if(priceFocus)price=pasted.replaceAll("[^0-9]","").substring(0,Math.min(15,pasted.replaceAll("[^0-9]","").length()));if(searchFocus)search=pasted.substring(0,Math.min(48,pasted.length()));}
        return true;
    }
    @Override public void close() {commit();AutoBuyStore.save();client.setScreen(parent);}
    @Override public boolean shouldPause() {return false;}
}
