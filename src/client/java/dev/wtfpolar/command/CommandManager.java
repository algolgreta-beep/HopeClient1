package dev.wtfpolar.command;

import dev.wtfpolar.command.impl.BindCommand;
import dev.wtfpolar.command.impl.BlockEspCommand;
import dev.wtfpolar.command.impl.CfgCommand;
import dev.wtfpolar.command.impl.FriendCommand;
import dev.wtfpolar.command.impl.GpsCommand;
import dev.wtfpolar.command.impl.PrefixCommand;
import dev.wtfpolar.command.impl.SpecCommand;
import dev.wtfpolar.command.impl.WayCommand;
import dev.wtfpolar.command.impl.AhCommand;
import dev.wtfpolar.command.impl.EcranCommand;
import dev.wtfpolar.command.impl.IrcCommand;
import dev.wtfpolar.utils.math.ChatUtils;

import java.util.*;
import java.util.stream.Collectors;

public class CommandManager {
    private char prefix = '.';
    private final Map<String, Command> commands = new LinkedHashMap<>();

    public void init() {
        register(new CfgCommand());
        register(new FriendCommand());
        register(new PrefixCommand());
        register(new BlockEspCommand());
        register(new BindCommand());
        register(new GpsCommand());
        register(new WayCommand());
        register(new SpecCommand());
        register(new AhCommand());
        register(new EcranCommand());
        register(new IrcCommand());
        register(new dev.wtfpolar.command.impl.RecordCommand());
    }

    public void register(Command command) {
        commands.put(command.getName().toLowerCase(), command);
    }

    public char getPrefix() { return prefix; }
    public void setPrefix(char prefix) { this.prefix = prefix; }

    private com.mojang.brigadier.CommandDispatcher<net.minecraft.command.CommandSource> dispatcher;

    public com.mojang.brigadier.CommandDispatcher<net.minecraft.command.CommandSource> dispatcher() {
        if (dispatcher == null) {
            dispatcher = new com.mojang.brigadier.CommandDispatcher<>();
            for (Command cmd : commands.values()) {
                dispatcher.register(
                    com.mojang.brigadier.builder.LiteralArgumentBuilder.<net.minecraft.command.CommandSource>literal(cmd.getName())
                        .executes(ctx -> { cmd.execute(new String[0]); return 1; })
                        .then(com.mojang.brigadier.builder.RequiredArgumentBuilder
                            .<net.minecraft.command.CommandSource, String>argument("args", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                            .suggests((ctx, builder) -> {
                                cmd.getSuggestions(builder.getRemaining()).forEach(builder::suggest);
                                return builder.buildFuture();
                            })
                            .executes(ctx -> {
                                cmd.execute(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "args").split("\\s+"));
                                return 1;
                            }))
                );
            }
        }
        return dispatcher;
    }

    public boolean handleMessage(String message) {
        if (message.isEmpty() || message.charAt(0) != prefix) return false;

        String[] parts = message.substring(1).trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            showAll();
            return true;
        }

        String commandName = parts[0].toLowerCase();
        Command command = commands.get(commandName);

        if (command == null) {
            ChatUtils.addChatMessage("§cНеизвестная команда: §r" + commandName);
            showAll();
            return true;
        }

        command.execute(Arrays.copyOfRange(parts, 1, parts.length));
        return true;
    }

    public List<String> getSuggestions(String input) {
        if (input.isEmpty() || input.charAt(0) != prefix) return Collections.emptyList();

        String without = input.substring(1);

        if (!without.contains(" ")) {
            return commands.entrySet().stream()
                    .filter(e -> e.getKey().startsWith(without.toLowerCase()))
                    .map(e -> prefix + e.getKey())
                    .collect(Collectors.toList());
        }

        String[] parts = without.split(" ", 2);
        String cmdName = parts[0].toLowerCase();
        String subPrefix = parts.length > 1 ? parts[1] : "";

        Command cmd = commands.get(cmdName);
        if (cmd == null) return Collections.emptyList();

        return cmd.getSuggestions(subPrefix).stream()
                .map(s -> prefix + cmdName + " " + s)
                .collect(Collectors.toList());
    }

    private void showAll() {
        String list = commands.keySet().stream()
                .map(n -> "§a" + prefix + n)
                .collect(Collectors.joining("§7, "));
        ChatUtils.addChatMessage("§7Команды: " + list);
    }
}
