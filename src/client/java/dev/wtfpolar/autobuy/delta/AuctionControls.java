package dev.wtfpolar.autobuy.delta;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import dev.wtfpolar.mixin.HandledScreenAccessor;
import dev.wtfpolar.module.impl.utils.DeltaAutoBuy;
import dev.wtfpolar.screen.AppleAutoBuyScreen;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

public final class AuctionControls {
 private AuctionControls() { }
 public static Controls create(HandledScreen<?> screen,Consumer<ButtonWidget> add) {return new Controls(screen,add);}
 private static Text status(String label,boolean enabled) {
  return Text.literal(label+": ").append(Text.literal(enabled?"ON":"OFF").formatted(enabled?Formatting.GREEN:Formatting.RED));
 }
 public static final class Controls {
  private final HandledScreen<?> screen;
  private final ButtonWidget auto,parser,percent,editor,history;
  private boolean visible,showHistory=true;
  private int hx,hy,hw,hh;
  private Controls(HandledScreen<?> screen,Consumer<ButtonWidget> add) {
   this.screen=screen;
   auto=ButtonWidget.builder(Text.empty(),b->DeltaAutoBuy.get().toggleBuying()).dimensions(0,0,100,20).build();
   parser=ButtonWidget.builder(Text.empty(),b->DeltaAutoBuy.get().toggleParser()).dimensions(0,0,100,20).build();
   percent=ButtonWidget.builder(Text.empty(),b->DeltaAutoBuy.get().setParserDiscount(DeltaAutoBuy.get().parserDiscount()+1)).dimensions(0,0,100,20).build();
   editor=ButtonWidget.builder(Text.literal("Редактор"),b->MinecraftClient.getInstance().setScreen(new AppleAutoBuyScreen(screen))).dimensions(0,0,100,20).build();
   history=ButtonWidget.builder(Text.literal("История"),b->showHistory=!showHistory).dimensions(0,0,100,20).build();
   for(var button:List.of(auto,parser,percent,editor,history)){button.visible=false;add.accept(button);}
  }
  public void update() {
   var buy=DeltaAutoBuy.get();visible=buy!=null&&screen instanceof GenericContainerScreen container&&DeltaAutoBuy.isAuction(container);
   for(var button:List.of(auto,parser,percent,editor,history)){button.visible=visible;button.active=visible;}
   if(visible)active=this;else if(active==this)active=null;
   if(!visible)return;
   var bounds=(HandledScreenAccessor)screen;int x=bounds.getScreenX(),y=bounds.getScreenY();
   int right=Math.min(screen.width-102,x+bounds.getBackgroundWidth()+5);
   auto.setX(screen.width/2-50);auto.setY(Math.max(2,Math.min(screen.height-22,y-70)));
   parser.setX(right);parser.setY(y);
   percent.setX(right);percent.setY(y+24);
   editor.setX(right);editor.setY(y+48);
   history.setX(right);history.setY(y+72);
   auto.setMessage(status("AutoBuy",buy.buying()));parser.setMessage(status("Parser",buy.parsing()));
   percent.setMessage(Text.literal("Скидка: "+buy.parserDiscount()+"%"));
   history.setMessage(Text.literal("История: "+buy.history.size()));
   hw=Math.min(200,x-12);hx=x-hw-6;
   hh=Math.min(screen.height-8,bounds.getBackgroundHeight());
   hy=Math.max(4,Math.min(screen.height-hh-4,y));
  }
  private String fit(String text,int width) {
   var tr=MinecraftClient.getInstance().textRenderer;
   if(tr.getWidth(text)<=width)return text;
   String shortened=text;
   while(shortened.length()>1&&tr.getWidth(shortened+"...")>width)shortened=shortened.substring(0,shortened.length()-1);
   return shortened+"...";
  }
  private String money(double value) {return String.format(Locale.US,"%,.0f",value).replace(',',' ');}
  private String ago(long time) {
   long sec=Math.max(0,(System.currentTimeMillis()-time)/1000);
   return sec>=3600?String.format("%d:%02d:%02d",sec/3600,sec/60%60,sec%60):String.format("%02d:%02d",sec/60,sec%60);
  }
  private int nameColor(PurchaseHistory.Purchase record) {
   var color=record.icon().getName().getStyle().getColor();
   return color!=null?0xFF000000|color.getRgb():0xFF55FF55;
  }
  private static final int ROW=28,ROW_H=25,HEAD=30,PAD=6;
  private int scroll;
  private float smoothScroll;
  private int visibleRows() {return Math.max(1,(hh-HEAD-PAD)/ROW);}
  public static Controls active;
  public HandledScreen<?> screen() {return screen;}
  public boolean wantsOverlay() {return visible&&showHistory&&hw>=105;}

