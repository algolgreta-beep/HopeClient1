package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.OverlayCore;
import dev.wtfpolar.overlay.render.MsdfGlyph;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.ResourceTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;

final class FontAtlasLoader {
   private FontAtlasLoader() {
   }

   static FontAtlas loadAtlas(String text) {
      Identifier identifier = Identifier.of("apple", text + ".json");
      Identifier identifier2 = Identifier.of("apple", text + ".png");
      MinecraftClient minecraftClient = MinecraftClient.getInstance();

      try {
         minecraftClient.getTextureManager().registerTexture(identifier2, new ResourceTexture(identifier2));
      } catch (Throwable throwable) {
         OverlayCore.logger().warn("[MSDF] Failed to register atlas texture {}", identifier2, throwable);
         return null;
      }

      Optional<Resource> resource = minecraftClient.getResourceManager().getResource(identifier);
      if (resource.isEmpty()) {
         OverlayCore.logger().warn("[MSDF] Layout JSON not found: {}", identifier);
         return null;
      }

      try (Reader reader = resource.get().getReader()) {
         JsonObject asJsonObject = JsonParser.parseReader(reader).getAsJsonObject();
         JsonObject asJsonObject2 = asJsonObject.getAsJsonObject("atlas");
         int asInt = asJsonObject2.get("width").getAsInt();
         int asInt2 = asJsonObject2.get("height").getAsInt();
         float has2 = asJsonObject2.has("distanceRange") ? asJsonObject2.get("distanceRange").getAsFloat() : 4.0F;
         JsonObject asJsonObject3 = asJsonObject.getAsJsonObject("metrics");
         float asFloat = asJsonObject3.get("lineHeight").getAsFloat();
         float asFloat2 = asJsonObject3.get("ascender").getAsFloat();
         float asFloat3 = asJsonObject3.get("descender").getAsFloat();
         Map<Integer, MsdfGlyph> hashMap = new HashMap<>(512);

         for (JsonElement jsonElement : asJsonObject.getAsJsonArray("glyphs")) {
            JsonObject asJsonObject4 = jsonElement.getAsJsonObject();
            int asInt3 = asJsonObject4.get("unicode").getAsInt();
            float has3 = asJsonObject4.has("advance") ? asJsonObject4.get("advance").getAsFloat() : 0.0F;
            if (asJsonObject4.has("planeBounds") && asJsonObject4.has("atlasBounds")) {
               JsonObject asJsonObject5 = asJsonObject4.getAsJsonObject("planeBounds");
               JsonObject asJsonObject6 = asJsonObject4.getAsJsonObject("atlasBounds");
               float asFloat4 = asJsonObject5.get("left").getAsFloat();
               float asFloat5 = asJsonObject5.get("bottom").getAsFloat();
               float asFloat6 = asJsonObject5.get("right").getAsFloat();
               float asFloat7 = asJsonObject5.get("top").getAsFloat();
               float asFloat8 = asJsonObject6.get("left").getAsFloat();
               float asFloat9 = asJsonObject6.get("bottom").getAsFloat();
               float asFloat10 = asJsonObject6.get("right").getAsFloat();
               float asFloat11 = asJsonObject6.get("top").getAsFloat();
               if (asFloat10 - asFloat8 > 1.0F && asFloat11 - asFloat9 > 1.0F) {
                  float value = (asFloat6 - asFloat4) * 0.5F / (asFloat10 - asFloat8);
                  float value2 = (asFloat7 - asFloat5) * 0.5F / (asFloat11 - asFloat9);
                  asFloat4 += value;
                  asFloat6 -= value;
                  asFloat5 += value2;
                  asFloat7 -= value2;
                  asFloat8 += 0.5F;
                  asFloat10 -= 0.5F;
                  asFloat9 += 0.5F;
                  asFloat11 -= 0.5F;
               }

               float value = asFloat8 / asInt;
               float value2 = asFloat10 / asInt;
               float value3 = (asInt2 - asFloat11) / asInt2;
               float value4 = (asInt2 - asFloat9) / asInt2;
               hashMap.put(
                  asInt3,
                  new MsdfGlyph(
                     true, has3, asFloat4, asFloat7, asFloat6, asFloat5, value, value3, value2, value4
                  )
               );
            } else {
               hashMap.put(asInt3, MsdfGlyph.nonDrawable(has3));
            }
         }

         Map<Long, Float> hashMap2 = new HashMap<>();
         if (asJsonObject.has("kerning")) {
            for (JsonElement jsonElement2 : asJsonObject.getAsJsonArray("kerning")) {
               JsonObject asJsonObject7 = jsonElement2.getAsJsonObject();
               int asInt4 = asJsonObject7.get("unicode1").getAsInt();
               int asInt5 = asJsonObject7.get("unicode2").getAsInt();
               float asFloat12 = asJsonObject7.get("advance").getAsFloat();
               if (asFloat12 != 0.0F) {
                  hashMap2.put((long)asInt4 << 32 | asInt5 & 4294967295L, asFloat12);
               }
            }
         }

         OverlayCore.logger()
            .info(
               "[MSDF] Loaded font {} ({} glyphs, {}x{} atlas, pxRange {})",
               new Object[]{text, hashMap.size(), asInt, asInt2, has2}
            );
         return new FontAtlas(
            identifier2, asInt, asInt2, has2, asFloat, asFloat2, asFloat3, hashMap, hashMap2
         );
      } catch (Throwable throwable2) {
         OverlayCore.logger().warn("[MSDF] Failed to parse layout {}", identifier, throwable2);
         return null;
      }
   }
}
