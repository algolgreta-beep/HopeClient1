package dev.wtfpolar.command.impl;

import dev.wtfpolar.command.Command;
import dev.wtfpolar.utils.irc.IrcChat;
import dev.wtfpolar.utils.math.ChatUtils;

import java.util.List;

public class IrcCommand extends Command {

    public IrcCommand() {
        super("irc", ".irc <on|off|prefix|сообщение>", "IRC-чат с сайта");
    }

    @Override
    public void execute(String[] args) {
        IrcChat irc = IrcChat.get();

        if (args.length == 0) {
            ChatUtils.addChatMessage("§7irc: " + (irc.isEnabled() ? "§aвкл" : "§cвыкл")
                    + " §8| §7префикс: §f" + (irc.getPrefix().isEmpty() ? "нет" : irc.getPrefix()));
            ChatUtils.addChatMessage("§7Доступные: §f" + String.join(", ", IrcChat.ALL_PREFIXES));
            return;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "on" -> {
                irc.setEnabled(true);
                ChatUtils.addChatMessage("§aIRC включён");
            }
            case "off" -> {
                irc.setEnabled(false);
                ChatUtils.addChatMessage("§7IRC выключен");
            }
            case "token" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§7.irc token <jwt> §8— dev-вход без лаунчера");
                    return;
                }
                dev.wtfpolar.cosmetic.AccountLink.setToken(args[1]);
                ChatUtils.addChatMessage("§7Токен задан, проверяю... §8(теперь .irc on)");
            }
            case "prefix" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("§7.irc prefix <" + String.join("|", IrcChat.ALL_PREFIXES) + ">");
                    ChatUtils.addChatMessage("§7или §f.irc prefix clear");
                    return;
                }
                String p = args[1].toLowerCase();
                if (p.equals("clear")) {
                    irc.setPrefix("");
                    ChatUtils.addChatMessage("§7Префикс очищен");
                } else if (IrcChat.ALL_PREFIXES.contains(p)) {
                    irc.setPrefix(p);
                    ChatUtils.addChatMessage("§aПрефикс: §f" + p);
                } else {
                    ChatUtils.addChatMessage("§cНет такого префикса. Доступные: §f" + String.join(", ", IrcChat.ALL_PREFIXES));
                }
            }
            default -> {
                String text = String.join(" ", args);
                if (!irc.isEnabled()) {
                    ChatUtils.addChatMessage("§cIRC выключен — включи: .irc on");
                    return;
                }
                irc.send(text);
            }
        }
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        if (subPrefix.isEmpty()) return List.of("on", "off", "prefix", "token");
        if ("prefix".equals(subPrefix.toLowerCase())) return IrcChat.ALL_PREFIXES;
        return List.of("on", "off", "prefix", "token");
    }
}
