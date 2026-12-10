package dev.wtfpolar.effects.pulse;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DuelFeed {
   private static final String PLAYER = "(?:\\[[^\\[\\]\\r\\n]{1,64}\\]\\h+)*([A-Za-z0-9_]{1,16})";
   private static final Pattern RESULT = Pattern.compile(
      "\\h*(?:\\[[^\\[\\]\\r\\n]{1,64}\\]\\h+)*([A-Za-z0-9_]{1,16})\\h+vs\\h+(?:\\[[^\\[\\]\\r\\n]{1,64}\\]\\h+)*([A-Za-z0-9_]{1,16})\\h+│\\h*[❤♥]\\uFE0F?\\h*[0-9]{1,3}/[0-9]{1,3}\\h*"
   );

   private DuelFeed() {
   }

   static String defeatedPlayer(String message, String localName, boolean winnerFirst) {
      if (message.length() > 256) {
         return null;
      }

      Matcher match = RESULT.matcher(message);
      if (!match.matches()) {
         return null;
      }

      String winner = match.group(winnerFirst ? 1 : 2);
      String loser = match.group(winnerFirst ? 2 : 1);
      return winner.equalsIgnoreCase(localName) && !loser.equalsIgnoreCase(localName) ? loser : null;
   }
}
