package dev.wtfpolar.menu;

import java.util.concurrent.ThreadLocalRandom;

public final class NickGenerator {
   private static final String[] WORDS = new String[]{
      "dark",
      "frost",
      "nova",
      "shadow",
      "ghost",
      "toxic",
      "lucky",
      "night",
      "storm",
      "wolf",
      "fox",
      "kitty",
      "sweet",
      "cold",
      "zero",
      "pixel",
      "venom",
      "neon",
      "lime",
      "mint",
      "sky",
      "moon",
      "star",
      "bloody",
      "silent",
      "crazy",
      "lazy",
      "sad",
      "soft",
      "angel",
      "demon",
      "hype",
      "drip",
      "kill",
      "sniper",
      "raid",
      "flex",
      "chill",
      "vibe",
      "sugar"
   };
   private static final String[] NAMES = new String[]{
      "kirill",
      "maks",
      "sasha",
      "dima",
      "artem",
      "nikita",
      "vanya",
      "egor",
      "danya",
      "misha",
      "lesha",
      "sonya",
      "nastya",
      "vika",
      "liza",
      "katya",
      "polina",
      "alina",
      "timur",
      "ilya",
      "roma",
      "denis",
      "kostya",
      "stas",
      "yarik",
      "zhenya",
      "dasha",
      "masha",
      "arina",
      "lera"
   };
   private static final String[] ONSETS = new String[]{
      "b", "d", "k", "l", "m", "n", "r", "s", "t", "v", "z", "x", "kr", "dr", "fl", "gl", "pl", "sk", "sn", "st", "tr", "zv", "q", "ch", "sh", "j"
   };
   private static final String[] VOWELS = new String[]{"a", "e", "i", "o", "u", "y", "ai", "ei", "ou"};
   private static final String[] CODAS = new String[]{"", "", "n", "r", "s", "x", "k", "l", "q", "nq", "rk", "ss"};
   private static final String[] TAILS = new String[]{"qq", "q", "xx", "x", "ik", "ka", "chik", "yy", "ich", "ov", "er", "ix", "zz", "ee", "_", "o", "s", "ty"};

   private NickGenerator() {
   }

   public static String generate() {
      ThreadLocalRandom random = ThreadLocalRandom.current();

      String nick;
      do {
         nick = switch (random.nextInt(7)) {
            case 0 -> syllables(random) + pick(random, TAILS);
            case 1 -> pick(random, WORDS) + pick(random, WORDS);
            case 2 -> capitalize(pick(random, NAMES)) + "_" + year(random);
            case 3 -> pick(random, NAMES) + pick(random, TAILS) + (random.nextBoolean() ? "" : String.valueOf(random.nextInt(10, 100)));
            case 4 -> pick(random, WORDS) + (random.nextBoolean() ? "_" : "") + pick(random, NAMES);
            case 5 -> "x" + syllables(random) + (random.nextBoolean() ? "x" : "");
            default -> syllables(random) + (random.nextInt(3) == 0 ? String.valueOf(random.nextInt(1, 999)) : "");
         };
         if (random.nextInt(5) == 0) {
            nick = capitalize(nick);
         }
      } while (nick.length() < 3 || nick.length() > 16);

      return nick;
   }

   private static String syllables(ThreadLocalRandom random) {
      StringBuilder sb = new StringBuilder();
      int count = random.nextInt(2, 4);

      for (int i = 0; i < count; i++) {
         sb.append(pick(random, ONSETS)).append(pick(random, VOWELS));
      }

      return sb.append(pick(random, CODAS)).toString();
   }

   private static int year(ThreadLocalRandom random) {
      return random.nextBoolean() ? random.nextInt(2005, 2015) : random.nextInt(1, 100);
   }

   private static String pick(ThreadLocalRandom random, String[] values) {
      return values[random.nextInt(values.length)];
   }

   private static String capitalize(String value) {
      return value.isEmpty() ? value : Character.toUpperCase(value.charAt(0)) + value.substring(1);
   }
}
