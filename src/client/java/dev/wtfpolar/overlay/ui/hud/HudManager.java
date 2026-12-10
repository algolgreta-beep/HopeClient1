package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.ui.AnimatedValue;
import dev.wtfpolar.overlay.render.ArcColorSpan;
import dev.wtfpolar.overlay.storage.ConfigStore;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.Render2D;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;

public final class HudManager {
   private static final Map<String, float[]> valueByKey = new HashMap<>();
   private static final Map<String, float[]> valueByKey2 = new HashMap<>();
   private static final Map<String, HudManager.HudEntry> hudEntryByKey = new LinkedHashMap<>();
   private static final Map<String, float[]> valueByKey3 = new HashMap<>();
   private static final Map<String, float[]> valueByKey4 = new HashMap<>();
   private static final Map<String, Long> longByKey = new HashMap<>();
   private static final Map<String, Float> floatByKey = new HashMap<>();
   private static final Map<String, float[]> valueByKey5 = new HashMap<>();
   private static final AnimatedValue animatedValue2 = new AnimatedValue(160L).setImmediate(0.0);
   private static final AnimatedValue animatedValue3 = new AnimatedValue(160L).setImmediate(0.0);
   private static final Map<String, AnimatedValue> animatedValueByKey = new HashMap<>();
   private static final Map<String, AnimatedValue> animatedValueByKey2 = new HashMap<>();
   private static final AnimatedValue animatedValue4 = new AnimatedValue(160L).setImmediate(0.0);
   private static float[] values;
   private static float[] values2;
   private static String text;
   private static final List<String> strings = new ArrayList<>(
      List.of("watermark", "keybinds", "serverbinds", "potions", "cooldowns", "staffs", "target", "inventory", "Target", "arrows", "music", "armor", "warden")
   );
   private static String text2;
   private static String text3;
   private static float value3;
   private static float value4;
   private static float value5;
   private static float value6;
   private static float max2;
   private static float max3;
   private static float max4;
   private static float value7;
   private static float value8;
   private static boolean flag;
   private static Path path;

   public static List<String> getStrings() {
      return strings;
   }

   public static boolean isPinned(String text4) {
      return getState(text4)[3] > 0.5F;
   }

   public static String elementAtForSettings(float value15, float value16) {
      List<Entry<String, HudManager.HudEntry>> arrayList = new ArrayList<>(hudEntryByKey.entrySet());

      for (int index = arrayList.size() - 1; index >= 0; index--) {
         HudManager.HudEntry value = arrayList.get(index).getValue();
         if (value15 >= value.value9
            && value15 <= value.value9 + value.value11
            && value16 >= value.value10
            && value16 <= value.value10 + value.value12) {
            return arrayList.get(index).getKey();
         }
      }

      return null;
   }

   public static boolean isLocked(String text4) {
      return false;
   }

   private static float[] getState(String text4) {
      load();
      return valueByKey2.computeIfAbsent(text4, it -> new float[]{0.9F, 1.0F, 0.0F, 0.0F});
   }

   public static void setPinned(String text4, boolean flag2) {
      getState(text4)[3] = flag2 ? 1.0F : 0.0F;
      if (flag2) {
         floatByKey.put(text4, valueByKey4.containsKey(text4) ? valueByKey4.get(text4)[0] : value7 / 2.0F);
      } else {
         floatByKey.remove(text4);
      }

      saveAsync();
   }

   public static float getValue7() {
      return value7;
   }

   public static float[] getBounds(String text4) {
      HudManager.HudEntry hudEntry = hudEntryByKey.get(text4);
      return hudEntry == null ? null : new float[]{hudEntry.value9, hudEntry.value10, hudEntry.value11, hudEntry.value12};
   }

   public static float getValue8() {
      return value8;
   }

