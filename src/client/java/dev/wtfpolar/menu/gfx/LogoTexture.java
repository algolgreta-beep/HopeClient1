package dev.wtfpolar.menu.gfx;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import javax.imageio.ImageIO;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.LoggerFactory;

public final class LogoTexture {
   private static int tex;
   private static boolean failed;

   private LogoTexture() {
   }

   public static int get() {
      if (tex == 0 && !failed) {
         try (InputStream in = LogoTexture.class.getResourceAsStream("/assets/client/textures/menu/logo.png")) {
            BufferedImage img = ImageIO.read(in);
            int w = img.getWidth();
            int h = img.getHeight();
            int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
            ByteBuffer buf = MemoryUtil.memAlloc(w * h * 4);

            for (int v : argb) {
               int a = v >>> 24;
               buf.put((byte)((v >> 16 & 0xFF) * a / 255)).put((byte)((v >> 8 & 0xFF) * a / 255)).put((byte)((v & 0xFF) * a / 255)).put((byte)a);
            }

            buf.flip();
            tex = GL11.glGenTextures();
            GL11.glBindTexture(3553, tex);
            GL11.glTexImage2D(3553, 0, 32856, w, h, 0, 6408, 5121, buf);
            MemoryUtil.memFree(buf);
            GL30.glGenerateMipmap(3553);
            GL11.glTexParameteri(3553, 10241, 9987);
            GL11.glTexParameteri(3553, 10240, 9729);
            GL11.glTexParameteri(3553, 10242, 33071);
            GL11.glTexParameteri(3553, 10243, 33071);
         } catch (Exception var13) {
            failed = true;
            LoggerFactory.getLogger("AppleMenu").error("Logo texture failed", var13);
         }

         return tex;
      } else {
         return tex;
      }
   }
}
