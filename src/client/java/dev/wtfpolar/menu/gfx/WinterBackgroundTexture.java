package dev.wtfpolar.menu.gfx;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import javax.imageio.ImageIO;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.LoggerFactory;

public final class WinterBackgroundTexture {
   private static int texture;
   private static boolean failed;

   private WinterBackgroundTexture() {}

   public static int get() {
      if (texture != 0 || failed) return texture;
      try (InputStream in = WinterBackgroundTexture.class.getResourceAsStream(
            "/assets/client/textures/mainmenu/winter-ja2h-wide.png")) {
         if (in == null) throw new IllegalStateException("Winter menu artwork is missing");
         BufferedImage image = ImageIO.read(in);
         int width = image.getWidth();
         int height = image.getHeight();
         int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
         ByteBuffer buffer = MemoryUtil.memAlloc(width * height * 4);
         try {
            for (int pixel : pixels) {
               buffer.put((byte) (pixel >> 16)).put((byte) (pixel >> 8))
                     .put((byte) pixel).put((byte) (pixel >>> 24));
            }
            buffer.flip();
            texture = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8,
                  width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
         } finally {
            MemoryUtil.memFree(buffer);
         }
      } catch (Exception e) {
         failed = true;
         LoggerFactory.getLogger("AppleMenu").error("Winter menu artwork failed", e);
      }
      return texture;
   }
}