   public static float[] getPosition(String text4, float value15, float value16) {
      load();
      float[] floatArray = valueByKey.get(text4);
      float value17 = floatArray != null ? floatArray[0] : value15;
      float value18 = floatArray != null ? floatArray[1] : value16;
      if (!(value7 <= 0.0F) && !(value8 <= 0.0F)) {
         float[] floatArray2 = valueByKey3.get(text4);
         float value19 = floatArray2 != null ? floatArray2[0] : 0.0F;
         float value20 = floatArray2 != null ? floatArray2[1] : 0.0F;
         float value21 = floatArray2 != null ? floatArray2[2] : 0.0F;
         float value22 = floatArray2 != null ? floatArray2[3] : 0.0F;
         if (isPinned(text4) && floatArray2 != null && floatByKey.containsKey(text4)) {
            value17 = floatByKey.get(text4) + value21 - value19 / 2.0F;
         }

         float value23 = Math.max(5.0F, Math.min(Math.max(5.0F, value7 - value19 - 5.0F), value17 - value21));
         float value24 = Math.max(5.0F, Math.min(Math.max(5.0F, value8 - value20 - 5.0F), value18 - value22));
         if (floatArray2 != null) {
            value24 = snapPosition(text4, value23, value24, value19, value20);
         }

         return new float[]{value23 + value21, value24 + value22};
      } else {
         return new float[]{value17, value18};
      }
   }

   public static void setCentered(String text4, boolean flag2) {
      getState(text4)[2] = flag2 ? 1.0F : 0.0F;
      saveAsync();
   }

   public static void setScale(String text4, float value15) {
      getState(text4)[0] = Math.max(0.25F, Math.min(2.0F, value15));
   }

   public static float[] getGet(String text4) {
      return valueByKey4.get(text4);
   }

   private static void readJson(JsonObject jsonObject) {
      for (String text4 : jsonObject.keySet()) {
         JsonObject asJsonObject = jsonObject.getAsJsonObject(text4);
         if (asJsonObject.has("x") && asJsonObject.has("y")) {
            valueByKey.put(text4, new float[]{asJsonObject.get("x").getAsFloat(), asJsonObject.get("y").getAsFloat()});
         }

         if (asJsonObject.has("scale") || asJsonObject.has("auto") || asJsonObject.has("hideF1") || asJsonObject.has("pin")) {
            float[] floatArray = valueByKey2.computeIfAbsent(text4, it -> new float[]{0.9F, 1.0F, 0.0F, 0.0F});
            if (asJsonObject.has("scale")) {
               floatArray[0] = asJsonObject.get("scale").getAsFloat();
            }

            if (asJsonObject.has("auto")) {
               floatArray[1] = asJsonObject.get("auto").getAsBoolean() ? 1.0F : 0.0F;
            }

            if (asJsonObject.has("hideF1")) {
               floatArray[2] = asJsonObject.get("hideF1").getAsBoolean() ? 1.0F : 0.0F;
            }

            if (asJsonObject.has("pin")) {
               floatArray[3] = asJsonObject.get("pin").getAsBoolean() ? 1.0F : 0.0F;
            }
         }
      }
   }

   public static void onMouseRelease(int count) {
      if (count == 0 && text2 != null) {
         saveAsync();
         text2 = null;
      }

      if (count == 0 && text3 != null) {
         saveAsync();
         text3 = null;
      }
   }

   private static float snapPosition(String text4, float value15, float value16, float value17, float value18) {
      for (Entry<String, float[]> floats : valueByKey5.entrySet()) {
         if (!floats.getKey().equals(text4) && (!isPinned(text4) || orderOf(floats.getKey()) < orderOf(text4))) {
            float[] value = floats.getValue();
            if (value15 < value[0] + value[2]
               && value15 + value17 > value[0]
               && value16 < value[1] + value[3]
               && value16 + value18 > value[1]) {
               value16 = value[1] + value[3] + 4.0F;
            }
         }
      }

      return Math.max(5.0F, Math.min(Math.max(5.0F, value8 - value18 - 5.0F), value16));
   }

   private HudManager() {
   }

   public static void registerElement(
      String text4, float value15, float value16, float value17, float value18, float value19, float value20
   ) {
      float value21 = animatedScale(text4);
      float value22 = value15 + value17 / 2.0F;
      float value23 = value16 + value18 / 2.0F;
      HudManager.HudEntry hudEntry = new HudManager.HudEntry();
      hudEntry.value9 = value22 - value17 * value21 / 2.0F;
      hudEntry.value10 = value23 - value18 * value21 / 2.0F;
      hudEntry.value11 = value17 * value21;
      hudEntry.value12 = value18 * value21;
      hudEntry.value13 = value19;
      hudEntry.value14 = value20;
      hudEntryByKey.put(text4, hudEntry);
      valueByKey3.put(
         text4,
         new float[]{hudEntry.value11, hudEntry.value12, value19 - hudEntry.value9, value20 - hudEntry.value10}
      );
      valueByKey4.put(text4, new float[]{value22, value23});
      if (isPinned(text4)) {
         valueByKey5.put(text4, new float[]{hudEntry.value9, hudEntry.value10, hudEntry.value11, hudEntry.value12});
         floatByKey.putIfAbsent(text4, value22);
      } else {
         valueByKey5.remove(text4);
      }
   }

