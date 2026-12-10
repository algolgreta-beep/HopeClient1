package dev.wtfpolar.effects.pulse;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL33C;

final class ShahedLegacyGpuRenderer {
   private static int fire;
   private static int up;
   private static int vao;
   private static int vertices;
   private static int uniforms;
   private static int noise;
   private static int volume;
   private static int volumeFbo;
   private static int outputFbo;
   private static int nearest;
   private static int linear;
   private static int width;
   private static int height;
   private static final ByteBuffer FIRE = BufferUtils.createByteBuffer(416);
   private static final ByteBuffer UP = BufferUtils.createByteBuffer(80);

   private ShahedLegacyGpuRenderer() {
   }

   static boolean render(int color, int depth, int fullWidth, int fullHeight, Matrix4f viewProjection, Vec3d camera, List<ShahedVisual> visuals, long now) {
      if (visuals.isEmpty()) {
         return false;
      }

      if (color > 0 && depth > 0 && fullWidth > 0 && fullHeight > 0) {
         CompletableFuture<ByteBuffer> noiseData = ShahedNoiseAtlas.data();
         if (!noiseData.isDone()) {
            return false;
         }

         try (ShahedLegacyGpuRenderer.State ignored = new ShahedLegacyGpuRenderer.State()) {
            if (fire == 0) {
               initialize(noiseData.join());
            }

            targets(fullWidth, fullHeight, color);
            GL33C.glDisable(2929);
            GL33C.glDepthMask(false);
            GL33C.glDisable(2884);
            GL33C.glDisable(3089);
            GL33C.glDisable(36281);
            GL33C.glColorMask(true, true, true, true);
            GL33C.glEnable(3042);
            GL33C.glBlendEquationSeparate(32774, 32774);
            GL33C.glBlendFuncSeparate(1, 771, 1, 771);
            GL33C.glBindVertexArray(vao);
            GL33C.glBindBufferBase(35345, 0, uniforms);
            Matrix4f inverse = new Matrix4f(viewProjection).invert();
            double scale = (double)fullWidth / width;
            GL33C.glBindFramebuffer(36009, volumeFbo);
            GL33C.glViewport(0, 0, width, height);
            GL33C.glClearBufferfv(6144, 0, new float[]{0.0F, 0.0F, 0.0F, 0.0F});
            int count = 0;

            for (ShahedVisual visual : visuals) {
               if (count == 16) {
                  break;
               }

               double elapsed = (now - visual.startedAtNanos()) * 1.0E-9;
               if (!(elapsed < 1.9) && !(elapsed >= 4.2)) {
                  double tau = elapsed - 1.9;
                  Vec3d cameraLocal = camera.subtract(visual.origin());
                  ShahedFireUniforms.fire(FIRE, inverse, cameraLocal, scale, tau, visual.blast().fireParameters(cameraLocal, tau), false);
                  upload(FIRE);
                  GL33C.glUseProgram(fire);
                  texture(0, depth, nearest);
                  texture(1, noise, linear);
                  GL33C.glDrawArrays(4, 0, 3);
                  count++;
               }
            }

            if (count > 0) {
               ShahedFireUniforms.up(UP, inverse, scale, false);
               upload(UP);
               GL33C.glBindFramebuffer(36009, outputFbo);
               GL33C.glViewport(0, 0, fullWidth, fullHeight);
               GL33C.glUseProgram(up);
               texture(0, depth, nearest);
               texture(1, volume, linear);
               GL33C.glDrawArrays(4, 0, 3);
            }

            return true;
         }
      } else {
         return false;
      }
   }

   private static void initialize(ByteBuffer data) {
      fire = program("shahed_fire", "ShahedFire", "NoiseAtlas");
      up = program("shahed_up", "ShahedUp", "Volume");
      vao = GL33C.glGenVertexArrays();
      GL33C.glBindVertexArray(vao);
      vertices = GL33C.glGenBuffers();
      GL33C.glBindBuffer(34962, vertices);
      GL33C.glBufferData(34962, new float[]{-1.0F, -1.0F, 0.0F, 0.0F, 0.0F, 3.0F, -1.0F, 0.0F, 2.0F, 0.0F, -1.0F, 3.0F, 0.0F, 0.0F, 2.0F}, 35044);
      GL33C.glEnableVertexAttribArray(0);
      GL33C.glVertexAttribPointer(0, 3, 5126, false, 20, 0L);
      GL33C.glEnableVertexAttribArray(1);
      GL33C.glVertexAttribPointer(1, 2, 5126, false, 20, 12L);
      uniforms = GL33C.glGenBuffers();
      GL33C.glBindBuffer(35345, uniforms);
      GL33C.glBufferData(35345, 416L, 35040);
      nearest = sampler(9728);
      linear = sampler(9729);
      noise = GL33C.glGenTextures();
      texture(1, noise, linear);
      GL33C.glBindBuffer(35052, 0);
      GL33C.glPixelStorei(3317, 1);
      GL33C.glPixelStorei(3314, 0);
      GL33C.glPixelStorei(3316, 0);
      GL33C.glPixelStorei(3315, 0);
      GL33C.glTexImage2D(3553, 0, 33323, 528, 528, 0, 33319, 5121, data.duplicate());
      volume = GL33C.glGenTextures();
      volumeFbo = GL33C.glGenFramebuffers();
      outputFbo = GL33C.glGenFramebuffers();
   }

