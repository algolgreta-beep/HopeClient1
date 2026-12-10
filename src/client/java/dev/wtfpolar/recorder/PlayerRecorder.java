package dev.wtfpolar.recorder;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import dev.wtfpolar.utils.math.ChatUtils;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public class PlayerRecorder {
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private BufferedWriter ticks, slots, events;
    private Path directory;
    private long tick, startNanos, snapshot;
    private boolean recording;
    private String goal = "", previousScreen = "";
    private Object recordedWorld;

    public PlayerRecorder() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> onTick());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> stopRecording());
    }
    public void startRecording() { startRecording("manual"); }
    public void startRecording(String label) {
        if (recording) { message("Already recording. Use .record stop first."); return; }
        if (mc.player == null || mc.world == null) { message("Join a world first."); return; }
        label = label.replaceAll("[^a-zA-Z0-9_-]", "_");
        if (label.isEmpty()) label = "manual";
        label = label.substring(0, Math.min(48, label.length()));
        String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                + "-" + label + "-" + UUID.randomUUID().toString().substring(0, 8);
        directory = mc.runDirectory.toPath().resolve("recordings").resolve(name);
        try {
            Files.createDirectories(directory);
            ticks = open("ticks.csv"); slots = open("slots.csv"); events = open("events.csv");
            row(ticks, "tick", "elapsed_ms", "dimension", "x", "y", "z", "yaw", "pitch",
                    "vx", "vy", "vz", "forward", "backward", "left", "right", "jump", "sneak",
                    "sprint_key", "sprinting", "attack", "use", "on_ground", "health", "food",
                    "selected_slot", "screen", "sync_id", "target_block", "goal", "nearby_blocks");
            row(slots, "tick", "elapsed_ms", "snapshot_id", "phase", "sync_id", "slot", "item", "count", "components");
            row(events, "tick", "elapsed_ms", "event", "sync_id", "slot", "button", "action", "detail");
            tick = 0; snapshot = 0; goal = ""; previousScreen = ""; startNanos = System.nanoTime();
            recordedWorld = mc.world; recording = true;
            row(events, tick, elapsed(), "start", "", "", "", "", label);
            flush();
            message("Recording started: " + directory);
        } catch (IOException e) { fail(e); }
    }
    private BufferedWriter open(String name) throws IOException {
        return Files.newBufferedWriter(directory.resolve(name), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    }
    private void onTick() {
        if (!recording) return;
        if (mc.player == null || mc.world == null || mc.world != recordedWorld || !mc.player.isAlive()) {
            stopRecording(); return;
        }
        if (mc.isPaused()) return;
        try {
            var p = mc.player;
            String screen = mc.currentScreen == null ? "" : mc.currentScreen.getClass().getSimpleName();
            String target = "";
            if (mc.crosshairTarget instanceof BlockHitResult hit
                    && hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
                BlockPos pos = hit.getBlockPos();
                target = pos.getX() + ":" + pos.getY() + ":" + pos.getZ() + ":" + hit.getSide();
            }
            StringBuilder nearby = new StringBuilder();
            BlockPos origin = p.getBlockPos();
            for (int dy = -1; dy <= 2; dy++) for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                if (!nearby.isEmpty()) nearby.append(';');
                nearby.append(dx).append(':').append(dy).append(':').append(dz).append('=')
                        .append(mc.world.getBlockState(origin.add(dx, dy, dz)));
            }
            row(ticks, tick, elapsed(), mc.world.getRegistryKey().getValue(), p.getX(), p.getY(), p.getZ(),
                    p.getYaw(), p.getPitch(), p.getVelocity().x, p.getVelocity().y, p.getVelocity().z,
                    mc.options.forwardKey.isPressed(), mc.options.backKey.isPressed(),
                    mc.options.leftKey.isPressed(), mc.options.rightKey.isPressed(),
                    mc.options.jumpKey.isPressed(), mc.options.sneakKey.isPressed(),
                    mc.options.sprintKey.isPressed(), p.isSprinting(), mc.options.attackKey.isPressed(),
                    mc.options.useKey.isPressed(), p.isOnGround(), p.getHealth(), p.getHungerManager().getFoodLevel(),
                    p.getInventory().getSelectedSlot(), screen, p.currentScreenHandler.syncId, target, goal, nearby);
            if (!screen.equals(previousScreen)) {
                row(events, tick, elapsed(), "screen", p.currentScreenHandler.syncId, "", "", "", screen);
                previousScreen = screen;
            }
            snapshotSlots(p.currentScreenHandler, "tick");
            tick++;
            if (tick % 20 == 0) flush();
        } catch (IOException e) { fail(e); }
    }
    public void recordSlotClick(int syncId, int slotId, int button, SlotActionType action) {
        if (!recording || mc.player == null) return;
        try {
            snapshotSlots(mc.player.currentScreenHandler, "before_click");
            row(events, tick, elapsed(), "slot_click", syncId, slotId, button, action.name(), "snapshot=" + snapshot);
        } catch (IOException e) { fail(e); }
    }
    private void snapshotSlots(ScreenHandler handler, String phase) throws IOException {
        snapshot++;
        for (var slot : handler.slots) {
            var stack = slot.getStack();
            row(slots, tick, elapsed(), snapshot, phase, handler.syncId, slot.id,
                    Registries.ITEM.getId(stack.getItem()), stack.getCount(), stack.getComponents());
        }
        var cursor = handler.getCursorStack();
        row(slots, tick, elapsed(), snapshot, phase, handler.syncId, -1,
                Registries.ITEM.getId(cursor.getItem()), cursor.getCount(), cursor.getComponents());
    }
    public void setGoal(double x, double y, double z) {
        if (!recording) { message("Start recording first."); return; }
        goal = x + ":" + y + ":" + z;
        try { row(events, tick, elapsed(), "goal", "", "", "", "", goal); }
        catch (IOException e) { fail(e); }
    }
    public void stopRecording() {
        if (!recording) return;
        recording = false;
        IOException failure = null;
        try { row(events, tick, elapsed(), "stop", "", "", "", "", ""); }
        catch (IOException e) { failure = e; }
        IOException closeFailure = closeWriters();
        recordedWorld = null;
        if (failure != null || closeFailure != null) message("Write error; check partial files: " + directory);
        else message("Saved " + tick + " ticks: " + directory);
    }
    private IOException closeWriters() {
        IOException failure = null;
        for (BufferedWriter writer : new BufferedWriter[]{ticks, slots, events}) {
            if (writer != null) try { writer.close(); } catch (IOException e) { failure = e; }
        }
        ticks = slots = events = null;
        return failure;
    }
    private void fail(IOException e) {
        recording = false; recordedWorld = null; closeWriters();
        message("Recording failed: " + e.getMessage() + ". Partial files: " + directory);
    }
    private void flush() throws IOException { ticks.flush(); slots.flush(); events.flush(); }
    private long elapsed() { return (System.nanoTime() - startNanos) / 1_000_000; }
    static void row(BufferedWriter writer, Object... values) throws IOException {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) writer.write(',');
            writer.write('"');
            writer.write(String.valueOf(values[i]).replace("\"", "\"\""));
            writer.write('"');
        }
        writer.write('\n');
    }
    private void message(String text) {
        System.out.println("[Recorder] " + text);
        if (mc.player != null) ChatUtils.addChatMessage("[Recorder] " + text);
    }
    public boolean isRecording() { return recording; }
    public String status() { return recording ? "Recording: " + tick + " ticks, " + directory : "Recording is off."; }
    public void test() { if (recording) stopRecording(); else startRecording(); }
}
