package dev.wtfpolar.module.impl.render;

import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.other.Instance;

import java.util.ArrayList;
import java.util.List;

@ModuleInfo(name="Loot Pickup",category=Category.RENDER,desc="Подобранные предметы плавно летят к хотбару")
public final class LootPickup extends Module {
    public final SliderSetting duration = new SliderSetting(this,"Длительность (мс)",700,350,1200,50);
    public final BooleanSetting trail = new BooleanSetting(this,"Лёгкий след",true);
    public final BooleanSetting showCount = new BooleanSetting(this,"Количество предметов",true);
    private static final int MAX_FLIGHTS=24;
    private final List<Flight> flights=new ArrayList<>();
    private Object world;
    private final ItemStack[] previousHotbar=new ItemStack[9];

    @Override protected void onEnable() { rememberHotbar(); }
    private void rememberHotbar() {
        if (mc.player==null) return;
        for(int i=0;i<9;i++) previousHotbar[i]=mc.player.getInventory().getStack(i).copy();
    }

    public ItemStack displayedHotbarStack(ItemStack actual) {
        if(!isEnabled() || mc.player==null || mc.world!=world || actual.isEmpty() || mc.currentScreen!=null) return actual;
        int slot=-1;
        for(int i=0;i<9;i++) if(mc.player.getInventory().getStack(i)==actual) {slot=i;break;}
        if(slot<0) return actual;
        long now=System.nanoTime();
        int visibleCount=actual.getCount();
        for(Flight f:flights) {
            if(now-f.born>=f.lifetime || !ItemStack.areItemsAndComponentsEqual(f.stack,actual)) continue;
            ItemStack before=f.before[slot];
            int count=before!=null && ItemStack.areItemsAndComponentsEqual(before,actual) ? before.getCount() : 0;
            visibleCount=Math.min(visibleCount,count);
        }
        if(visibleCount==actual.getCount()) return actual;
        if(visibleCount==0) return ItemStack.EMPTY;
        ItemStack visible=actual.copy();visible.setCount(visibleCount);return visible;
    }

    @Override protected void onDisable() { flights.clear(); world=null; }
    @EventHandler public void onWorld(WorldLoadEvent event) { flights.clear(); world=null; }

    public static LootPickup get() { return Instance.get(LootPickup.class); }

    public void onPickup(ItemPickupAnimationS2CPacket packet) {
            if (!isEnabled() || mc.player==null || mc.world==null || packet.getCollectorEntityId()!=mc.player.getId()) return;
            if (world!=mc.world) { flights.clear(); world=mc.world; }
            if (!(mc.world.getEntityById(packet.getEntityId()) instanceof ItemEntity item)) return;
            if (item.getStack().isEmpty()) return;
            long now=System.nanoTime();
            for (Flight f:flights) if(f.entityId==packet.getEntityId() && now-f.born<100_000_000L) return;
            ItemStack stack=item.getStack().copy();
            int count=Math.max(1,Math.min(packet.getStackAmount(),stack.getCount()));
            stack.setCount(1);
            if (flights.size()>=MAX_FLIGHTS) flights.remove(0);
            ItemStack[] before=new ItemStack[9];
            for(int i=0;i<9;i++) before[i]=previousHotbar[i]==null ? ItemStack.EMPTY : previousHotbar[i].copy();
            flights.add(new Flight(stack,count,item.getId(),item.getEntityPos().add(0,0.2,0),now,duration.getValue()*1_000_000L,before));
    }

    @EventHandler public void onDisplay(EventDisplay event) {
        rememberHotbar();
        if (mc.world==null || mc.player==null || world!=mc.world) { flights.clear(); return; }
        long now=System.nanoTime();
        flights.removeIf(f->now-f.born>=f.lifetime);
        if (flights.isEmpty() || mc.options.hudHidden || mc.currentScreen!=null) return;
        var context=event.getDrawContext();
        float width=mc.getWindow().getScaledWidth(),height=mc.getWindow().getScaledHeight();
        for (Flight f:flights) {
            if (!f.projected) {
                Vec3d screen=Projection.worldSpaceToScreenSpace(f.position);
                float compensation=(float)(2.0/mc.getWindow().getScaleFactor());
                float x=(float)screen.x*compensation,y=(float)screen.y*compensation;
                if (screen.z<=0 || screen.z>=1 || !Float.isFinite(x) || !Float.isFinite(y)
                        || x<0 || y<0 || x>width || y>height) {x=width*0.5F;y=height*0.58F;}
                f.startX=x/width;f.startY=y/height;f.projected=true;
            }
            int slot=-1;
            for (int i=0;i<9;i++) if(ItemStack.areItemsAndComponentsEqual(f.stack,mc.player.getInventory().getStack(i))) {
                slot=i;break;
            }
            float endX=slot>=0 ? width/2F-80+slot*20 : width/2F+100;
            float endY=height-13;
            float t=MathHelper.clamp((now-f.born)/(float)f.lifetime,0,1);
            float progress=t*t*(3-2*t);
            float startX=f.startX*width,startY=f.startY*height;
            float controlX=(startX+endX)*0.5F+(f.entityId%2==0?24:-24);
            float controlY=Math.min(startY,endY)-45;
            float x=bezier(startX,controlX,endX,progress),y=bezier(startY,controlY,endY,progress);
            if (trail.getValue()) for(int i=1;i<=5;i++) {
                float p=Math.max(0,progress-i*0.025F);
                float tx=bezier(startX,controlX,endX,p),ty=bezier(startY,controlY,endY,p);
                int alpha=(int)(50*(1-i/6F)*(1-t));
                context.fill((int)tx-1,(int)ty-1,(int)tx+1,(int)ty+1,(alpha<<24)|0xDBE9FF);
            }
            float scale=(0.75F+0.25F*(float)Math.sin(Math.PI*t))*Math.min(1,(1-t)*6);
            var matrices=context.getMatrices();
            matrices.pushMatrix();
            try {
                matrices.translate(x,y);
                matrices.scale(scale,scale);
                context.drawItem(f.stack,-8,-8);
            } finally {matrices.popMatrix();}
            if(showCount.getValue() && f.count>1 && t<0.65F) {
                int alpha=(int)(255*Math.min(1,(0.65F-t)*5));
                context.drawText(mc.textRenderer,"+"+f.count,(int)x+9,(int)y-3,(alpha<<24)|0xE6EEFF,true);
            }
        }
    }
    private static float bezier(float start,float control,float end,float t) {
        float u=1-t;return u*u*start+2*u*t*control+t*t*end;
    }
    private static final class Flight {
        final ItemStack stack;final int count,entityId;final Vec3d position;final long born;final double lifetime;
        final ItemStack[] before;
        boolean projected;float startX,startY;
        Flight(ItemStack stack,int count,int entityId,Vec3d position,long born,double lifetime,ItemStack[] before) {
            this.stack=stack;this.count=count;this.entityId=entityId;this.position=position;this.born=born;this.lifetime=lifetime;
            this.before=before;
        }
    }
}