   private static int sampler(int filter) {
      int id = GL33C.glGenSamplers();
      GL33C.glSamplerParameteri(id, 10241, filter);
      GL33C.glSamplerParameteri(id, 10240, filter);
      GL33C.glSamplerParameteri(id, 10242, 33071);
      GL33C.glSamplerParameteri(id, 10243, 33071);
      GL33C.glSamplerParameteri(id, 34892, 0);
      return id;
   }

   private static void targets(int fullWidth, int fullHeight, int color) {
      int w = Math.max(1, fullWidth / 2);
      int h = Math.max(1, fullHeight / 2);
      if (width != w || height != h) {
         texture(1, volume, linear);
         GL33C.glBindBuffer(35052, 0);
         GL33C.glTexImage2D(3553, 0, 32856, w, h, 0, 6408, 5121, (ByteBuffer)null);
         width = w;
         height = h;
      }

      attach(volumeFbo, volume);
      attach(outputFbo, color);
   }

   private static void attach(int fbo, int color) {
      GL33C.glBindFramebuffer(36009, fbo);
      GL33C.glFramebufferTexture2D(36009, 36064, 3553, color, 0);
      if (GL33C.glCheckFramebufferStatus(36009) != 36053) {
         throw new IllegalStateException("Incomplete SHAHED framebuffer");
      }
   }

   private static void texture(int unit, int texture, int sampler) {
      GL33C.glActiveTexture(33984 + unit);
      GL33C.glBindTexture(3553, texture);
      GL33C.glBindSampler(unit, sampler);
   }

   private static void upload(ByteBuffer bytes) {
      GL33C.glBindBuffer(35345, uniforms);
      GL33C.glBufferSubData(35345, 0L, bytes);
   }

