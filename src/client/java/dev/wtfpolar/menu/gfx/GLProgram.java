package dev.wtfpolar.menu.gfx;

import java.util.HashMap;
import java.util.Map;
import org.lwjgl.opengl.GL20;

final class GLProgram {
   final int id;
   private final Map<String, Integer> locations = new HashMap<>();

   GLProgram(String name, String vertex, String fragment) {
      int vs = compile(name, 35633, vertex);
      int fs = compile(name, 35632, fragment);
      this.id = GL20.glCreateProgram();
      GL20.glAttachShader(this.id, vs);
      GL20.glAttachShader(this.id, fs);
      GL20.glBindAttribLocation(this.id, 0, "aPos");
      GL20.glBindAttribLocation(this.id, 1, "aUv");
      GL20.glLinkProgram(this.id);
      if (GL20.glGetProgrami(this.id, 35714) == 0) {
         throw new IllegalStateException("[AppleMenu] link " + name + ": " + GL20.glGetProgramInfoLog(this.id));
      } else {
         GL20.glDeleteShader(vs);
         GL20.glDeleteShader(fs);
      }
   }

   private static int compile(String name, int type, String source) {
      int shader = GL20.glCreateShader(type);
      GL20.glShaderSource(shader, source);
      GL20.glCompileShader(shader);
      if (GL20.glGetShaderi(shader, 35713) == 0) {
         throw new IllegalStateException("[AppleMenu] compile " + name + ": " + GL20.glGetShaderInfoLog(shader));
      } else {
         return shader;
      }
   }

   int loc(String name) {
      Integer cached = this.locations.get(name);
      if (cached == null) {
         cached = GL20.glGetUniformLocation(this.id, name);
         this.locations.put(name, cached);
      }

      return cached;
   }

   void set1(String name, float v) {
      GL20.glUniform1f(this.loc(name), v);
   }

   void set1i(String name, int v) {
      GL20.glUniform1i(this.loc(name), v);
   }

   void set2(String name, float a, float b) {
      GL20.glUniform2f(this.loc(name), a, b);
   }

   void set3(String name, float a, float b, float c) {
      GL20.glUniform3f(this.loc(name), a, b, c);
   }

   void set4(String name, float a, float b, float c, float d) {
      GL20.glUniform4f(this.loc(name), a, b, c, d);
   }

   void color(String name, int argb, float alphaMul) {
      GL20.glUniform4f(this.loc(name), (argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F, (argb >>> 24) / 255.0F * alphaMul);
   }
}
