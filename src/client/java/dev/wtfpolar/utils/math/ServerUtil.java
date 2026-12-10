package dev.wtfpolar.utils.math;

import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.taskript.StopWatch;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.scoreboard.*;
import net.minecraft.util.math.MathHelper;
import org.apache.commons.lang3.StringUtils;

@Getter
@UtilityClass
public class ServerUtil implements IMinecraft {
    private static final java.util.regex.Pattern ANARCHY_RE = java.util.regex.Pattern.compile("(?iu)анархия\\s*[-–—#:]?\\s*(\\d{1,6})");
    private static final java.util.regex.Pattern COLOR_CODE_RE = java.util.regex.Pattern.compile("§.");
    private static final java.util.regex.Pattern MIN_SEC_RE = java.util.regex.Pattern.compile("(\\d+):(\\d+)");
    private static final java.util.regex.Pattern NUMBER_RE = java.util.regex.Pattern.compile("(\\d+)");
    private final StopWatch pvpWatch = new StopWatch();
    public String server = "Local   ";
    public float TPS = 20;
    public long timestamp;
    @Getter
    public int anarchy;
    @Getter
    public boolean pvpEnd;

    public void tick() {
        server = getServer();
        anarchy = nullCheck() ? -1 : getAnarchyMode();
        pvpEnd = inPvpEnd();
        if (inPvp()) pvpWatch.reset();
    }

    public void packet(EventPacket e) {
        switch (e.getPacket()) {
            case WorldTimeUpdateS2CPacket time -> {
                long nanoTime = System.nanoTime();

                float maxTPS = 20;
                float rawTPS = maxTPS * (1e9f / (nanoTime - timestamp));

                TPS = MathHelper.clamp(rawTPS, 0, maxTPS);
                timestamp = nanoTime;
            }
            default -> {}
        }
    }
    public boolean nullCheck() {return mc.player == null || mc.world == null;}

    private String getServer() {
        if (nullCheck() || mc.getNetworkHandler() == null || mc.getNetworkHandler().getServerInfo() == null || mc.getNetworkHandler().getBrand() == null) return "Vanilla";
        String serverIp = mc.getNetworkHandler().getServerInfo().address.toLowerCase();
        String brand = mc.getNetworkHandler().getBrand().toLowerCase();

        if (brand.contains("botfilter")) return "FunTime";
        else if (brand.contains("spooky") || serverIp.contains("spookytime")) return "SpookyTime";
        else if (brand.contains("holyworld") || brand.contains("vk.com/idwok")) return "HolyWorld";
        else if (serverIp.contains("reallyworld")) return "ReallyWorld";
        return serverIp;
    }

    private int getAnarchyMode() {
        Scoreboard scoreboard = mc.world.getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        switch (server) {
            case "FunTime", "SpookyTime" -> {
                if (objective != null) {
                    var matcher = ANARCHY_RE.matcher(COLOR_CODE_RE.matcher(objective.getDisplayName().getString()).replaceAll(""));
                    if (matcher.find()) return Integer.parseInt(matcher.group(1));
                }
            }
            case "HolyWorld" -> {
                if (objective == null) return -1;
                for (ScoreboardEntry scoreboardEntry : scoreboard.getScoreboardEntries(objective)) {
                    String text = Team.decorateName(scoreboard.getScoreHolderTeam(scoreboardEntry.owner()), scoreboardEntry.name()).getString();
                    if (!text.isEmpty()) {
                        String string = StringUtils.substringBetween(text, "#", " -◆-");
                        if (string != null && !string.isEmpty()) return Integer.parseInt(string.replace(" 1.20", ""));
                    }
                }
            }
        }
        return -1;
    }

    public boolean isPvp() {
        return !pvpWatch.finished(500);
    }

    public boolean isInPvp() {
        return mc.inGameHud.getBossBarHud().bossBars.values().stream().map(c -> c.getName().getString().toLowerCase()).anyMatch(s -> s.contains("pvp") || s.contains("пвп") || s.contains("дуэль"));
    }

    public int getPvpTime() {
        for (net.minecraft.client.gui.hud.ClientBossBar bossBar : mc.inGameHud.getBossBarHud().bossBars.values()) {
            String name = bossBar.getName().getString().toLowerCase();
            if (!name.contains("pvp") && !name.contains("пвп")) continue;
            java.util.regex.Matcher matcher = MIN_SEC_RE.matcher(name);
            if (matcher.find()) {
                return Integer.parseInt(matcher.group(1)) * 60 + Integer.parseInt(matcher.group(2));
            }
            java.util.regex.Matcher matcher2 = NUMBER_RE.matcher(name);
            if (!matcher2.find()) continue;
            return Integer.parseInt(matcher2.group(1));
        }
        return -1;
    }

    private boolean inPvp() {
        return mc.inGameHud.getBossBarHud().bossBars.values().stream().map(c -> c.getName().getString().toLowerCase()).anyMatch(s -> s.contains("pvp") || s.contains("пвп"));
    }

    private boolean inPvpEnd() {
        return mc.inGameHud.getBossBarHud().bossBars.values().stream().map(c -> c.getName().getString().toLowerCase())
                .anyMatch(s -> (s.contains("pvp") || s.contains("пвп")) && (s.contains("0") || s.contains("1")));
    }

    public String getWorldType() {
        return mc.world.getRegistryKey().getValue().getPath();
    }

    public boolean isCopyTime() {return  server.equals("SpookyTime");}
    public boolean isFunTime() {return server.equals("FunTime");}
    public boolean isReallyWorld() {return server.equals("ReallyWorld");}
    public boolean isHolyWorld() {return server.equals("HolyWorld");}
    public boolean isVanilla() {return server.equals("Vanilla");}
}