   public static boolean isDragging() {
      return text2 != null;
   }

   public static boolean mouseClicked(double amount, double amount2, int count) {
      if (count != 0) {
         return false;
      }

      float value15 = scaleRatio();
      float value16 = (float)(amount * value15);
      float value17 = (float)(amount2 * value15);
      String text4 = elementAt(value16, value17);
      if (text4 != null) {
         HudManager.HudEntry hudEntry = hudEntryByKey.get(text4);
         text3 = text4;
         value5 = value16;
         value6 = value17;
         max2 = Math.max(0.25F, Math.min(2.0F, getScale(text4)));
         max3 = Math.max(1.0F, hudEntry.value11 / animatedScale(text4) / 2.0F);
         max4 = Math.max(1.0F, hudEntry.value12 / animatedScale(text4) / 2.0F);
         if (strings.remove(text3)) {
            strings.add(text3);
         }

         return true;
      } else {
         String hudEntry = elementAtForSettings(value16, value17);
         if (hudEntry == null) {
            return false;
         }

         HudManager.HudEntry hudEntry2 = hudEntryByKey.get(hudEntry);
         text2 = hudEntry;
         value3 = value16 - hudEntry2.value13;
         value4 = value17 - hudEntry2.value14;
         if (strings.remove(text2)) {
            strings.add(text2);
         }

         return true;
      }
   }

   private static void load() {
      if (!flag) {
         flag = true;
         path = FabricLoader.getInstance().getConfigDir().resolve("apple").resolve("hud_layout.json");

         try {
            if (!Files.exists(path)) {
               return;
            }

            readJson(JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject());
         } catch (Exception exception) {
         }
      }
   }

   public static JsonObject toJson() {
      load();
      JsonObject jsonObject = new JsonObject();
      Set<String> linkedHashSet = new LinkedHashSet<>(valueByKey.keySet());
      linkedHashSet.addAll(valueByKey2.keySet());

      for (String text4 : linkedHashSet) {
         JsonObject jsonObject2 = new JsonObject();
         float[] floatArray = valueByKey.get(text4);
         if (floatArray != null) {
            jsonObject2.addProperty("x", floatArray[0]);
            jsonObject2.addProperty("y", floatArray[1]);
         }

         float[] floatArray2 = valueByKey2.get(text4);
         if (floatArray2 != null) {
            jsonObject2.addProperty("scale", floatArray2[0]);
            jsonObject2.addProperty("auto", floatArray2[1] > 0.5F);
            jsonObject2.addProperty("hideF1", floatArray2[2] > 0.5F);
            jsonObject2.addProperty("pin", floatArray2.length > 3 && floatArray2[3] > 0.5F);
         }

         jsonObject.add(text4, jsonObject2);
      }

      return jsonObject;
   }

   static void tick(float value15, float value16, boolean flag2, float value17, float value18) {
      value7 = value17;
      value8 = value18;
      if (!flag2) {
         if (text2 != null) {
            saveAsync();
            text2 = null;
         }

         if (text3 != null) {
            saveAsync();
            text3 = null;
         }

         longByKey.clear();
      } else {
         if (text3 != null) {
            setScale(text3, max2 + ((value15 - value5) / max3 + (value16 - value6) / max4) / 2.0F);
         }

         if (text2 != null) {
            float[] floatArray = valueByKey3.get(text2);
            float value19 = floatArray != null ? floatArray[2] : 0.0F;
            float value20 = floatArray != null ? floatArray[3] : 0.0F;
            float value21 = value15 - value3;
            float value22 = value16 - value4;
            if (getWindow2() && floatArray != null) {
               if (Math.abs(value21 - value19 + floatArray[0] / 2.0F - value7 / 2.0F) < 8.0F) {
                  value21 = value7 / 2.0F - floatArray[0] / 2.0F + value19;
               }

               if (Math.abs(value22 - value20 + floatArray[1] / 2.0F - value8 / 2.0F) < 8.0F) {
                  value22 = value8 / 2.0F - floatArray[1] / 2.0F + value20;
               }
            }

            valueByKey.put(text2, new float[]{value21, value22});
            if (isPinned(text2) && floatArray != null) {
               floatByKey.put(text2, value21 - value19 + floatArray[0] / 2.0F);
            }
         }
      }
   }

