package dev.wtfpolar.menu;

import dev.wtfpolar.menu.gfx.MenuGL;
import dev.wtfpolar.menu.gfx.TextCache;
import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;

final class MenuTextField {
   final int maxLength;
   final Predicate<Character> allowed;
   String text = "";
   int caret;
   boolean focused;
   float focusAnim;
   private long lastEdit;

   MenuTextField(int maxLength, Predicate<Character> allowed) {
      this.maxLength = maxLength;
      this.allowed = allowed;
   }

   void set(String value) {
      this.text = value.length() > this.maxLength ? value.substring(0, this.maxLength) : value;
      this.caret = this.text.length();
      this.lastEdit = System.currentTimeMillis();
   }

   boolean charTyped(int codepoint) {
      if (this.focused && Character.isBmpCodePoint(codepoint)) {
         char c = (char)codepoint;
         if (this.allowed.test(c) && this.text.length() < this.maxLength) {
            this.text = this.text.substring(0, this.caret) + c + this.text.substring(this.caret);
            this.caret++;
            this.lastEdit = System.currentTimeMillis();
            return true;
         } else {
            return this.focused;
         }
      } else {
         return false;
      }
   }

   boolean keyPressed(int key, int modifiers) {
      if (!this.focused) {
         return false;
      } else {
         boolean ctrl = (modifiers & 2) != 0;
         switch (key) {
            case 65:
               if (!ctrl) {
                  return false;
               }

               this.caret = this.text.length();
               break;
            case 86:
               if (!ctrl) {
                  return false;
               }

               String clip = MinecraftClient.getInstance().keyboard.getClipboard();
               StringBuilder sb = new StringBuilder();

               for (char c : clip.toCharArray()) {
                  if (this.allowed.test(c)) {
                     sb.append(c);
                  }
               }

               String merged = this.text.substring(0, this.caret) + sb + this.text.substring(this.caret);
               int room = this.maxLength - this.text.length();
               if (sb.length() > room) {
                  merged = this.text.substring(0, this.caret) + sb.substring(0, Math.max(0, room)) + this.text.substring(this.caret);
               }

               this.caret = Math.min(merged.length(), this.caret + Math.min(sb.length(), Math.max(0, room)));
               this.text = merged;
               break;
            case 259:
               if (this.caret > 0) {
                  int from = ctrl ? this.wordStart() : this.caret - 1;
                  this.text = this.text.substring(0, from) + this.text.substring(this.caret);
                  this.caret = from;
               }
               break;
            case 261:
               if (this.caret < this.text.length()) {
                  this.text = this.text.substring(0, this.caret) + this.text.substring(this.caret + 1);
               }
               break;
            case 262:
               this.caret = Math.min(this.text.length(), this.caret + 1);
               break;
            case 263:
               this.caret = ctrl ? this.wordStart() : Math.max(0, this.caret - 1);
               break;
            case 268:
               this.caret = 0;
               break;
            case 269:
               this.caret = this.text.length();
               break;
            default:
               return false;
         }

         this.lastEdit = System.currentTimeMillis();
         return true;
      }
   }

   private int wordStart() {
      int i = this.caret - 1;

      while (i > 0 && this.text.charAt(i - 1) != ' ' && this.text.charAt(i - 1) != '_') {
         i--;
      }

      return Math.max(0, i);
   }

   void render(float x, float centerY, float maxWidth, float size, String placeholder, int textColor, int placeholderColor, int caretColor) {
      if (this.text.isEmpty()) {
         TextCache.drawMiddle(TextCache.Face.MEDIUM, size, placeholder, x, centerY, placeholderColor, TextCache.Align.LEFT);
      } else {
         TextCache.drawMiddle(TextCache.Face.MEDIUM, size, this.text, x, centerY, textColor, TextCache.Align.LEFT);
      }

      if (this.focused) {
         long since = System.currentTimeMillis() - this.lastEdit;
         boolean on = since < 500L || since / 530L % 2L == 0L;
         if (on) {
            float cx = x + TextCache.measure(TextCache.Face.MEDIUM, size, this.text.substring(0, this.caret));
            MenuGL.rect(cx, centerY - size * 0.62F, 1.5F, size * 1.24F, 0.5F).fill(caretColor).draw();
         }
      }
   }
}
