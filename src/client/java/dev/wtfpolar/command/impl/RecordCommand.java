package dev.wtfpolar.command.impl;

import dev.wtfpolar.Client;
import dev.wtfpolar.command.Command;
import dev.wtfpolar.utils.math.ChatUtils;
import java.util.List;
import java.util.Locale;

public class RecordCommand extends Command {
    public RecordCommand() {
        super("record", ".record start [label] | stop | status | goal <x> <y> <z>", "Record demonstrations to CSV");
    }
    @Override
    public void execute(String[] args) {
        var recorder = Client.get().playerRecorder();
        if (args.length == 0) { ChatUtils.addChatMessage(getUsage()); return; }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "start" -> recorder.startRecording(args.length > 1 ? args[1] : "manual");
            case "stop" -> recorder.stopRecording();
            case "status" -> ChatUtils.addChatMessage(recorder.status());
            case "goal" -> {
                try {
                    if (args.length != 4) throw new IllegalArgumentException();
                    double x = Double.parseDouble(args[1]), y = Double.parseDouble(args[2]), z = Double.parseDouble(args[3]);
                    if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) throw new IllegalArgumentException();
                    recorder.setGoal(x, y, z);
                } catch (IllegalArgumentException e) { ChatUtils.addChatMessage("Usage: .record goal <x> <y> <z>"); }
            }
            default -> ChatUtils.addChatMessage(getUsage());
        }
    }
    @Override
    public List<String> getSuggestions(String prefix) {
        return List.of("start", "stop", "status", "goal").stream().filter(s -> s.startsWith(prefix)).toList();
    }
}