   private static String elementAt(float value15, float value16) {
      List<Entry<String, HudManager.HudEntry>> arrayList = new ArrayList<>(hudEntryByKey.entrySet());

      for (int index = arrayList.size() - 1; index >= 0; index--) {
         HudManager.HudEntry value = arrayList.get(index).getValue();
         float value17 = Math.min(9.0F, Math.min(value.value11, value.value12) / 3.0F);
         if (value15 >= value.value9 + value.value11 - value17
            && value15 <= value.value9 + value.value11 + 4.0F
            && value16 >= value.value10 + value.value12 - value17
            && value16 <= value.value10 + value.value12 + 4.0F) {
            return arrayList.get(index).getKey();
         }
      }

      return null;
   }

   public static float animatedScale(String text4) {
      float value15 = Math.max(0.25F, Math.min(2.0F, getState(text4)[0]));
      AnimatedValue animatedValue = animatedValueByKey.computeIfAbsent(text4, it -> new AnimatedValue(140L).setImmediate(value15));
      animatedValue.setTarget(value15);
      return (float)animatedValue.get();
   }

   private static int orderOf(String text4) {
      int indexOf2 = strings.indexOf(text4);
      return indexOf2 < 0 ? Integer.MAX_VALUE : indexOf2;
   }

   public static boolean isCenteredElement(String text4) {
      return getState(text4)[2] > 0.5F;
   }

   private static void saveAsync() {
      load();

      try {
         ConfigStore.writeAsync(path, toJson().toString());
      } catch (Exception exception) {
      }
   }

   public static float getScale(String text4) {
      return getState(text4)[0];
   }

   static void clearFrame() {
      hudEntryByKey.clear();
   }

   public static void save() {
      saveAsync();
   }