  public void renderHistory(DrawContext context,int mx,int my) {
   if(!visible)return;
   var buy=DeltaAutoBuy.get();var tr=MinecraftClient.getInstance().textRenderer;
   if(mx>=percent.getX()&&mx<percent.getX()+100&&my>=percent.getY()&&my<percent.getY()+20)
    context.drawTooltip(tr,List.of(Text.literal("Скидка от минимальной рыночной цены"),Text.literal("ЛКМ: +1% · ПКМ: −1%"),Text.literal("Цена покупки: "+buy.parsePercent.getValue().intValue()+"% от рынка")),mx,my);
  }

  public void renderOverlay(DrawContext context,int mx,int my) {
   if(!wantsOverlay())return;
   var buy=DeltaAutoBuy.get();var mc=MinecraftClient.getInstance();
   float k=(float)mc.getWindow().getScaleFactor()/2F;
   int rows=visibleRows();
   int size=buy.history.size();
   scroll=Math.max(0,Math.min(scroll,Math.max(0,size-rows)));
   smoothScroll+=(scroll-smoothScroll)*0.35F;
   if(Math.abs(scroll-smoothScroll)<0.01F)smoothScroll=scroll;
   var fr=dev.wtfpolar.utils.render.font.Fonts.sf_regular;var fm=dev.wtfpolar.utils.render.font.Fonts.sf_medium;
   PurchaseHistory.Purchase hovered=null;
   List<Object[]> icons=new ArrayList<>();
   dev.wtfpolar.utils.render.Render2D.beginOverlay();
   try {
    float x=hx*k,y=hy*k,w=hw*k,h=hh*k;
    dev.wtfpolar.utils.render.Draw.glow(x,y,w,h,0x55000000,8*k,14,1);
    dev.wtfpolar.utils.render.RenderUtil.Blur.blur(x,y,w,h,1,8*k,0xC8101218);
    dev.wtfpolar.utils.render.Draw.outline(x,y,w,h,0.6F*k,0x22FFFFFF,8*k);
    fm.draw("История покупок",x+PAD*k+1*k,y+8*k,7.5F*k,0xFFFFFFFF);
    long spent=0;for(var p:buy.history)spent+=p.total();
    String sub=size==0?"пока пусто":size+" шт · "+money(spent)+" $";
    fr.draw(sub,x+PAD*k+1*k,y+18*k,5.8F*k,0xFF8B8F99);
    dev.wtfpolar.utils.render.Draw.rect(x+PAD*k,y+(HEAD-2)*k,w-PAD*2*k,0.6F*k,0x14FFFFFF);
    float top=y+HEAD*k,bottom=y+h-PAD*k;
    if(size==0) {
     fr.drawCentered("Купленные лоты появятся здесь",x+w/2,top+20*k,6F*k,0xFF6E727C);
    } else {
     dev.wtfpolar.utils.render.Scissor.enable(x,top,w,bottom-top,2);
     try {
      int first=(int)Math.floor(smoothScroll);
      for(int i=first;i<Math.min(size,first+rows+2);i++) {
       var record=buy.history.get(i);
       float ry=top+(i-smoothScroll)*ROW*k;
       if(ry+ROW_H*k<top||ry>bottom)continue;
       float rx=x+PAD*k,rw=w-PAD*2*k;
       boolean hover=mx*k>=rx&&mx*k<rx+rw&&my*k>=Math.max(top,ry)&&my*k<Math.min(bottom,ry+ROW_H*k);
       if(hover)hovered=record;
       dev.wtfpolar.utils.render.Draw.rect(rx,ry,rw,ROW_H*k,hover?0x30FFFFFF:0x14FFFFFF,5*k);
       dev.wtfpolar.utils.render.Draw.rect(rx+3*k,ry+2.5F*k,20*k,20*k,0x26000000,4*k);
       icons.add(new Object[]{record,(rx+3*k)/k+2,(ry+2.5F*k)/k+2});
       String time=ago(record.time());
       float tw=fr.getWidth(time,5.5F*k);
       float tx=rx+27*k,maxW=rw-30*k;
       fm.drawFadingText(record.name(),tx,ry+4.5F*k,maxW-tw-6*k,nameColor(record),6.6F*k);
       fr.draw(time,rx+rw-4*k-tw,ry+5*k,5.5F*k,0xFF6E727C);
       String price=money(record.total())+" $";
       fr.draw(price,tx,ry+14.5F*k,6F*k,0xFF7FDB98);
       if(record.count()>1) {
        float pw=fr.getWidth(price,6F*k);
        fr.drawFadingText("· "+money(record.unitPrice())+" $/шт",tx+pw+3*k,ry+14.5F*k,maxW-pw-3*k,0xFF8B8F99,5.6F*k);
       }
      }
     } finally {dev.wtfpolar.utils.render.Scissor.disable();}
     if(size>rows) {
      float track=bottom-top,thumb=Math.max(12*k,track*rows/size);
      float ty=top+(track-thumb)*(smoothScroll/Math.max(1,size-rows));
      dev.wtfpolar.utils.render.Draw.rect(x+w-3*k,ty,1.5F*k,thumb,0x50FFFFFF,1*k);
     }
    }
    if(hovered!=null) {
     var r=hovered;
     String[] lines={r.name()+" ×"+r.count(),"Продавец: "+r.seller(),"Всего: "+money(r.total())+" $","За штуку: "+money(r.unitPrice())+" $",
      Instant.ofEpochMilli(r.time()).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yy HH:mm:ss"))};
     float fs=6F*k,lh=9*k,bw=0;
     for(String l:lines)bw=Math.max(bw,fr.getWidth(l,fs));
     bw+=12*k;float bh=lines.length*lh+8*k;
     float bx=Math.max(mx*k+10*k,x+w+4*k),by=Math.min(my*k-4*k,mc.getWindow().getScaledHeight()*k-bh-4*k);
     dev.wtfpolar.utils.render.RenderUtil.Blur.blur(bx,by,bw,bh,1,5*k,0xE0101218);
     dev.wtfpolar.utils.render.Draw.outline(bx,by,bw,bh,0.6F*k,0x22FFFFFF,5*k);
     for(int i=0;i<lines.length;i++)
      (i==0?fm:fr).draw(lines[i],bx+6*k,by+4.5F*k+i*lh,fs,i==0?nameColor(r):(i==2?0xFF7FDB98:0xFFB9BCC4));
    }
   } finally {dev.wtfpolar.utils.render.Render2D.endOverlay();}
   context.enableScissor(hx,hy+HEAD,hx+hw,hy+hh-PAD);
   for(var o:icons) {
    var record=(PurchaseHistory.Purchase)o[0];var icon=record.icon();
    int ix=Math.round((Float)o[1]),iy=Math.round((Float)o[2]);
    context.drawItem(icon,ix,iy);
    if(record.count()>1)context.drawStackOverlay(mc.textRenderer,icon.copyWithCount(record.count()),ix,iy);
   }
   context.disableScissor();
  }
  public boolean historyScroll(double x,double y,double amount) {
   if(!wantsOverlay()||x<hx||x>=hx+hw||y<hy||y>=hy+hh)return false;
   scroll=Math.max(0,scroll-(int)Math.signum(amount));
   return true;
  }
  public boolean historyClick(double x,double y,int button) {
   if(!visible)return false;
   var buy=DeltaAutoBuy.get();
   if(button==1&&x>=percent.getX()&&x<percent.getX()+100&&y>=percent.getY()&&y<percent.getY()+20){buy.setParserDiscount(buy.parserDiscount()-1);return true;}
   return wantsOverlay()&&x>=hx&&x<hx+hw&&y>=hy&&y<hy+hh;
  }
 }
}
