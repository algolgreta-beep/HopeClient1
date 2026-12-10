package dev.wtfpolar.screen;

import java.util.*;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import dev.wtfpolar.autobuy.delta.*;
import dev.wtfpolar.menu.gfx.*;

public final class AutoBuyFiltersScreen extends Screen {
 private final Screen parent;
 private final AutoBuyEntry entry;
 private final List<Condition> conditions=new ArrayList<>();
 private float scale,ox,oy;
 private int page;
 public AutoBuyFiltersScreen(Screen parent,AutoBuyEntry entry) {
  super(Text.literal("Фильтры AutoBuy"));this.parent=parent;this.entry=entry;
  if(entry.getEnchantmentProcessor()!=null)conditions.addAll(entry.getEnchantmentProcessor().b());
  if(entry.getDescriptionProcessor()!=null)conditions.addAll(entry.getDescriptionProcessor().b());
 }
 @Override public void renderBackground(DrawContext context,int x,int y,float delta) { }
 private void text(String text,float x,float y,int color) {TextCache.draw(TextCache.Face.MEDIUM,13,text,x,y,color,TextCache.Align.LEFT);}
 @Override public void render(DrawContext context,int mx,int my,float delta) {
  AppleAutoBuyScreen.renderWorldBackdrop();
  scale=Math.min(width/650f,height/470f);ox=(width-610*scale)/2;oy=(height-430*scale)/2;
  MenuGL.scale=scale*client.getWindow().getFramebufferWidth()/width;MenuGL.offsetX=ox*client.getWindow().getFramebufferWidth()/width;MenuGL.offsetY=oy*client.getWindow().getFramebufferHeight()/height;
  if(MenuGL.begin())try {
   MenuGL.rect(0,0,610,430,20).fill(0xFE0D1726).border(0xFF304865,1).draw();
   text("Фильтры · "+entry.getDisplayName(),22,33,0xFFE4EEFF);
   text("Нажми на режим, чтобы переключить: ≥ / выкл / запрет",22,58,0xFF8FA3BD);
   for(int i=0;i<8&&page*8+i<conditions.size();i++) {
    var c=conditions.get(page*8+i);float y=80+i*34;
    MenuGL.rect(18,y,574,30,7).fill(0xFF19283E).draw();
    String name=c.e();if(name.length()>38)name=name.substring(0,38)+"…";
    text(name,28,y+20,0xFFE4EEFF);text(switch(c.h()){case ON -> "Нужно";case OFF -> "Выкл";case DENY -> "Запрет";},414,y+20,0xFF89B1FF);
    text("−",509,y+20,0xFFE4EEFF);text(Integer.toString(c.g()),537,y+20,0xFFE4EEFF);text("+",571,y+20,0xFFE4EEFF);
   }
   if(conditions.isEmpty()) {
    text("У этого предмета нет изменяемых фильтров.",22,113,0xFFE4EEFF);
    text("Проверки атрибутов, NBT и зелий взяты из каталога.",22,140,0xFF8FA3BD);
   }
   text("‹ Предыдущая",22,390,0xFF89B1FF);text("Следующая ›",223,390,0xFF89B1FF);
   MenuGL.rect(470,367,120,38,9).fill(0xFF547FE0).draw();text("Сохранить",491,391,0xFFFFFFFF);
  }finally {MenuGL.end();}
 }
 @Override public boolean mouseClicked(Click click,boolean doubled) {
  if(click.button()!=0)return false;float x=((float)click.x()-ox)/scale,y=((float)click.y()-oy)/scale;
  if(y>=367&&y<=405){if(x>=470)close();else if(x<190)page=Math.max(0,page-1);else if(x<400)page=Math.min(Math.max(0,(conditions.size()-1)/8),page+1);return true;}
  int row=(int)((y-80)/34);if(y<80||row<0||row>=8||page*8+row>=conditions.size())return true;
  Condition condition=conditions.get(page*8+row);
  if(x>=400&&x<495)condition.a(ItemType.values()[(condition.h().ordinal()+1)%ItemType.values().length]);
  if(x>=495&&x<530)condition.a(Math.max(0,condition.g()-1));
  if(x>=560)condition.a(condition.g()+1);
  return true;
 }
 @Override public void close(){AutoBuyStore.save();client.setScreen(parent);}
 @Override public boolean shouldPause(){return false;}
}