   static void renderEditor(float value15, float value16, boolean flag2) {
      if (flag2) {
         animatedValue2.setTarget(getWindow2() && text2 != null ? 1.0 : 0.0);
         float value17 = (float)animatedValue2.get();
         if (value17 > 0.01F && value7 > 0.0F && value8 > 0.0F) {
            Render2D.drawRect2(
               value7 / 2.0F - 0.25F,
               value8 / 2.0F * (1.0F - value17),
               0.5F,
               value8 * value17,
               0.0F,
               UiTheme.withAlpha(UiTheme.rgb, 0.14F * value17)
            );
            Render2D.drawRect2(
               value7 / 2.0F * (1.0F - value17),
               value8 / 2.0F - 0.25F,
               value7 * value17,
               0.5F,
               0.0F,
               UiTheme.withAlpha(UiTheme.rgb, 0.14F * value17)
            );
         }

         long currentTimeMillis2 = System.currentTimeMillis();

         for (Entry<String, HudManager.HudEntry> value18 : hudEntryByKey.entrySet()) {
            HudManager.HudEntry value = value18.getValue();
            boolean key = value18.getKey().equals(text2)
               || value15 >= value.value9
                  && value15 <= value.value9 + value.value11
                  && value16 >= value.value10
                  && value16 <= value.value10 + value.value12;
            if (!key) {
               longByKey.remove(value18.getKey());
            } else {
               float value19 = Math.min(
                  1.0F, Math.max(0.02F, (float)(currentTimeMillis2 - longByKey.computeIfAbsent(value18.getKey(), it -> currentTimeMillis2)) / 50.0F)
               );
               Render2D.drawOutline360Spans(
                  value.value9 - 1.5F,
                  value.value10 - 1.5F,
                  value.value11 + 3.0F,
                  value.value12 + 3.0F,
                  9.5F,
                  0.5F,
                  0,
                  ArcColorSpan.of(90.0F - value19 * 360.0F, 90.0F, UiTheme.withAlpha(UiTheme.rgb, 0.3F))
               );
            }
         }

         String text4 = elementAt(value15, value16);

         for (Entry<String, HudManager.HudEntry> text5 : hudEntryByKey.entrySet()) {
            HudManager.HudEntry value2 = text5.getValue();
            AnimatedValue animatedValue = animatedValueByKey2.computeIfAbsent(text5.getKey(), it -> new AnimatedValue(160L).setImmediate(0.0));
            animatedValue.setTarget(
               !text5.getKey().equals(text3)
                     && (
                        !(value15 >= value2.value9 - 4.0F)
                           || !(value15 <= value2.value9 + value2.value11 + 4.0F)
                           || !(value16 >= value2.value10 - 4.0F)
                           || !(value16 <= value2.value10 + value2.value12 + 4.0F)
                     )
                  ? 0.0
                  : 1.0
            );
            float value20 = (float)animatedValue.get();
            if (!(value20 < 0.01F)) {
               float key2 = value20 * (!text5.getKey().equals(text3) && !text5.getKey().equals(text4) ? 0.45F : 0.9F);
               float value21 = value2.value9 + value2.value11 + 1.5F;
               float value22 = value2.value10 + value2.value12 + 1.5F;

               for (int index = 0; index < 3; index++) {
                  for (int index2 = 0; index2 < 3; index2++) {
                     if (index + index2 >= 2) {
                        Render2D.drawRect2(
                           value21 - 2.6F - (2 - index) * 2.2F,
                           value22 - 2.6F - (2 - index2) * 2.2F,
                           1.1F,
                           1.1F,
                           0.55F,
                           UiTheme.withAlpha(UiTheme.rgb, key2)
                        );
                     }
                  }
               }
            }
         }

         animatedValue4.setTarget(text3 != null && hudEntryByKey.containsKey(text3) ? 1.0 : 0.0);
         if (text3 != null && hudEntryByKey.containsKey(text3)) {
            values2 = getBounds(text3);
            text = text3;
         }

         float value18 = (float)animatedValue4.get();
         if (value18 > 0.01F && values2 != null) {
            String text5 = Math.round(getScale(text) * 100.0F) + "%";
            float key = FontText.textWidth(FontFace.SEMI, text5, 5.0F);
            float value19 = values2[0] + values2[2] + 5.0F;
            if (value19 + key > value7 - 2.0F) {
               value19 = values2[0] + values2[2] - 10.0F - key;
            }

            FontText.drawText(
               FontFace.SEMI,
               text5,
               value19,
               values2[1] + values2[3] + 3.0F + (1.0F - value18) * 2.0F,
               5.0F,
               UiTheme.withAlpha(UiTheme.rgb, 0.8F * value18)
            );
         }

         animatedValue3.setTarget(text2 != null && hudEntryByKey.containsKey(text2) ? 1.0 : 0.0);
         if (text2 != null && hudEntryByKey.containsKey(text2)) {
            values = getBounds(text2);
         }

         float text5 = (float)animatedValue3.get();
         if (text5 > 0.01F && values != null) {
            FontText.drawText(
               FontFace.SEMI,
               "Зажмите LCTRL для перемещения по сетке",
               values[0]
                  + values[2] / 2.0F
                  - FontText.textWidth(FontFace.SEMI, "Зажмите LCTRL для перемещения по сетке", 5.0F) / 2.0F,
               values[1] + values[3] + 4.0F + (1.0F - text5) * 3.0F,
               5.0F,
               UiTheme.withAlpha(UiTheme.rgb, 0.7F * text5)
            );
         }
      }
   }

   private static float scaleRatio() {
      return GuiScale.windowScale() / GuiScale.hudBaseScale();
   }

   public static boolean getWindow2() {
      return MinecraftClient.getInstance().getWindow() != null && InputUtil.isKeyPressed(MinecraftClient.getInstance().getWindow(), 341);
   }

   public static void register(String text4, float value15, float value16, float value17, float value18) {
      registerElement(text4, value15, value16, value17, value18, value15, value16);
   }

   public static boolean hasPosition(String text4) {
      load();
      return valueByKey.containsKey(text4);
   }

   public static float[] toHudCoords(double amount, double amount2) {
      float value15 = scaleRatio();
      return new float[]{(float)(amount * value15), (float)(amount2 * value15)};
   }

   public static void importJson(JsonObject jsonObject) {
      load();
      valueByKey.clear();
      valueByKey2.clear();
      floatByKey.clear();
      readJson(jsonObject);
      saveAsync();
   }

   public static void setHidden(String text4, boolean flag2) {
      getState(text4)[1] = flag2 ? 1.0F : 0.0F;
      saveAsync();
   }

   public static void cancelDrag() {
      if (text2 != null) {
         saveAsync();
         text2 = null;
      }

      if (text3 != null) {
         saveAsync();
         text3 = null;
      }

      longByKey.clear();
   }

   private static final class HudEntry {
      float value9;
      float value10;
      float value11;
      float value12;
      float value13;
      float value14;
   }
}
