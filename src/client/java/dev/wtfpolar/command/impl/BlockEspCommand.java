package dev.wtfpolar.command.impl;

import dev.wtfpolar.command.Command;
import dev.wtfpolar.utils.math.ChatUtils;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

public class BlockEspCommand extends Command {

    public static BlockEspCommand INSTANCE;

    public record EspEntry(Block block, int color) {}

    private final List<EspEntry> entries = new CopyOnWriteArrayList<>();

    public BlockEspCommand() {
        super("blockesp", ".blockesp <add|remove|list|clear> [блок] [цвет]", "Управление Block ESP");
        INSTANCE = this;
    }

    public List<EspEntry> getEntries() {
        return entries;
    }

    @Override
    public void execute(String[] args) {
        if (args.length < 1) {
            ChatUtils.addChatMessage("Использование: .blockesp <add|remove|list|clear>");
            return;
        }

        switch (args[0].toLowerCase()) {
            case "add" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("Использование: .blockesp add <блок> [цвет]");
                    return;
                }
                addBlock(args[1], args.length >= 3 ? args[2] : null);
            }
            case "remove" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("Использование: .blockesp remove <блок>");
                    return;
                }
                String name = args[1].toLowerCase();
                Block target = findBlock(name);
                if (target != null && entries.removeIf(e -> e.block() == target)) {
                    ChatUtils.addChatMessage("Блок §c" + name + " §7успешно удалён");
                    rescan();
                } else {
                    ChatUtils.addChatMessage("Блок с именем §c" + name + " §7отсутствует");
                }
            }
            case "list" -> {
                if (entries.isEmpty()) {
                    ChatUtils.addChatMessage("Список блоков не содержит элементов");
                    return;
                }
                ChatUtils.addChatMessage("Список всех блоков (" + entries.size() + "):");
                for (EspEntry e : entries) {
                    ChatUtils.addChatMessage("— §c" + Registries.BLOCK.getId(e.block()).getPath()
                            + (e.color() != -1 ? " §7(" + colorName(e.color()) + ")" : ""));
                }
            }
            case "clear" -> {
                ChatUtils.addChatMessage("Количество удалённых блоков: " + entries.size());
                entries.clear();
                rescan();
            }
            default -> ChatUtils.addChatMessage("Использование: .blockesp <add|remove|list|clear>");
        }
    }

    private void addBlock(String name, String colorName) {
        Block block = findBlock(name);
        if (block == null || block == Blocks.AIR) {
            ChatUtils.addChatMessage("Блок с именем §c" + name + " §7не найден");
            return;
        }
        entries.removeIf(e -> e.block() == block);
        int color = colorName != null ? EspColor.parse(colorName) : -1;
        entries.add(new EspEntry(block, color));
        ChatUtils.addChatMessage("Блок §c" + name + " §7успешно добавлен" + (colorName != null ? " (§c" + colorName + "§7)" : ""));
        rescan();
    }

    private Block findBlock(String name) {
        String raw = name.toLowerCase();
        Identifier id = Identifier.tryParse(raw.contains(":") ? raw : "minecraft:" + raw);
        if (id == null || !Registries.BLOCK.containsId(id)) return null;
        Block block = Registries.BLOCK.get(id);
        if (block == Blocks.AIR && !raw.equals("air") && !raw.equals("minecraft:air")) return null;
        return block;
    }

    private void rescan() {
        dev.wtfpolar.module.impl.render.BlockEsp esp = dev.wtfpolar.module.impl.render.BlockEsp.getInstance();
        if (esp != null) esp.rescan();
    }

    private String colorName(int color) {
        for (EspColor c : EspColor.values()) {
            if (c.argb() == color) return c.name().toLowerCase();
        }
        return "custom";
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        String[] parts = subPrefix.split(" ", -1);
        String sub = parts[0].toLowerCase();

        if (parts.length <= 1) {
            return List.of("add", "remove", "list", "clear").stream()
                    .filter(s -> s.startsWith(sub))
                    .collect(Collectors.toList());
        }

        if (parts.length == 2 && (sub.equals("add") || sub.equals("remove"))) {
            String blockPrefix = parts[1].toLowerCase();
            List<String> out = new ArrayList<>();
            for (Identifier id : Registries.BLOCK.getIds()) {
                String path = id.getPath();
                if (path.startsWith(blockPrefix)) {
                    out.add(sub + " " + path);
                    if (out.size() >= 20) break;
                }
            }
            return out;
        }

        if (parts.length == 3 && sub.equals("add")) {
            String colorPrefix = parts[2].toLowerCase();
            return Arrays.stream(EspColor.values())
                    .map(c -> c.name().toLowerCase())
                    .filter(n -> n.startsWith(colorPrefix))
                    .map(n -> "add " + parts[1] + " " + n)
                    .collect(Collectors.toList());
        }

        return List.of();
    }

    public enum EspColor {
        RED(255, 0, 0),
        GREEN(0, 255, 0),
        BLUE(0, 0, 255),
        YELLOW(255, 255, 0),
        PURPLE(128, 0, 128),
        ORANGE(255, 165, 0),
        PINK(255, 192, 203),
        CYAN(0, 255, 255),
        WHITE(255, 255, 255),
        BLACK(0, 0, 0),
        GRAY(128, 128, 128),
        BROWN(165, 42, 42),
        LIME(50, 205, 50),
        MAGENTA(255, 0, 255),
        GOLD(255, 215, 0),
        CORAL(255, 127, 80),
        TURQUOISE(64, 224, 208),
        CRIMSON(220, 20, 60),
        EMERALD(80, 200, 120);

        private final int argb;

        EspColor(int r, int g, int b) {
            this.argb = (140 << 24) | (r << 16) | (g << 8) | b;
        }

        public int argb() {
            return argb;
        }

        public static int parse(String name) {
            try {
                return valueOf(name.toUpperCase()).argb;
            } catch (IllegalArgumentException e) {
                return -1;
            }
        }
    }
}
