package dev.wtfpolar.screen;

import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.utils.render.RenderUtil;

public final class ColorPicker {
    private ColorSetting setting;
    private float hue, saturation, brightness, alpha;
    private float x, y, scale, buttonX, buttonY;
    private int drag = -1;
    private boolean anchored;

    public void beginFrame() { anchored = false; }
    public void button(ColorSetting value, float bx, float by, float s, float screenWidth, float screenHeight) {
        RenderUtil.Render2D.rect(bx, by, 11*s, 11*s, 0xFF29302B, 3*s);

        for (int i=0;i<5;i++) RenderUtil.Render2D.rect(bx+(3+i)*s, by+(7-i)*s, 1.5f*s, 1.5f*s, 0xFFB9C1C3, .5f*s);
        RenderUtil.Render2D.rect(bx+6*s, by+2*s, 3*s, 2*s, 0xFFB9C1C3, .5f*s);
        RenderUtil.Render2D.rect(bx+7*s, by+7*s, 3*s, 3*s, value.getValue() | 0xFF000000, 2*s);
        if (setting == value) {
            buttonX=bx; buttonY=by;
            scale=s;
            x=bx+15*s;
            if (x+84*s>screenWidth-4*s) x=bx-88*s;
            y=Math.max(4*s, Math.min(by-2*s, screenHeight-70*s));
            anchored=true;
        }
    }
    public void toggle(ColorSetting value) {
        if (setting==value) { close(); return; }
        close(); setting=value; value.pickerOpen=true;
        int c=value.getValue();
        float[] hsv=java.awt.Color.RGBtoHSB(c>>16&255,c>>8&255,c&255,null);
        hue=hsv[0]; saturation=hsv[1]; brightness=hsv[2]; alpha=(c>>>24)/255f;
    }
    public void close() { if(setting!=null) setting.pickerOpen=false; setting=null; drag=-1; }
    private float clamp(float v) { return Math.max(0,Math.min(1,v)); }
    private void update(float mx,float my) {
        if(drag==0) { saturation=clamp((mx-x-5*scale)/(56*scale)); brightness=1-clamp((my-y-5*scale)/(56*scale)); }
        if(drag==1) hue=clamp((my-y-5*scale)/(56*scale));
        if(drag==2) alpha=1-clamp((my-y-5*scale)/(56*scale));
        setting.set((Math.round(alpha*255)<<24) | (java.awt.Color.HSBtoRGB(hue,saturation,brightness)&0xFFFFFF));
    }
    public boolean click(float mx,float my,int button) {
        if(setting==null || !anchored) return false;
        if(mx>=buttonX && mx<=buttonX+11*scale && my>=buttonY && my<=buttonY+11*scale) { close(); return true; }
        if(mx<x || mx>x+84*scale || my<y || my>y+66*scale) { close(); return false; }
        if(button==0) {
            float px=(mx-x)/scale, py=(my-y)/scale;
            if(py>=5 && py<=61) {
                if(px>=5 && px<=61) drag=0;
                else if(px>=65 && px<=71) drag=1;
                else if(px>=74 && px<=80) drag=2;
                if(drag>=0) update(mx,my);
            }
        }
        return true;
    }
    public boolean release() { boolean active=drag>=0; drag=-1; return active; }
    public void render(float mx,float my) {
        if(setting==null) return;
        if(!anchored) { close(); return; }
        if(drag>=0) update(mx,my);
        float s=scale, ax=x+5*s, ay=y+5*s;
        int color=java.awt.Color.HSBtoRGB(hue,1,1);
        RenderUtil.Render2D.rect(x,y,84*s,66*s,0xF0222820,4*s);
        RenderUtil.Render2D.outline(x,y,84*s,66*s,.5f*s,0xFF424A3B,4*s);
        RenderUtil.Render2D.gradientRect(ax,ay,56*s,56*s,new int[]{0xFFFFFFFF,color,0xFF000000,0xFF000000},3*s);
        for(int i=0;i<56;i++) {
            RenderUtil.Render2D.rect(x+66*s,ay+i*s,4*s,s+.1f,java.awt.Color.HSBtoRGB(i/55f,1,1),0);
            for(int j=0;j<2;j++) RenderUtil.Render2D.rect(x+(75+j*2)*s,ay+i*s,2*s,s+.1f,((i/2+j)%2==0)?0xFFBBBBBB:0xFF666666,0);
            RenderUtil.Render2D.rect(x+75*s,ay+i*s,4*s,s+.1f,((255-i*255/55)<<24)|(setting.getValue()&0xFFFFFF),0);
        }
        float cx=ax+Math.max(2.5f*s,Math.min(53.5f*s,saturation*56*s));
        float cy=ay+Math.max(2.5f*s,Math.min(53.5f*s,(1-brightness)*56*s));
        RenderUtil.Render2D.outline(cx-2.5f*s,cy-2.5f*s,5*s,5*s,.8f*s,0xFFFFFFFF,3*s);
        RenderUtil.Render2D.rect(x+65*s,ay+hue*55*s,6*s,s,0xFFFFFFFF,.3f*s);
        RenderUtil.Render2D.rect(x+74*s,ay+(1-alpha)*55*s,6*s,s,0xFFFFFFFF,.3f*s);
    }
}
