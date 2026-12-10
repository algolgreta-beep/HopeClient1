package dev.wtfpolar.utils.security;

import net.minecraft.client.MinecraftClient;
import javax.swing.JOptionPane;
import java.awt.GraphicsEnvironment;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AnalysisToolNotice {
    private static final Set<String> IDA_NAMES = Set.of(
            "ida.exe", "ida64.exe", "idaq.exe", "idaq64.exe", "idat.exe", "idat64.exe");
    private static final AtomicBoolean STARTED = new AtomicBoolean();
    private static final AtomicBoolean NOTIFIED = new AtomicBoolean();

    private AnalysisToolNotice() {}

    public static boolean isIdaExecutable(String command) {
        if (command == null) return false;
        String normalized = command.replace('\\', '/');
        String name = normalized.substring(normalized.lastIndexOf('/') + 1);
        return IDA_NAMES.contains(name.toLowerCase(Locale.ROOT));
    }

    private static boolean detected() {
        try (var processes = ProcessHandle.allProcesses()) {
            return processes.anyMatch(process -> process.info().command()
                    .map(AnalysisToolNotice::isIdaExecutable).orElse(false));
        } catch (SecurityException ignored) {
            return false;
        }
    }

    public static boolean start() {
        if (!STARTED.compareAndSet(false, true)) return !NOTIFIED.get();
        if (detected()) {
            notifyAndClose();
            return false;
        }
        Thread monitor = new Thread(() -> {
            while (!NOTIFIED.get()) {
                try { Thread.sleep(5000); }
                catch (InterruptedException ignored) { return; }
                if (detected()) {
                    MinecraftClient.getInstance().execute(AnalysisToolNotice::notifyAndClose);
                    return;
                }
            }
        }, "AppleAnalysisNotice");
        monitor.setDaemon(true);
        monitor.start();
        return true;
    }

    private static void notifyAndClose() {
        if (!NOTIFIED.compareAndSet(false, true)) return;
        String message = "Пожалуйста, закройте IDA Pro перед запуском клиента.\n"
                + "Клиент будет закрыт. Аккаунт не заблокирован.";
        System.err.println("[Apple] " + message);
        try {
            if (!GraphicsEnvironment.isHeadless()) {
                JOptionPane.showMessageDialog(null, message, "Apple — предупреждение",
                        JOptionPane.WARNING_MESSAGE);
            }
        } finally {
            MinecraftClient.getInstance().scheduleStop();
        }
    }
}
