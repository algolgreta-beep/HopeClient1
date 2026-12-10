package dev.wtfpolar.overlay.util;

import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;

public final class FormattedText {
   private static Style applyFormat(char ch, Style style) {
      Formatting formatting = Formatting.byCode(ch);
      if (formatting == null) {
         return style;
      } else if (formatting == Formatting.RESET) {
         return Style.EMPTY;
      } else if (formatting == Formatting.BOLD) {
         return style.withBold(true);
      } else if (formatting == Formatting.ITALIC) {
         return style.withItalic(true);
      } else if (formatting == Formatting.UNDERLINE) {
         return style.withUnderline(true);
      } else if (formatting == Formatting.STRIKETHROUGH) {
         return style.withStrikethrough(true);
      } else if (formatting == Formatting.OBFUSCATED) {
         return style.withObfuscated(true);
      } else {
         return formatting.getColorValue() != null ? style.withColor(TextColor.fromFormatting(formatting)) : style;
      }
   }

   private static int parseHex(String text2, int count) {
      int count2 = 0;

      for (int index = 0; index < 6; index++) {
         if (text2.charAt(count + index * 2) != 167 || Character.digit(text2.charAt(count + index * 2 + 1), 16) < 0) {
            return -1;
         }

         count2 = count2 << 4 | Character.digit(text2.charAt(count + index * 2 + 1), 16);
      }

      return count2;
   }

   private static int colorOf(Style style, int count) {
      TextColor currentColor = style.getColor();
      return currentColor != null ? currentColor.getRgb() | 0xFF000000 : count;
   }

   public static ArrayList<FormattedText.FormattedTextEntry> parse(String text2, int count) {
      ArrayList<FormattedText.FormattedTextEntry> arrayList = new ArrayList<>();
      parseInto(arrayList, text2, count);
      return arrayList;
   }

   private static void flushRun(ArrayList<FormattedText.FormattedTextEntry> nested0521, StringBuilder stringBuilder, Style style, int count) {
      if (!stringBuilder.isEmpty()) {
         nested0521.add(newEntry(style, stringBuilder.toString(), count));
         stringBuilder.setLength(0);
      }
   }

   public static String stripCodes(String text2) {
      StringBuilder stringBuilder = new StringBuilder(text2.length());

      for (int index = 0; index < text2.length(); index++) {
         if (text2.charAt(index) != 167) {
            stringBuilder.append(text2.charAt(index));
         } else {
            if (index + 1 >= text2.length()) {
               break;
            }

            if (text2.charAt(index + 1) == 'x' && index + 13 < text2.length() && parseHex(text2, index + 2) >= 0) {
               index += 13;
            } else {
               index++;
            }
         }
      }

      return stringBuilder.toString();
   }

   public static ArrayList<FormattedText.FormattedTextEntry> fromText(Text newText, int count) {
      ArrayList<FormattedText.FormattedTextEntry> arrayList = new ArrayList<>();
      visitText(arrayList, newText, Style.EMPTY, count);
      return arrayList;
   }

   private static void visitText(ArrayList<FormattedText.FormattedTextEntry> nested0521, Text newText, Style style, int count) {
      Style style2 = newText.getStyle().withParent(style);
      newText.getContent().visit((style3, value) -> {
         if (value.isEmpty()) {
            return Optional.empty();
         }

         if (value.indexOf(167) >= 0) {
            parseInto(nested0521, value, count);
         } else {
            nested0521.add(newEntry(style3, value, count));
         }

         return Optional.empty();
      }, style2);

      for (Text currentText : newText.getSiblings()) {
         visitText(nested0521, currentText, style2, count);
      }
   }

   private static FormattedText.FormattedTextEntry newEntry(Style style, String text2, int count) {
      return new FormattedText.FormattedTextEntry(
         text2,
         colorOf(style, count),
         style.isBold(),
         style.isItalic(),
         style.isUnderlined(),
         style.isStrikethrough(),
         style.isObfuscated()
      );
   }

   private FormattedText() {
   }

   private static void parseInto(ArrayList<FormattedText.FormattedTextEntry> nested0521, String text2, int count) {
      Style style = Style.EMPTY;
      StringBuilder stringBuilder = new StringBuilder();

      for (int index = 0; index < text2.length(); index++) {
         if (text2.charAt(index) != 167) {
            stringBuilder.append(text2.charAt(index));
         } else {
            if (index + 1 >= text2.length()) {
               break;
            }

            flushRun(nested0521, stringBuilder, style, count);
            char charAt2 = text2.charAt(index + 1);
            if (charAt2 == 'x' && index + 13 < text2.length()) {
               int count2 = parseHex(text2, index + 2);
               if (count2 >= 0) {
                  style = Style.EMPTY.withColor(TextColor.fromRgb(count2));
                  index += 13;
                  continue;
               }
            }

            style = applyFormat(charAt2, style);
            index++;
         }
      }

      flushRun(nested0521, stringBuilder, style, count);
   }

   public record FormattedTextEntry(String text, int color, boolean bold, boolean italic, boolean underlined, boolean strikethrough, boolean obfuscated) {
   }
}
