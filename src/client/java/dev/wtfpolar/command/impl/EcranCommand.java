package dev.wtfpolar.command.impl;

import dev.wtfpolar.command.Command;
import dev.wtfpolar.media.MediaScreen;
import dev.wtfpolar.utils.math.ChatUtils;

public class EcranCommand extends Command {

    public EcranCommand() {
        super("ecran", ".ecran <ссылка | off | pause | volume 0-100>", "Экран с видео YouTube в мире");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            ChatUtils.addChatMessage("§e[Экран] §7Использование: §f.ecran <ссылка на youtube>§7, §f.ecran off§7, §f.ecran pause§7, §f.ecran volume <0-100>");
            return;
        }
        String sub = args[0].toLowerCase();
        if (sub.equals("off") || sub.equals("стоп") || sub.equals("stop")) {
            MediaScreen.get().stop(false);
            return;
        }
        if (sub.equals("pause") || sub.equals("пауза")) {
            MediaScreen.get().togglePause();
            ChatUtils.addChatMessage("§e[Экран] §7Пауза переключена.");
            return;
        }
        if (sub.equals("volume") || sub.equals("громкость")) {
            if (args.length < 2) {
                ChatUtils.addChatMessage("§e[Экран] §cУкажи громкость: .ecran volume 50");
                return;
            }
            try {
                int v = Integer.parseInt(args[1]);
                MediaScreen.get().setVolume(v);
                ChatUtils.addChatMessage("§e[Экран] §7Громкость: §a" + Math.max(0, Math.min(100, v)) + "%");
            } catch (NumberFormatException e) {
                ChatUtils.addChatMessage("§e[Экран] §cНе число: " + args[1]);
            }
            return;
        }
        if (!sub.startsWith("http")) {
            ChatUtils.addChatMessage("§e[Экран] §cНужна ссылка на видео: .ecran https://www.youtube.com/watch?v=...");
            return;
        }
        if (MediaScreen.get().isActive()) {
            ChatUtils.addChatMessage("§e[Экран] §7Старое видео выключаю...");
        }
        MediaScreen.get().place(String.join(" ", args));
    }
}
