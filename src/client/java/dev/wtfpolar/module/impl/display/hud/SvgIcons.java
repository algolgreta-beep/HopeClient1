package dev.wtfpolar.module.impl.display.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

final class SvgIcons {
    private static final String DIR = "/assets/client/textures/hud2/svg/";
    private static final Map<String, Path2D> paths = new HashMap<>();
    private static final Map<String, String> textures = new HashMap<>();

    private SvgIcons() {
    }

    static String texture(String name, float sizeOnScreen) {
        Path2D path = paths.computeIfAbsent(name, SvgIcons::load);
        if (path.getCurrentPoint() == null) return null;
        int px = Math.max(8, Math.min(256, (int) Math.ceil(sizeOnScreen)));
        px = (px + 3) & ~3;
        String key = name + "_" + px;
        String cached = textures.get(key);
        if (cached != null) return cached;
        Identifier id = Identifier.of("apple", "hud_svg/" + key.replaceAll("[^a-z0-9_\\-]", "_"));
        try {
            NativeImage image = rasterize(path, px);
            MinecraftClient.getInstance().getTextureManager()
                    .registerTexture(id, new NativeImageBackedTexture(id::toString, image));
            textures.put(key, id.toString());
            return id.toString();
        } catch (Throwable t) {
            textures.put(key, null);
            return null;
        }
    }

