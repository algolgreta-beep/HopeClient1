package dev.wtfpolar.effects.pulse;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

final class ShahedFireUniforms {
   static final int FIRE_SIZE = 416;
   static final int UP_SIZE = 80;

   private ShahedFireUniforms() {
   }

   static void fire(ByteBuffer out, Matrix4f inverse, Vec3d cameraLocal, double scale, double tau, ShahedVolume.FireParameters p, boolean zeroToOne) {
      out.order(ByteOrder.nativeOrder()).clear();
      matrix(out, inverse);
      vec(out, cameraLocal, scale);
      out.putFloat((float)tau).putFloat((float)p.seed()).putFloat((float)p.ambient()).putFloat(zeroToOne ? 1.0F : 2.0F);
      vec(out, ShahedVisual.LIGHT, 0.0);
      vec(out, p.wind(), 0.0);
      vec(out, p.boundCenter(), p.boundRadius());
      out.putFloat((float)p.crater().x)
         .putFloat((float)p.crater().z)
         .putFloat((float)p.surgeBoundRadius())
         .putFloat((float)(p.surgeHeight() * 3.5));
      vec(out, p.crater(), 0.0);
      vec(out, p.domeCenter(), p.domeRadius());
      out.putFloat((float)p.domeDensity()).putFloat((float)p.domeFire()).putFloat((float)p.domeFlash()).putFloat(0.0F);
      vec(out, p.puffCenter(), p.puffRadius());
      out.putFloat((float)p.puffDensity()).putFloat((float)p.puffFire()).putFloat(0.0F).putFloat(0.0F);
      out.putFloat((float)p.surgeFront()).putFloat((float)p.surgeHeight()).putFloat((float)p.surgeDensity()).putFloat((float)p.surgeWidth());

      for (int i = 0; i < 8; i++) {
         vec(out, i < p.jetTips().length ? p.jetTips()[i] : p.crater(), i < p.jetThickness().length ? p.jetThickness()[i] : 1.0);
      }

      out.putFloat((float)p.jetRootRadius()).putFloat((float)p.jetEndRadius()).putFloat((float)p.jetDensity()).putFloat((float)p.column());
      out.putFloat((float)p.erode()).putFloat(0.0F).putFloat(0.0F).putFloat(0.0F);
      out.flip();
   }

   static void up(ByteBuffer out, Matrix4f inverse, double scale, boolean zeroToOne) {
      out.order(ByteOrder.nativeOrder()).clear();
      matrix(out, inverse);
      out.putFloat((float)scale).putFloat(zeroToOne ? 1.0F : 2.0F).putFloat(0.0F).putFloat(0.0F);
      out.flip();
   }

   private static void matrix(ByteBuffer out, Matrix4f matrix) {
      matrix.get(out.position(), out);
      out.position(out.position() + 64);
   }

   private static void vec(ByteBuffer out, Vec3d value, double w) {
      out.putFloat((float)value.x).putFloat((float)value.y).putFloat((float)value.z).putFloat((float)w);
   }
}
