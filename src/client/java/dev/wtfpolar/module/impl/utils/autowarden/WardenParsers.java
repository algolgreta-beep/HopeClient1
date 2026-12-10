package dev.wtfpolar.module.impl.utils.autowarden;

import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class WardenParsers {
    private static final Pattern LEGACY_FORMAT = Pattern.compile("§.");
    private static final Pattern ANARCHY = Pattern.compile("(?iu)(?:анарх(?:ия|ии)?|anarchy|\\bан\\b)[^0-9]{0,12}(\\d{3})");
    private static final Pattern COLON_DURATION = Pattern.compile("(?<!\\d)(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})(?!\\d)");
    private static final Pattern SHORT_COLON_DURATION = Pattern.compile("(?<!\\d)(\\d{1,3}):(\\d{2})(?!\\d)");
    private static final Pattern UNIT_DURATION = Pattern.compile(
            "(?iu)(\\d+)\\s*(?:ч(?:ас(?:а|ов)?)?|h(?:ours?)?|м(?:ин(?:ут(?:а|ы)?)?)?|m(?:in(?:utes?)?)?|с(?:ек(?:унд(?:а|ы)?)?)?|s(?:ec(?:onds?)?)?)");
    private static final Pattern NUMBER = Pattern.compile("(?<!\\d)(\\d{1,6})(?!\\d)");
    private static final Pattern COMBAT_SECONDS = Pattern.compile("(?iu)(\\d{1,4})\\s*(?:с(?:ек(?:унд(?:а|ы)?)?)?|s(?:ec(?:onds?)?)?)");
    private static final Set<String> TIMER_MARKERS = Set.of("откр", "таймер", "сундук", "chest", "open", "timer", "remaining", "остал");

    private WardenParsers() {
    }

    static int parseHomeAnarchy(String text) {
        if (text == null || text.isBlank()) return -1;
        try {
            int value = Integer.parseInt(text.trim());
            return isValidAnarchy(value) ? value : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    static List<Integer> parseLootAnarchies(String text, int homeAnarchy) {
        if (text == null || text.isBlank()) return List.of();
        LinkedHashSet<Integer> values = new LinkedHashSet<>();
        for (String token : text.split("[^0-9]+")) {
            if (token.isEmpty()) continue;
            try {
                int value = Integer.parseInt(token);
                if (isValidAnarchy(value) && value != homeAnarchy) values.add(value);
            } catch (NumberFormatException ignored) {
            }
        }
        return List.copyOf(values);
    }

    static OptionalInt parseAnarchy(String text) {
        Matcher matcher = ANARCHY.matcher(plain(text));
        while (matcher.find()) {
            int value = Integer.parseInt(matcher.group(1));
            if (isValidAnarchy(value)) return OptionalInt.of(value);
        }
        return OptionalInt.empty();
    }

    static Optional<TimerReading> parseChestTimer(String text) {
        String plain = plain(text).trim();
        if (plain.isEmpty()) return Optional.empty();
        String normalized = normalize(plain);
        boolean hasMarker = TIMER_MARKERS.stream().anyMatch(normalized::contains);
        boolean durationOnly = normalized.matches("(?:\\d{1,2}:)?\\d{1,3}:\\d{2}|(?:\\d+\\s*(?:[hчmмsс])\\s*)+");
        if (!hasMarker && !durationOnly) return Optional.empty();

        if (normalized.contains("открыт") || normalized.contains("open now") || normalized.contains("opened") || normalized.contains("доступен")) {
            return Optional.of(new TimerReading(0, true));
        }

        Matcher longColon = COLON_DURATION.matcher(normalized);
        if (longColon.find()) {
            int hours = group(longColon, 1);
            int minutes = group(longColon, 2);
            int seconds = group(longColon, 3);
            if (minutes < 60 && seconds < 60) return Optional.of(new TimerReading(saturated(hours, minutes, seconds), false));
        }

        Matcher shortColon = SHORT_COLON_DURATION.matcher(normalized);
        if (shortColon.find()) {
            int minutes = group(shortColon, 1);
            int seconds = group(shortColon, 2);
            if (seconds < 60) return Optional.of(new TimerReading(saturated(0, minutes, seconds), false));
        }

        Matcher units = UNIT_DURATION.matcher(normalized);
        long seconds = 0L;
        boolean foundUnit = false;
        while (units.find()) {
            foundUnit = true;
            long value = Long.parseLong(units.group(1));
            String unit = units.group().substring(units.group(1).length()).trim();
            if (unit.startsWith("ч") || unit.startsWith("h")) seconds += value * 3600L;
            else if (unit.startsWith("м") || unit.startsWith("m")) seconds += value * 60L;
            else seconds += value;
            if (seconds >= Integer.MAX_VALUE) return Optional.of(new TimerReading(Integer.MAX_VALUE, false));
        }
        if (foundUnit) return Optional.of(new TimerReading((int) seconds, seconds == 0L));

        if (hasMarker) {
            Matcher number = NUMBER.matcher(normalized);
            if (number.find()) return Optional.of(new TimerReading(Integer.parseInt(number.group(1)), false));
        }
        return Optional.empty();
    }

    static OptionalLong parseCombatHoldMillis(String text) {
        String normalized = normalize(text);
        boolean combat = normalized.contains("недавно были в бою") || normalized.contains("режим pvp") || normalized.contains("combat");
        if (!combat) return OptionalLong.empty();
        Matcher matcher = COMBAT_SECONDS.matcher(normalized);
        return matcher.find() ? OptionalLong.of((Long.parseLong(matcher.group(1)) + 1L) * 1000L) : OptionalLong.of(10000L);
    }

    static boolean indicatesFullAnarchy(String text) {
        String normalized = normalize(text);
        return normalized.contains("заполн") && (normalized.contains("кикнут") || normalized.contains("подключени") || normalized.contains("full"));
    }

    static String plain(String text) {
        return text == null ? "" : LEGACY_FORMAT.matcher(text).replaceAll("");
    }

    static String normalize(String text) {
        return Normalizer.normalize(plain(text), Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
    }

    private static boolean isValidAnarchy(int value) {
        return value >= 101 && value <= 905;
    }

    private static int group(Matcher matcher, int group) {
        String value = matcher.group(group);
        return value == null ? 0 : Integer.parseInt(value);
    }

    private static int saturated(int hours, int minutes, int seconds) {
        long result = hours * 3600L + minutes * 60L + seconds;
        return result >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) result;
    }

    record TimerReading(int remainingSeconds, boolean openNow) {
        TimerReading {
            remainingSeconds = Math.max(0, remainingSeconds);
            openNow = openNow || remainingSeconds == 0;
        }
    }
}
