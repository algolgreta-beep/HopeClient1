package dev.wtfpolar.menu.gfx;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.slf4j.LoggerFactory;

public final class PlayerMenuIcons {
    private static final Map<String, List<Shape>> vectors = new HashMap<>();
    private static final Map<String, Integer> textures = new LinkedHashMap<>(16, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Integer> entry) {
            if (size() <= 12) return false;
            MenuGL.deleteTexture(entry.getValue());
            return true;
        }
    };
    private PlayerMenuIcons() { }
    private static double number(Element e, String name) { return Double.parseDouble(e.getAttribute(name)); }

    private static List<Shape> load(String file) {
        try (InputStream in = PlayerMenuIcons.class.getResourceAsStream("/assets/client/textures/menu/icons/" + file + ".svg")) {
            if (in == null) throw new IllegalStateException("Missing SVG: " + file);
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var root = factory.newDocumentBuilder().parse(in).getDocumentElement();
            if (!"0 0 128 128".equals(root.getAttribute("viewBox"))) throw new IllegalArgumentException("Unexpected viewBox");
            List<Shape> shapes = new ArrayList<>();
            var nodes = root.getChildNodes();
            for (int i=0; i<nodes.getLength(); i++) {
                if (!(nodes.item(i) instanceof Element e)) continue;
                switch (e.getTagName()) {
                    case "circle" -> {
                        double r=number(e,"r");
                        shapes.add(new Ellipse2D.Double(number(e,"cx")-r,number(e,"cy")-r,r*2,r*2));
                    }
                    case "rect" -> {
                        double rx=number(e,"rx");
                        shapes.add(new RoundRectangle2D.Double(number(e,"x"),number(e,"y"),number(e,"width"),number(e,"height"),rx*2,rx*2));
                    }
                    default -> throw new IllegalArgumentException("Unsupported menu SVG primitive: "+e.getTagName());
                }
            }
            return List.copyOf(shapes);
        } catch (Exception error) {
            LoggerFactory.getLogger("AppleMenu").error("Cannot load menu SVG: "+file,error);
            return List.of();
        }
    }
    private static int texture(String file,int pixels) {
        List<Shape> shapes=vectors.computeIfAbsent(file,PlayerMenuIcons::load);
        if(shapes.isEmpty())return 0;
        String key=file+":"+pixels;
        Integer cached=textures.get(key);
        if(cached!=null)return cached;
        BufferedImage image=new BufferedImage(pixels,pixels,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
            g.scale(pixels/128.0,pixels/128.0);
            g.setColor(Color.WHITE);
            for(Shape shape:shapes)g.fill(shape);
        } finally { g.dispose(); }
        int texture=IconCache.uploadRGBA(image);
        textures.put(key,texture);
        return texture;
    }
    public static void draw(boolean singleplayer,float cx,float cy,float size,int tint) {
        int pixels=Math.max(16,Math.min(512,Math.round(MenuGL.px(size)*2)));
        int tex=texture(singleplayer?"singleplayer":"multiplayer",pixels);
        if(tex!=0)MenuGL.texture(tex,cx-size/2,cy-size/2,size,size,tint,0,-1,true);
        else TextCache.icon(TextCache.Face.FA,singleplayer?61447:61632,size*.75F,cx,cy,tint);
    }
}
