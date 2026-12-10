package dev.hope.obf;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.ClassNode;

import java.io.*;
import java.nio.file.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.*;
import java.util.zip.CRC32;

/**
 * Обфускатор jar клиента Hope.
 *
 * Преобразования к каждому .class:
 *   1. удаление отладочной информации (номера строк, имена локальных, SourceFile);
 *   2. шифрование строковых констант (расшифровка только в рантайме);
 *   3. обфускация числовых констант;
 *   4. (опц., --rename) переименование собственных классов в мусорные имена.
 * Ресурсы (json, png, mixins) копируются как есть.
 *
 * Использование:
 *   Main input.jar output.jar [--no-strings] [--no-const] [--keep-debug]
 *                             [--rename] [--pkg dev.wtfpolar] [--pkg dev.hope]
 */
public final class Main {

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("usage: Main <input.jar> <output.jar> [--no-strings] [--no-const] [--keep-debug] [--rename] [--pkg <пакет>]");
            System.exit(2);
        }
        Cfg cfg = new Cfg();
        for (int i = 2; i < args.length; i++) {
            switch (args[i]) {
                case "--no-strings" -> cfg.encryptStrings = false;
                case "--no-const" -> cfg.junk = false;
                case "--keep-debug" -> cfg.stripDebug = false;
                case "--rename" -> cfg.rename = true;
                case "--pkg" -> {
                    if (i + 1 >= args.length) { System.err.println("--pkg требует пакет"); System.exit(2); }
                    String pkg = args[++i].replace('.', '/');
                    if (!pkg.endsWith("/")) pkg += "/";
                    cfg.renamePrefixes.add(pkg);
                }
                default -> System.err.println("неизвестный флаг: " + args[i]);
            }
        }
        if (cfg.rename && cfg.renamePrefixes.isEmpty()) cfg.renamePrefixes.add("dev/wtfpolar/");

        Path in = Paths.get(args[0]), out = Paths.get(args[1]);
        if (!Files.exists(in)) { System.err.println("нет файла: " + in); System.exit(2); }

        long t0 = System.currentTimeMillis();
        Random rnd = new Random(cfg.seed);

        // ---- проход 1: читаем весь jar в память (порядок сохраняем)
        Map<String, byte[]> entries = new LinkedHashMap<>();
        Map<String, Boolean> stored = new LinkedHashMap<>();
        try (JarFile jar = new JarFile(in.toFile())) {
            var it = jar.entries();
            while (it.hasMoreElements()) {
                JarEntry e = it.nextElement();
                if (e.isDirectory()) continue;
                entries.put(e.getName(), jar.getInputStream(e).readAllBytes());
                stored.put(e.getName(), e.getMethod() == JarEntry.STORED);
            }
        }

        // ---- карта переименования
        Remapper remapper = null;
        Map<String, String> renameMap = Map.of();
        if (cfg.rename) {
            Set<String> classNames = new TreeSet<>();
            for (String name : entries.keySet()) {
                if (name.endsWith(".class")) classNames.add(name.substring(0, name.length() - 6));
            }
            Set<String> keep = Renamer.collectKeepNames(entries);
            renameMap = Renamer.buildMap(classNames, keep, cfg);
            remapper = new SimpleRemapper(renameMap);
        }

        // ---- проход 2: преобразуем и пишем
        int classes = 0, strings = 0, consts = 0, resources = 0;
        try (JarOutputStream jos = new JarOutputStream(new BufferedOutputStream(Files.newOutputStream(out)))) {
            for (Map.Entry<String, byte[]> e : entries.entrySet()) {
                String name = e.getKey();
                byte[] data = e.getValue();
                if (name.endsWith(".class")) {
                    String internal = name.substring(0, name.length() - 6);
                    if (!cfg.isRaw(internal)) {
                        try {
                            int[] stat = new int[2];
                            data = transform(data, cfg, rnd, remapper, stat);
                            strings += stat[0];
                            consts += stat[1];
                            classes++;
                        } catch (Throwable ex) {
                            System.err.println("пропущен " + name + ": " + ex);
                        }
                    }
                    String newInternal = renameMap.getOrDefault(internal, internal);
                    name = newInternal + ".class";
                } else {
                    resources++;
                }
                write(jos, name, data, Boolean.TRUE.equals(stored.get(e.getKey())));
            }
        }
        System.out.printf("готово за %d мс: классов %d, строк %d, констант %d, ресурсов %d, переименовано %d%n",
                System.currentTimeMillis() - t0, classes, strings, consts, resources, renameMap.size());
        System.out.println("выход: " + out.toAbsolutePath());
    }

    private static byte[] transform(byte[] cls, Cfg cfg, Random rnd, Remapper remapper, int[] stat) {
        ClassReader cr = new ClassReader(cls);
        int flags = cfg.stripDebug ? ClassReader.SKIP_DEBUG : 0;
        ClassNode cn = new ClassNode();
        if (remapper != null) {
            cr.accept(new ClassRemapper(cn, remapper), flags);
        } else {
            cr.accept(cn, flags);
        }
        if (cfg.stripDebug) cn.sourceFile = null;

        int consts = cfg.junk ? Constants.apply(cn, rnd) : 0;
        int strings = cfg.encryptStrings ? StringCrypt.apply(cn, rnd) : 0;
        stat[0] = strings;
        stat[1] = consts;

        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }

    private static void write(JarOutputStream jos, String name, byte[] data, boolean stored) throws IOException {
        JarEntry out = new JarEntry(name);
        if (stored) {
            out.setMethod(JarEntry.STORED);
            out.setSize(data.length);
            CRC32 crc = new CRC32();
            crc.update(data);
            out.setCrc(crc.getValue());
        }
        jos.putNextEntry(out);
        jos.write(data);
        jos.closeEntry();
    }

    private Main() {}
}
