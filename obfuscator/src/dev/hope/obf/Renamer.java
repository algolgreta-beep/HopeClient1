package dev.hope.obf;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Переименование собственных классов клиента в мусорные имена.
 *
 * Fabric-мод нельзя переименовывать целиком: загрузчик и миксины находят классы по именам
 * из fabric.mod.json и *.mixins.json. Поэтому:
 *   - переименовываем только классы под заданными пакетами (--pkg, по умолчанию dev/wtfpolar/);
 *   - не трогаем всё, что совпадает с keep-листом (миксины, точки входа) и всё, что упомянуто
 *     строкой в любом .json внутри jar (точки входа, миксин-классы, рефлексия по имени);
 *   - внутренние классы (Outer$Inner) переименовываем согласованно с внешним.
 * Ссылки в байткоде правит ASM (ClassRemapper), поэтому JSON переписывать не нужно —
 * всё, на что он ссылается, остаётся с прежним именем.
 */
final class Renamer {

    /** Класс-подобные строки в json: a.b.C или a/b/C. */
    private static final Pattern DOTTED = Pattern.compile("[A-Za-z_][\\w]*(?:[./][\\w]+)+");
    /** package в mixins.json. */
    private static final Pattern MIXIN_PKG = Pattern.compile("\"package\"\\s*:\\s*\"([^\"]+)\"");

    /** Собирает имена классов (внутренний формат a/b/C), которые нельзя переименовывать. */
    static Set<String> collectKeepNames(Map<String, byte[]> entries) {
        Set<String> keep = new TreeSet<>();
        for (Map.Entry<String, byte[]> e : entries.entrySet()) {
            if (!e.getKey().endsWith(".json")) continue;
            String text = new String(e.getValue(), java.nio.charset.StandardCharsets.UTF_8);
            Matcher m = DOTTED.matcher(text);
            while (m.find()) keep.add(m.group().replace('.', '/'));
            // всё под package из mixins.json
            Matcher pm = MIXIN_PKG.matcher(text);
            while (pm.find()) keep.add(pm.group(1).replace('.', '/') + "/");  // префикс пакета
        }
        return keep;
    }

    /**
     * Строит карту старое-имя -> новое для переименуемых классов.
     * @param classNames внутренние имена всех классов в jar
     * @param keepNames  имена и префиксы пакетов, которые нельзя трогать
     * @param cfg        keep-паттерны (миксины, точки входа)
     */
    static Map<String, String> buildMap(Set<String> classNames, Set<String> keepNames, Cfg cfg) {
        Map<String, String> map = new LinkedHashMap<>();
        Map<String, String> outerNew = new LinkedHashMap<>();  // внешний класс -> новое простое имя
        int[] counter = {0};
        for (String name : classNames) {
            String outer = outerOf(name);
            if (!underPrefix(outer, cfg) || isKept(outer, keepNames, cfg)) continue;
            String newOuter = outerNew.computeIfAbsent(outer, o -> mangle(o, counter));
            if (name.equals(outer)) {
                map.put(name, newOuter);
            } else {
                // Outer$Inner -> newOuter$Inner (суффикс сохраняем, чтобы не плодить коллизии)
                map.put(name, newOuter + name.substring(outer.length()));
            }
        }
        return map;
    }

    private static boolean underPrefix(String internal, Cfg cfg) {
        if (cfg.renamePrefixes.isEmpty()) return false;
        for (String p : cfg.renamePrefixes) if (internal.startsWith(p)) return true;
        return false;
    }

    private static boolean isKept(String outer, Set<String> keepNames, Cfg cfg) {
        if (cfg.isKept(outer)) return true;
        if (keepNames.contains(outer)) return true;
        // под keep-префиксом пакета (из mixins.json package)
        for (String k : keepNames) {
            if (k.endsWith("/") && outer.startsWith(k)) return true;
        }
        return false;
    }

    private static String outerOf(String internal) {
        int dollar = internal.indexOf('$');
        return dollar < 0 ? internal : internal.substring(0, dollar);
    }

    /** Новое имя: тот же пакет, нечитаемое простое имя из I/l/1. */
    private static String mangle(String outer, int[] counter) {
        int slash = outer.lastIndexOf('/');
        String pkg = slash < 0 ? "" : outer.substring(0, slash + 1);
        return pkg + token(counter[0]++);
    }

    private static final char[] ALPHABET = {'I', 'l', '1'};

    private static String token(int n) {
        StringBuilder sb = new StringBuilder();
        n++;
        while (n > 0) {
            sb.append(ALPHABET[n % ALPHABET.length]);
            n /= ALPHABET.length;
        }
        return sb.toString();
    }

    private Renamer() {}
}