   private static int program(String fragment, String block, String secondTexture) {
      int vertex = shader(35633, "shahed_fullscreen.vsh");
      int pixel = shader(35632, fragment + ".fsh");
      int result = GL33C.glCreateProgram();

      try {
         GL33C.glAttachShader(result, vertex);
         GL33C.glAttachShader(result, pixel);
         GL33C.glLinkProgram(result);
         if (GL33C.glGetProgrami(result, 35714) == 0) {
            throw new IllegalStateException(GL33C.glGetProgramInfoLog(result));
         } else {
            GL33C.glUseProgram(result);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(result, "SceneDepth"), 0);
            GL33C.glUniform1i(GL33C.glGetUniformLocation(result, secondTexture), 1);
            int index = GL33C.glGetUniformBlockIndex(result, block);
            int expected = block.equals("ShahedFire") ? 416 : 80;
            if (index != -1 && GL33C.glGetActiveUniformBlocki(result, index, 35392) == expected) {
               GL33C.glUniformBlockBinding(result, index, 0);
               return result;
            } else {
               throw new IllegalStateException("SHAHED shader ABI mismatch: " + block);
            }
         }
      } catch (RuntimeException error) {
         GL33C.glDeleteProgram(result);
         throw error;
      } finally {
         GL33C.glDeleteShader(vertex);
         GL33C.glDeleteShader(pixel);
      }
   }

   private static int shader(int type, String name) {
      String source;
      try (InputStream stream = ShahedLegacyGpuRenderer.class.getResourceAsStream("/assets/killeffect_java/shaders/core/" + name)) {
         if (stream == null) {
            throw new IOException("Missing " + name);
         }

         source = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
      } catch (IOException error) {
         throw new IllegalStateException("Cannot load SHAHED shader", error);
      }

      int shader = GL33C.glCreateShader(type);
      GL33C.glShaderSource(shader, source);
      GL33C.glCompileShader(shader);
      if (GL33C.glGetShaderi(shader, 35713) == 0) {
         String message = GL33C.glGetShaderInfoLog(shader);
         GL33C.glDeleteShader(shader);
         throw new IllegalStateException(name + ": " + message);
      } else {
         return shader;
      }
   }

   static void close() {
      GL33C.glDeleteProgram(fire);
      GL33C.glDeleteProgram(up);
      GL33C.glDeleteVertexArrays(vao);
      GL33C.glDeleteBuffers(vertices);
      GL33C.glDeleteBuffers(uniforms);
      GL33C.glDeleteTextures(noise);
      GL33C.glDeleteTextures(volume);
      GL33C.glDeleteFramebuffers(volumeFbo);
      GL33C.glDeleteFramebuffers(outputFbo);
      GL33C.glDeleteSamplers(nearest);
      GL33C.glDeleteSamplers(linear);
      height = 0;
      width = 0;
      linear = 0;
      nearest = 0;
      outputFbo = 0;
      volumeFbo = 0;
      volume = 0;
      noise = 0;
      uniforms = 0;
      vertices = 0;
      vao = 0;
      up = 0;
      fire = 0;
   }

   private static final class State implements AutoCloseable {
      final int program = GL33C.glGetInteger(35725);
      final int vao = GL33C.glGetInteger(34229);
      final int array = GL33C.glGetInteger(34964);
      final int uniform = GL33C.glGetInteger(35368);
      final int indexedUniform = GL33C.glGetIntegeri(35368, 0);
      final long uniformStart = GL33C.glGetInteger64i(35369, 0);
      final long uniformSize = GL33C.glGetInteger64i(35370, 0);
      final int draw = GL33C.glGetInteger(36006);
      final int read = GL33C.glGetInteger(36010);
      final int active = GL33C.glGetInteger(34016);
      final int unpack = GL33C.glGetInteger(35055);
      final int alignment = GL33C.glGetInteger(3317);
      final int rowLength = GL33C.glGetInteger(3314);
      final int skipPixels = GL33C.glGetInteger(3316);
      final int skipRows = GL33C.glGetInteger(3315);
      final int srcRgb = GL33C.glGetInteger(32969);
      final int dstRgb = GL33C.glGetInteger(32968);
      final int srcAlpha = GL33C.glGetInteger(32971);
      final int dstAlpha = GL33C.glGetInteger(32970);
      final int eqRgb = GL33C.glGetInteger(32777);
      final int eqAlpha = GL33C.glGetInteger(34877);
      final boolean blend = GL33C.glIsEnabled(3042);
      final boolean depth = GL33C.glIsEnabled(2929);
      final boolean cull = GL33C.glIsEnabled(2884);
      final boolean scissor = GL33C.glIsEnabled(3089);
      final boolean srgb = GL33C.glIsEnabled(36281);
      final boolean depthMask = GL33C.glGetBoolean(2930);
      final int[] viewport = new int[4];
      final int[] textures = new int[2];
      final int[] samplers = new int[2];
      final ByteBuffer colorMask = BufferUtils.createByteBuffer(4);

      State() {
         GL33C.glGetIntegerv(2978, this.viewport);
         GL33C.glGetBooleanv(3107, this.colorMask);

         for (int i = 0; i < 2; i++) {
            GL33C.glActiveTexture(33984 + i);
            this.textures[i] = GL33C.glGetInteger(32873);
            this.samplers[i] = GL33C.glGetIntegeri(35097, i);
         }

         GL33C.glActiveTexture(this.active);
      }

      @Override
      public void close() {
         GL33C.glUseProgram(this.program);
         GL33C.glBindVertexArray(this.vao);
         GL33C.glBindBuffer(34962, this.array);
         if (this.indexedUniform != 0 && this.uniformSize > 0L) {
            GL33C.glBindBufferRange(35345, 0, this.indexedUniform, this.uniformStart, this.uniformSize);
         } else {
            GL33C.glBindBufferBase(35345, 0, this.indexedUniform);
         }

         GL33C.glBindBuffer(35345, this.uniform);
         GL33C.glBindFramebuffer(36009, this.draw);
         GL33C.glBindFramebuffer(36008, this.read);
         GL33C.glViewport(this.viewport[0], this.viewport[1], this.viewport[2], this.viewport[3]);

         for (int i = 0; i < 2; i++) {
            ShahedLegacyGpuRenderer.texture(i, this.textures[i], this.samplers[i]);
         }

         GL33C.glActiveTexture(this.active);
         GL33C.glBindBuffer(35052, this.unpack);
         GL33C.glPixelStorei(3317, this.alignment);
         GL33C.glPixelStorei(3314, this.rowLength);
         GL33C.glPixelStorei(3316, this.skipPixels);
         GL33C.glPixelStorei(3315, this.skipRows);
         GL33C.glBlendFuncSeparate(this.srcRgb, this.dstRgb, this.srcAlpha, this.dstAlpha);
         GL33C.glBlendEquationSeparate(this.eqRgb, this.eqAlpha);
         enable(3042, this.blend);
         enable(2929, this.depth);
         enable(2884, this.cull);
         enable(3089, this.scissor);
         enable(36281, this.srgb);
         GL33C.glDepthMask(this.depthMask);
         GL33C.glColorMask(this.colorMask.get(0) != 0, this.colorMask.get(1) != 0, this.colorMask.get(2) != 0, this.colorMask.get(3) != 0);
      }

      private static void enable(int capability, boolean enabled) {
         if (enabled) {
            GL33C.glEnable(capability);
         } else {
            GL33C.glDisable(capability);
         }
      }
   }
}
