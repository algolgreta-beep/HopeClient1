package dev.wtfpolar.command.impl;

import com.google.gson.*;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.Client;
import dev.wtfpolar.command.Command;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.theme.ThemeColor;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.colors.ColorFormatting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.ChatUtils;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public class WayCommand extends Command implements IMinecraft {

    private static final Path FILE = Path.of("C:/AppleDlc/Apple/waypoints.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private record Waypoint(String name, Vec3d pos) {}

    private final Map<String, Waypoint> waypoints = new ConcurrentHashMap<>();

    public WayCommand() {
        super("way", ".way <add|delete|clear|list>", "Р’РµР№РїРѕРёРЅС‚С‹ вЂ” РјРµС‚РєРё РЅР° РєРѕРѕСЂРґРёРЅР°С‚Р°С…");
        load();
        Client.eventHandler().subscribe(this);
    }

    @Override

    public void execute(String[] args) {
        if (args.length == 0) { showHelp(); return; }

        switch (args[0].toLowerCase()) {
            case "add" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("В§7РСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ: В§f.way add <РёРјСЏ> [x y z]");
                    return;
                }
                String name = args[1];
                Vec3d pos;
                if (args.length >= 5) {
                    try {
                        pos = new Vec3d(
                                Double.parseDouble(args[2]),
                                Double.parseDouble(args[3]),
                                Double.parseDouble(args[4]));
                    } catch (NumberFormatException ex) {
                        ChatUtils.addChatMessage("В§cРћС€РёР±РєР°: РЅРµРІРµСЂРЅС‹Рµ РєРѕРѕСЂРґРёРЅР°С‚С‹");
                        return;
                    }
                } else {
                    if (mc.player == null) {
                        ChatUtils.addChatMessage("В§cР’С‹ РЅРµ РІ РјРёСЂРµ, СѓРєР°Р¶РёС‚Рµ РєРѕРѕСЂРґРёРЅР°С‚С‹: В§f.way add <РёРјСЏ> <x> <y> <z>");
                        return;
                    }
                    pos = mc.player.getEntityPos();
                }

                boolean replaced = waypoints.put(name.toLowerCase(), new Waypoint(name, pos)) != null;
                save();
                ChatUtils.addChatMessage((replaced ? "В§aР’РµР№РїРѕРёРЅС‚ РѕР±РЅРѕРІР»С‘РЅ: В§f" : "В§aР’РµР№РїРѕРёРЅС‚ РґРѕР±Р°РІР»РµРЅ: В§f")
                        + name + " В§7(" + (int) pos.x + ", " + (int) pos.y + ", " + (int) pos.z + ")");
            }
            case "delete", "del", "remove" -> {
                if (args.length < 2) {
                    ChatUtils.addChatMessage("В§7РСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ: В§f.way delete <РёРјСЏ>");
                    return;
                }
                if (waypoints.remove(args[1].toLowerCase()) != null) {
                    save();
                    ChatUtils.addChatMessage("В§aР’РµР№РїРѕРёРЅС‚ СѓРґР°Р»С‘РЅ: В§f" + args[1]);
                } else {
                    ChatUtils.addChatMessage("В§cР’РµР№РїРѕРёРЅС‚ РЅРµ РЅР°Р№РґРµРЅ: В§f" + args[1]);
                }
            }
            case "clear" -> {
                int count = waypoints.size();
                waypoints.clear();
                save();
                ChatUtils.addChatMessage("В§aРЈРґР°Р»РµРЅРѕ РІРµР№РїРѕРёРЅС‚РѕРІ: В§f" + count);
            }
            case "list" -> {
                if (waypoints.isEmpty()) {
                    ChatUtils.addChatMessage("В§7Р’РµР№РїРѕРёРЅС‚РѕРІ РЅРµС‚");
                    return;
                }
                ChatUtils.addChatMessage("В§7Р’РµР№РїРѕРёРЅС‚С‹ (В§f" + waypoints.size() + "В§7):");
                for (Waypoint w : waypoints.values()) {
                    ChatUtils.addChatMessage("В§8вЂў В§f" + w.name()
                            + " В§7вЂ” В§f" + (int) w.pos().x + ", " + (int) w.pos().y + ", " + (int) w.pos().z);
                }
            }
            default -> showHelp();
        }
    }

    @Override
    public List<String> getSuggestions(String subPrefix) {
        String lower = subPrefix.toLowerCase();

        if (lower.startsWith("delete ") || lower.startsWith("del ") || lower.startsWith("remove ")) {
            String sub = lower.substring(0, lower.indexOf(' '));
            String namePart = lower.substring(sub.length() + 1);
            return waypoints.values().stream()
                    .filter(w -> w.name().toLowerCase().startsWith(namePart))
                    .map(w -> sub + " " + w.name())
                    .toList();
        }

        return Stream.of("add", "delete", "clear", "list")
                .filter(s -> s.startsWith(lower))
                .toList();
    }

    @EventHandler
    public void onDisplay(EventDisplay e) {
        if (mc.player == null || mc.world == null || waypoints.isEmpty()) return;
        if (mc.options.hudHidden) return;

        Font font = Fonts.sf_medium;
        float fontSize = 8;

        Vec3d camPos = mc.gameRenderer.getCamera().getCameraPos();

        float maxRenderDist = Math.max(64, mc.options.getViewDistance().getValue() * 16 - 16);

        for (Waypoint w : waypoints.values()) {
            float dist = (float) camPos.distanceTo(w.pos());

            Vec3d renderPos = w.pos();
            boolean clamped = dist > maxRenderDist;
            if (clamped) {
                renderPos = camPos.add(w.pos().subtract(camPos).normalize().multiply(maxRenderDist));
            }

            Vec3d screen = Projection.worldSpaceToScreenSpace(renderPos);
            if (screen.z <= 0 || screen.z >= 1) continue;

            String text = w.name() + " " + ColorFormatting.getColor(ThemeColor.getDarkTextColor(1)) + (int) dist + "Рј";

            float wr = font.getWidth(text, fontSize) + 10;
            float h = 13;
            float x = (float) screen.x - wr / 2F;
            float y = (float) screen.y - h - 6;

            RenderUtil.Blur.blur(x, y, wr, h, 1, 4, ColorUtil.getRectColor(1));
            RenderUtil.Render2D.outline(x, y, wr, h, 0.5F, ThemeColor.getOutlineColor(1), 4);

            font.drawCentered(text, x + wr / 2F, y + 1.8F, fontSize, ThemeColor.getTextColor(1));

            if (!clamped) {
                RenderUtil.Render2D.rect((float) screen.x - 1.5F, (float) screen.y - 1.5F, 3, 3,
                        ColorUtil.getClientColor1(1), 1.5F);
            }
        }
    }

    private void save() {
        JsonArray arr = new JsonArray();
        for (Waypoint w : waypoints.values()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("name", w.name());
            obj.addProperty("x", w.pos().x);
            obj.addProperty("y", w.pos().y);
            obj.addProperty("z", w.pos().z);
            arr.add(obj);
        }
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer wtr = new OutputStreamWriter(new FileOutputStream(FILE.toFile()), StandardCharsets.UTF_8)) {
                GSON.toJson(arr, wtr);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void load() {
        if (!Files.exists(FILE)) return;
        try (Reader r = new InputStreamReader(new FileInputStream(FILE.toFile()), StandardCharsets.UTF_8)) {
            JsonArray arr = JsonParser.parseReader(r).getAsJsonArray();
            waypoints.clear();
            for (JsonElement el : arr) {
                JsonObject obj = el.getAsJsonObject();
                String name = obj.get("name").getAsString();
                Vec3d pos = new Vec3d(
                        obj.get("x").getAsDouble(),
                        obj.get("y").getAsDouble(),
                        obj.get("z").getAsDouble());
                waypoints.put(name.toLowerCase(), new Waypoint(name, pos));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void showHelp() {
        ChatUtils.addChatMessage("В§7.way В§fadd В§7<РёРјСЏ> [x y z] В§8| В§7.way В§fdelete В§7<РёРјСЏ> В§8| В§7.way В§fclear В§8| В§7.way В§flist");
    }
}
