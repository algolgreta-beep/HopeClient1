package dev.hope.obf;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Настройки обфускации и keep-лист.
 *
 * Fabric-мод нельзя обфусцировать вслепую: загрузчик ищет точку входа и миксины
 * по именам из fabric.mod.json и *.mixins.json, а часть классов дёргается рефлексией.
 * Поэтому всё, что попадает под keep-правила, сохраняет имя и структуру.
 */
final class Cfg {
    boolean stripDebug = true;      // убрать номера строк, имена локальных переменных, SourceFile
    boolean encryptStrings = true;  // зашифровать строковые константы в коде
    boolean junk = true;            // вставить непрозрачные переходы и мусор
    boolean rename = false;         // переименование собственных классов (с keep-листом)
    long seed = System.nanoTime();

    /** Пакеты, под которыми классы можно переименовывать (внутренний формат a/b/). */
    final List<String> renamePrefixes = new ArrayList<>();

    /** Пакеты/классы, которые нельзя переименовывать (regex по внутреннему имени a/b/C). */
    final List<Pattern> keepClasses = new ArrayList<>();
    /** Классы, которые нельзя трогать вообще (ни строки, ни junk) — например уже нативные мосты. */
    final List<Pattern> keepRaw = new ArrayList<>();

    Cfg() {
        // точки входа и миксины Fabric
        keepClass(".*[Mm]ixin.*");
        keepClass(".*/mixin/.*");
        keepClass(".*ModInitializer.*");
        keepClass(".*ClientModInitializer.*");
    }

    void keepClass(String regex) { keepClasses.add(Pattern.compile(regex)); }
    void keepRaw(String regex) { keepRaw.add(Pattern.compile(regex)); }

    boolean isKept(String internalName) {
        for (Pattern p : keepClasses) if (p.matcher(internalName).matches()) return true;
        return false;
    }

    boolean isRaw(String internalName) {
        for (Pattern p : keepRaw) if (p.matcher(internalName).matches()) return true;
        return false;
    }
}
