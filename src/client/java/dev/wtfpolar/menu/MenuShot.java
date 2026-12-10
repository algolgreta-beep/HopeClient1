package dev.wtfpolar.menu;

import dev.wtfpolar.menu.gfx.MenuGL;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import javax.imageio.ImageIO;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

final class MenuShot {
   static final String DIR = System.getProperty("apple.menuShot");
   static final Object[][] SCRIPT = new Object[][]{
      {2.0F, 1700.0F, 900.0F, 1, "menu"},
      {2.6F, 300.0F, 690.0F, 0, null},
      {3.2F, 300.0F, 690.0F, 1, "menu_hover_chip"},
      {3.6F, 560.0F, 520.0F, 0, null},
      {4.3F, 560.0F, 520.0F, 1, "menu_hover_card"},
      {4.5F, 1290.0F, 520.0F, 0, null},
      {5.6F, 1290.0F, 520.0F, 1, "menu_melt"},
      {5.8F, 1700.0F, 900.0F, 2, null},
      {6.5F, 1700.0F, 900.0F, 1, "accounts"},
      {6.7F, 700.0F, 510.0F, 0, null},
      {7.4F, 700.0F, 510.0F, 1, "accounts_hover"},
      {7.6F, 1700.0F, 900.0F, 5, null},
      {8.2F, 1700.0F, 900.0F, 1, "accounts_empty"},
      {8.4F, 1700.0F, 900.0F, 9, null}
   };

   private MenuShot() {
   }

   static boolean active() {
      return DIR != null;
   }

   static void capture(String name) {
      int w = MenuGL.viewWidth();
      int h = MenuGL.viewHeight();
      ByteBuffer buf = MemoryUtil.memAlloc(w * h * 4);
      GL11.glReadPixels(0, 0, w, h, 6408, 5121, buf);
      BufferedImage img = new BufferedImage(w, h, 1);

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            int i = ((h - 1 - y) * w + x) * 4;
            img.setRGB(x, y, (buf.get(i) & 255) << 16 | (buf.get(i + 1) & 255) << 8 | buf.get(i + 2) & 255);
         }
      }

      MemoryUtil.memFree(buf);

      try {
         File dir = new File(DIR);
         dir.mkdirs();
         ImageIO.write(img, "png", new File(dir, name + ".png"));
      } catch (Exception var8) {
      }
   }
}
