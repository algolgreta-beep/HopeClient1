package dev.wtfpolar.menu.gfx;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

public final class PanelBuffer {
   private int fbo;
   private int texture;
   private int width;
   private int height;

   public void ensure(int w, int h) {
      if (this.fbo != 0 && this.width == w && this.height == h) {
         return;
      }

      this.dispose();
      this.width = w;
      this.height = h;
      this.texture = GL11.glGenTextures();
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.texture);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
      GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
      this.fbo = GL30.glGenFramebuffers();
      GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, this.fbo);
      GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, this.texture, 0);
      GL11.glViewport(0, 0, w, h);
      GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
      GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
      GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
   }

   public void begin() {
      GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, this.fbo);
      GL11.glViewport(0, 0, this.width, this.height);
      GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
      GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
   }

   public void end() {
      GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
   }

   public int framebuffer() {
      return this.fbo;
   }

   public int texture() {
      return this.texture;
   }

   public int width() {
      return this.width;
   }

   public int height() {
      return this.height;
   }

   public boolean ready() {
      return this.fbo != 0;
   }

   public void dispose() {
      if (this.fbo != 0) {
         GL30.glDeleteFramebuffers(this.fbo);
         this.fbo = 0;
      }

      if (this.texture != 0) {
         GL11.glDeleteTextures(this.texture);
         this.texture = 0;
      }
   }
}