package dev.wtfpolar.menu.gfx;

import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

public final class WarpQuad {
   private static final String VERTEX = "#version 330 core\n"
         + "layout(location = 0) in vec2 aPos;\n"
         + "layout(location = 1) in vec3 aUvq;\n"
         + "uniform vec2 uView;\n"
         + "out vec3 vUvq;\n"
         + "void main() {\n"
         + "    vUvq = aUvq;\n"
         + "    gl_Position = vec4(aPos.x / uView.x * 2.0 - 1.0, 1.0 - aPos.y / uView.y * 2.0, 0.0, 1.0);\n"
         + "}\n";
   private static final String FRAGMENT = "#version 330 core\n"
         + "in vec3 vUvq;\n"
         + "uniform sampler2D uTex;\n"
         + "uniform vec4 uColor;\n"
         + "out vec4 frag;\n"
         + "void main() {\n"
         + "    vec4 c = texture(uTex, vUvq.xy / max(vUvq.z, 0.00001));\n"
         + "    frag = c * uColor;\n"
         + "}\n";
   private static final float[] CORNERS = {0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 0.0F, 1.0F};
   private final FloatBuffer data = BufferUtils.createFloatBuffer(30);
   private int program;
   private int vao;
   private int vbo;
   private boolean ready;
   private boolean failed;

   public boolean failed() {
      return this.failed;
   }

   private boolean init() {
      if (this.ready) {
         return true;
      }

      if (this.failed) {
         return false;
      }

      int vs = this.compile(35633, VERTEX);
      int fs = this.compile(35632, FRAGMENT);
      if (vs == 0 || fs == 0) {
         this.failed = true;
         return false;
      }

      this.program = GL20.glCreateProgram();
      GL20.glAttachShader(this.program, vs);
      GL20.glAttachShader(this.program, fs);
      GL20.glLinkProgram(this.program);
      GL20.glDeleteShader(vs);
      GL20.glDeleteShader(fs);
      if (GL20.glGetProgrami(this.program, 35714) == 0) {
         this.failed = true;
         return false;
      }

      this.vao = GL30.glGenVertexArrays();
      this.vbo = GL15.glGenBuffers();
      GL30.glBindVertexArray(this.vao);
      GL15.glBindBuffer(34962, this.vbo);
      GL15.glBufferData(34962, 120L, 35044);
      GL20.glEnableVertexAttribArray(0);
      GL20.glVertexAttribPointer(0, 2, 5126, false, 20, 0L);
      GL20.glEnableVertexAttribArray(1);
      GL20.glVertexAttribPointer(1, 3, 5126, false, 20, 8L);
      GL30.glBindVertexArray(0);
      GL15.glBindBuffer(34962, 0);
      this.ready = true;
      return true;
   }

   private int compile(int type, String source) {
      int shader = GL20.glCreateShader(type);
      GL20.glShaderSource(shader, source);
      GL20.glCompileShader(shader);
      return GL20.glGetShaderi(shader, 35713) == 0 ? 0 : shader;
   }

   public void draw(int texture, Homography homography, float scale, float offsetX, float offsetY, int viewW, int viewH,
         float red, float green, float blue, float alpha) {
      if (!this.init()) {
         return;
      }

      this.data.clear();
      int[] order = {0, 1, 2, 0, 2, 3};
      for (int index : order) {
         float u = CORNERS[index * 2];
         float v = CORNERS[index * 2 + 1];
         double w = homography.w(u, v);
         this.data.put(offsetX + (float)homography.x(u, v) * scale);
         this.data.put(offsetY + (float)homography.y(u, v) * scale);
         this.data.put(u * (float)w);
         this.data.put(v * (float)w);
         this.data.put((float)w);
      }

      this.data.flip();
      GL20.glUseProgram(this.program);
      GL20.glUniform2f(GL20.glGetUniformLocation(this.program, "uView"), (float)viewW, (float)viewH);
      GL20.glUniform4f(GL20.glGetUniformLocation(this.program, "uColor"), red, green, blue, alpha);
      GL20.glUniform1i(GL20.glGetUniformLocation(this.program, "uTex"), 0);
      GL13.glActiveTexture(33984);
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
      GL11.glEnable(3042);
      GL11.glBlendFunc(1, 771);
      GL11.glDisable(2929);
      GL11.glDisable(2884);
      GL11.glDisable(3089);
      GL30.glBindVertexArray(this.vao);
      GL15.glBindBuffer(34962, this.vbo);
      GL15.glBufferSubData(34962, 0L, this.data);
      GL11.glDrawArrays(4, 0, 6);
      GL30.glBindVertexArray(0);
      GL15.glBindBuffer(34962, 0);
      GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
      GL20.glUseProgram(0);
   }
}
