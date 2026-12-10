package dev.wtfpolar.manager.aim;

import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class AimStats {

    public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("apple-aim");

    private static final AimStats EMPTY = new AimStats();
    private static volatile AimStats active = EMPTY;
    private static volatile boolean loaded;

    private boolean available;
    private int rows;
    private int files;
    private double yawCap = 22.0D;
    private double pitchCap = 8.0D;
    private double accel = 10.0D;
    private double pauseRate = 0.06D;
    private double jitter = 0.15D;
    private double pitchShare = 0.32D;
    private double hitMeanMs = 110.0D;
    private double hitStdMs = 30.0D;
    private double speedP90 = 14.0D;
    private double attackShare = 1.0D;
    private String summary = "датасетов нет";

    public static AimStats active() {
        if (!loaded) {
            synchronized (AimStats.class) {
                if (!loaded) reload();
            }
        }
        return active;
    }

    public static synchronized AimStats reload() {
        AimStats stats = new AimStats();
        stats.compute();
        active = stats;
        loaded = true;
        return stats;
    }

    public boolean available() { return available; }
    public int rows() { return rows; }
    public int files() { return files; }
    public double yawCap() { return yawCap; }
    public double pitchCap() { return pitchCap; }
    public double accel() { return accel; }
    public double pauseRate() { return pauseRate; }
    public double jitter() { return jitter; }
    public double pitchShare() { return pitchShare; }
    public double hitMeanMs() { return hitMeanMs; }
    public double hitStdMs() { return hitStdMs; }
    public double speedP90() { return speedP90; }
    public double attackShare() { return attackShare; }
    public String summary() { return summary; }

    private void compute() {
        Path dir = DIR;
        List<Double> speeds = new ArrayList<>();
        List<Double> absYaw = new ArrayList<>();
        List<Double> absPitch = new ArrayList<>();
        List<Double> accels = new ArrayList<>();
        List<Double> diffs = new ArrayList<>();
        List<Double> shares = new ArrayList<>();
        List<Double> intervals = new ArrayList<>();
        List<Double> attackSpeeds = new ArrayList<>();
        int[] counters = new int[2];
        int parsedFiles = 0;
        try {
            if (!Files.isDirectory(dir)) {
                summary = "датасетов нет (папка " + dir + ")";
                return;
            }
            List<Path> files;
            try (Stream<Path> stream = Files.list(dir)) {
                files = stream.filter(p -> p.getFileName().toString().endsWith(".csv")).toList();
            }
            for (Path path : files) {
                int parsed = parse(path, speeds, absYaw, absPitch, accels, diffs, shares, intervals, attackSpeeds, counters);
                if (parsed > 0) parsedFiles++;
            }
        } catch (Exception e) {
            summary = "ошибка чтения: " + e.getMessage();
            return;
        }
        files = parsedFiles;
        rows = speeds.size();
        if (rows == 0) {
            summary = "датасеты пустые";
            return;
        }

        yawCap = clamp(percentile(absYaw, 0.97D), 5.0D, 80.0D);
        pitchCap = clamp(percentile(absPitch, 0.97D), 3.0D, 40.0D);
        accel = clamp(percentile(accels, 0.60D), 1.5D, 40.0D);
        speedP90 = clamp(percentile(speeds, 0.90D), 2.0D, 70.0D);
        pauseRate = (double) counters[0] / rows;
        double meanDiff = mean(diffs);
        jitter = clamp(std(diffs, meanDiff) * 0.6D, 0.02D, 1.5D);
        pitchShare = clamp(mean(shares), 0.08D, 0.75D);
        hitMeanMs = intervals.isEmpty() ? 110.0D : clamp(mean(intervals), 40.0D, 700.0D);
        hitStdMs = intervals.isEmpty() ? 30.0D : clamp(std(intervals, mean(intervals)), 8.0D, 180.0D);
        double p90 = percentile(speeds, 0.90D);
        int fast = 0;
        for (double speed : attackSpeeds) if (speed > p90) fast++;
        attackShare = attackSpeeds.isEmpty() ? 1.0D : 1.0D - (double) fast / attackSpeeds.size();
        available = rows >= 120;
        summary = String.format(Locale.ROOT,
                "датасет: %d тиков из %d файл(ов), cap %s°/тик, разгон %s°/тик², паузы %s%%, джиттер %s°, удар %s±%s мс",
                rows, files, f1(yawCap), f1(accel), Math.round(pauseRate * 100.0D), f2(jitter),
                Math.round(hitMeanMs), Math.round(hitStdMs));
    }

    private int parse(Path path, List<Double> speeds, List<Double> absYaw, List<Double> absPitch,
                      List<Double> accels, List<Double> diffs, List<Double> shares,
                      List<Double> intervals, List<Double> attackSpeeds, int[] counters) {
        int parsed = 0;
        int prevTick = Integer.MIN_VALUE;
        int prevTid = -1;
        double prevSpeed = -1.0D;
        double lastSpeed = 0.0D;
        long prevAttackMs = 0L;
        int prevAttackTid = -1;
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.charAt(0) < '0') continue;
                String[] parts = line.split(",");
                if (parts.length < 11) continue;
                long ms = (long) Double.parseDouble(parts[0]);
                int tick = (int) Double.parseDouble(parts[1]);
                double dy = Double.parseDouble(parts[2]);
                double dp = Double.parseDouble(parts[3]);
                int tid = (int) Double.parseDouble(parts[6]);
                int atk = (int) Double.parseDouble(parts[10]);
                parsed++;
                if (tid >= 0 && prevTid == tid && tick == prevTick + 1) {
                    double speed = Math.hypot(dy, dp);
                    speeds.add(speed);
                    absYaw.add(Math.abs(dy));
                    absPitch.add(Math.abs(dp));
                    if (speed < 0.35D) counters[0]++;
                    if (prevSpeed >= 0.0D) {
                        double delta = speed - prevSpeed;
                        diffs.add(delta);
                        if (delta > 0.0D) accels.add(delta);
                    }
                    if (speed > 0.8D) shares.add(Math.abs(dp) / (speed + 0.001D));
                    prevSpeed = speed;
                    lastSpeed = speed;
                } else {
                    prevSpeed = -1.0D;
                }
                if (atk == 1) {
                    counters[1]++;
                    if (lastSpeed > 0.0D) attackSpeeds.add(lastSpeed);
                    if (prevAttackMs > 0L && ms - prevAttackMs <= 1500L && prevAttackTid == tid) {
                        intervals.add((double) (ms - prevAttackMs));
                    }
                    prevAttackMs = ms;
                    prevAttackTid = tid;
                }
                prevTick = tick;
                prevTid = tid;
            }
        } catch (Exception e) {
            System.err.println("[Apple Aim] parse failed " + path + ": " + e);
        }
        return parsed;
    }

    private static double percentile(List<Double> values, double p) {
        if (values.isEmpty()) return 0.0D;
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int index = (int) Math.round(p * (sorted.size() - 1));
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, index)));
    }

    private static double mean(List<Double> values) {
        if (values.isEmpty()) return 0.0D;
        double sum = 0.0D;
        for (double value : values) sum += value;
        return sum / values.size();
    }

    private static double std(List<Double> values, double mean) {
        if (values.size() < 2) return 0.0D;
        double sum = 0.0D;
        for (double value : values) {
            double diff = value - mean;
            sum += diff * diff;
        }
        return Math.sqrt(sum / (values.size() - 1));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String f1(double value) { return String.format(Locale.ROOT, "%.1f", value); }
    private static String f2(double value) { return String.format(Locale.ROOT, "%.2f", value); }
}