    private static NativeImage rasterize(Path2D path, int px) {
        var b = path.getBounds2D();
        double side = Math.max(b.getWidth(), b.getHeight());
        BufferedImage img = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            double k = px / side;
            AffineTransform t = new AffineTransform();
            t.translate((px - b.getWidth() * k) / 2.0, (px - b.getHeight() * k) / 2.0);
            t.scale(k, k);
            t.translate(-b.getX(), -b.getY());
            g.setColor(Color.WHITE);
            g.fill(t.createTransformedShape(path));
        } finally {
            g.dispose();
        }
        NativeImage out = new NativeImage(px, px, true);
        for (int y = 0; y < px; y++) {
            for (int x = 0; x < px; x++) {
                int argb = img.getRGB(x, y);
                out.setColorArgb(x, y, argb);
            }
        }
        return out;
    }

    private static Path2D load(String name) {
        Path2D all = new Path2D.Double(Path2D.WIND_NON_ZERO);
        try (InputStream in = SvgIcons.class.getResourceAsStream(DIR + name + ".svg")) {
            if (in == null) return all;
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            Element root = factory.newDocumentBuilder().parse(in).getDocumentElement();
            NodeList list = root.getElementsByTagName("path");
            for (int i = 0; i < list.getLength(); i++) {
                Element e = (Element) list.item(i);
                if ("none".equals(e.getAttribute("fill"))) continue;
                all.append(parse(e.getAttribute("d")), false);
            }
        } catch (Throwable ignored) {
            return new Path2D.Double();
        }
        return all;
    }


    private static final class Reader {
        final String s;
        int i;

        Reader(String s) {
            this.s = s;
        }

        void skip() {
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == ' ' || c == ',' || c == '\n' || c == '\t' || c == '\r') i++;
                else break;
            }
        }

        boolean hasNumber() {
            skip();
            if (i >= s.length()) return false;
            char c = s.charAt(i);
            return (c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.';
        }

        double num() {
            skip();
            int start = i;
            if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
            boolean dot = false;
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c >= '0' && c <= '9') i++;
                else if (c == '.' && !dot) {
                    dot = true;
                    i++;
                } else if ((c == 'e' || c == 'E')) {
                    i++;
                    if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
                } else break;
            }
            return Double.parseDouble(s.substring(start, i));
        }

        boolean flag() {
            skip();
            char c = s.charAt(i++);
            return c == '1';
        }
    }

    static Path2D parse(String d) {
        Path2D p = new Path2D.Double(Path2D.WIND_NON_ZERO);
        Reader r = new Reader(d);
        double x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0;
        char cmd = 0, prev = 0;
        while (true) {
            r.skip();
            if (r.i >= d.length()) break;
            char c = d.charAt(r.i);
            if (Character.isLetter(c) && c != 'e' && c != 'E') {
                cmd = c;
                r.i++;
            } else if (cmd == 0) {
                break;
            }
            boolean rel = Character.isLowerCase(cmd);
            switch (Character.toUpperCase(cmd)) {
                case 'M' -> {
                    x = r.num() + (rel ? x : 0);
                    y = r.num() + (rel ? y : 0);
                    p.moveTo(x, y);
                    sx = x;
                    sy = y;
                    cmd = rel ? 'l' : 'L';
                }
                case 'L' -> {
                    x = r.num() + (rel ? x : 0);
                    y = r.num() + (rel ? y : 0);
                    p.lineTo(x, y);
                }
                case 'H' -> {
                    x = r.num() + (rel ? x : 0);
                    p.lineTo(x, y);
                }
                case 'V' -> {
                    y = r.num() + (rel ? y : 0);
                    p.lineTo(x, y);
                }
                case 'C' -> {
                    double x1 = r.num() + (rel ? x : 0), y1 = r.num() + (rel ? y : 0);
                    double x2 = r.num() + (rel ? x : 0), y2 = r.num() + (rel ? y : 0);
                    double ex = r.num() + (rel ? x : 0), ey = r.num() + (rel ? y : 0);
                    p.curveTo(x1, y1, x2, y2, ex, ey);
                    cx = x2;
                    cy = y2;
                    x = ex;
                    y = ey;
                }
                case 'S' -> {
                    boolean smooth = "CcSs".indexOf(prev) >= 0;
                    double x1 = smooth ? 2 * x - cx : x, y1 = smooth ? 2 * y - cy : y;
                    double x2 = r.num() + (rel ? x : 0), y2 = r.num() + (rel ? y : 0);
                    double ex = r.num() + (rel ? x : 0), ey = r.num() + (rel ? y : 0);
                    p.curveTo(x1, y1, x2, y2, ex, ey);
                    cx = x2;
                    cy = y2;
                    x = ex;
                    y = ey;
                }
                case 'Q' -> {
                    double x1 = r.num() + (rel ? x : 0), y1 = r.num() + (rel ? y : 0);
                    double ex = r.num() + (rel ? x : 0), ey = r.num() + (rel ? y : 0);
                    p.quadTo(x1, y1, ex, ey);
                    cx = x1;
                    cy = y1;
                    x = ex;
                    y = ey;
                }
                case 'T' -> {
                    boolean smooth = "QqTt".indexOf(prev) >= 0;
                    double x1 = smooth ? 2 * x - cx : x, y1 = smooth ? 2 * y - cy : y;
                    double ex = r.num() + (rel ? x : 0), ey = r.num() + (rel ? y : 0);
                    p.quadTo(x1, y1, ex, ey);
                    cx = x1;
                    cy = y1;
                    x = ex;
                    y = ey;
                }
                case 'A' -> {
                    double rx = r.num(), ry = r.num(), rot = r.num();
                    boolean large = r.flag(), sweep = r.flag();
                    double ex = r.num() + (rel ? x : 0), ey = r.num() + (rel ? y : 0);
                    arc(p, x, y, rx, ry, rot, large, sweep, ex, ey);
                    x = ex;
                    y = ey;
                }
                case 'Z' -> {
                    p.closePath();
                    x = sx;
                    y = sy;
                }
                default -> {
                    return p;
                }
            }
            prev = cmd;
            if (Character.toUpperCase(cmd) == 'Z') {
                cmd = 0;
                r.skip();
                if (r.i < d.length() && !Character.isLetter(d.charAt(r.i))) break;
            }
        }
        return p;
    }

    private static void arc(Path2D p, double x0, double y0, double rx, double ry, double angle,
                            boolean large, boolean sweep, double x, double y) {
        if (x0 == x && y0 == y) return;
        if (rx == 0 || ry == 0) {
            p.lineTo(x, y);
            return;
        }
        rx = Math.abs(rx);
        ry = Math.abs(ry);
        double phi = Math.toRadians(angle % 360.0);
        double cos = Math.cos(phi), sin = Math.sin(phi);
        double dx2 = (x0 - x) / 2.0, dy2 = (y0 - y) / 2.0;
        double x1 = cos * dx2 + sin * dy2;
        double y1 = -sin * dx2 + cos * dy2;
        double lambda = (x1 * x1) / (rx * rx) + (y1 * y1) / (ry * ry);
        if (lambda > 1) {
            double s = Math.sqrt(lambda);
            rx *= s;
            ry *= s;
        }
        double num = rx * rx * ry * ry - rx * rx * y1 * y1 - ry * ry * x1 * x1;
        double den = rx * rx * y1 * y1 + ry * ry * x1 * x1;
        double coef = Math.sqrt(Math.max(0, num / den)) * (large == sweep ? -1 : 1);
        double cx1 = coef * (rx * y1 / ry);
        double cy1 = coef * -(ry * x1 / rx);
        double cx = cos * cx1 - sin * cy1 + (x0 + x) / 2.0;
        double cy = sin * cx1 + cos * cy1 + (y0 + y) / 2.0;
        double ux = (x1 - cx1) / rx, uy = (y1 - cy1) / ry;
        double vx = (-x1 - cx1) / rx, vy = (-y1 - cy1) / ry;
        double start = Math.toDegrees(Math.atan2(uy, ux));
        double extent = Math.toDegrees(Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy));
        if (!sweep && extent > 0) extent -= 360;
        else if (sweep && extent < 0) extent += 360;
        Arc2D.Double a = new Arc2D.Double(cx - rx, cy - ry, rx * 2, ry * 2, -start, -extent, Arc2D.OPEN);
        AffineTransform t = AffineTransform.getRotateInstance(phi, cx, cy);
        p.append(t.createTransformedShape(a).getPathIterator(null), true);
    }
}
