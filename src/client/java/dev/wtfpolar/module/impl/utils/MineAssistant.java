package dev.wtfpolar.module.impl.utils;

import java.util.List;
import java.util.Locale;

import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.network.packet.c2s.play.ChatCommandSignedC2SPacket;
import net.minecraft.util.math.Vec3d;

import dev.wtfpolar.Client;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ButtonSetting;
import dev.wtfpolar.module.api.settings.impl.StringSetting;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.impl.render.BlockEsp;
import dev.wtfpolar.utils.colors.ColorUtil;

@ModuleInfo(name = "Mine Assistant", desc = "Подсвечитвает Руды на /warp mine ", category = Category.PVE)
public class MineAssistant extends Module {

    private static final List<OreInfo> ORES = List.of(
            new OreInfo(Blocks.DIAMOND_ORE, 0x00FFFF, "Алмазная"),
            new OreInfo(Blocks.DEEPSLATE_DIAMOND_ORE, 0x00FFFF, "Алмазная"),
            new OreInfo(Blocks.REDSTONE_ORE, 0xFF0000, "Редстоуновая"),
            new OreInfo(Blocks.DEEPSLATE_REDSTONE_ORE, 0xFF0000, "Редстоуновая"),
            new OreInfo(Blocks.IRON_ORE, 0xD8D8D8, "Железная"),
            new OreInfo(Blocks.DEEPSLATE_IRON_ORE, 0xD8D8D8, "Железная"),
            new OreInfo(Blocks.LAPIS_ORE, 0x2222FF, "Лазуритовая"),
            new OreInfo(Blocks.DEEPSLATE_LAPIS_ORE, 0x2222FF, "Лазуритовая"),
            new OreInfo(Blocks.GOLD_ORE, 0xFFFF00, "Золотая"),
            new OreInfo(Blocks.DEEPSLATE_GOLD_ORE, 0xFFFF00, "Золотая"),
            new OreInfo(Blocks.ANCIENT_DEBRIS, 0x663300, "Древние"),
            new OreInfo(Blocks.COAL_ORE, 0x696969, "Угольная"),
            new OreInfo(Blocks.DEEPSLATE_COAL_ORE, 0x696969, "Угольная"));

    private final MultiBooleanSetting ores = new MultiBooleanSetting(this, "Подсвечиваемые руды",
            new BooleanSetting("Алмазная", true),
            new BooleanSetting("Редстоуновая", false),
            new BooleanSetting("Железная", false),
            new BooleanSetting("Лазуритовая", false),
            new BooleanSetting("Золотая", true),
            new BooleanSetting("Древние", true),
            new BooleanSetting("Угольная", false));
    private final ButtonSetting rememberMine = new ButtonSetting(this, "Запомнить шахту здесь", this::rememberCurrentMine);
    private final StringSetting savedMine = new StringSetting(this, "Координаты шахты", "")
            .setVisible(() -> false);
    private int appliedMask = -1;
    private int syncTicks;
    private boolean atWarpMine;
    private long warpRequestedAt;
    private Vec3d warpOrigin;

    public MineAssistant() {
        for (BooleanSetting setting : this.ores.getValues()) {
            setting.onAction(this::applyOres);
        }
    }

    @Override
    public void onEnable() {
        super.onEnable();
        appliedMask = -1;
        atWarpMine = isAtWarpMine();
        this.applyOres();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world == null || mc.player == null) {
            if (atWarpMine) {
                atWarpMine = false;
                appliedMask = -1;
                applyOres();
            }
            return;
        }
        if (warpRequestedAt != 0) {
            long elapsed = System.currentTimeMillis() - warpRequestedAt;
            if (elapsed > 10000) {
                warpRequestedAt = 0;
            } else if (elapsed > 250 && elapsed < 3000 && warpOrigin != null
                    && mc.player.getEntityPos().squaredDistanceTo(warpOrigin) > 64.0) {
                rememberCurrentMine();
                warpRequestedAt = 0;
            }
        }
        boolean mineNearby = isAtWarpMine();
        if (mineNearby != atWarpMine) {
            atWarpMine = mineNearby;
            appliedMask = -1;
            applyOres();
        }
        if (++syncTicks % 20 != 0 || !atWarpMine) {
            return;
        }
        BlockEsp esp = BlockEsp.getInstance();
        if (esp != null && (appliedMask != selectedMask() || selectedMask() != 0 && (!esp.isEnabled() || missingSelectedOre(esp)))) {
            applyOres();
        }
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend() || !(event.getPacket() instanceof ChatCommandSignedC2SPacket packet)) {
            return;
        }
        String command = packet.command().trim().toLowerCase(Locale.ROOT);
        if (command.equals("warp mine")) {
            warpRequestedAt = System.currentTimeMillis();
            warpOrigin = mc.player == null ? null : mc.player.getEntityPos();
        } else if (command.startsWith("rtp") || command.equals("spawn")
                || command.startsWith("warp ") || command.startsWith("home")) {
            warpRequestedAt = 0;
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        appliedMask = -1;
        atWarpMine = false;
        BlockEsp esp = BlockEsp.getInstance();
        if (esp != null) {
            for (OreInfo info : ORES) {
                esp.removeBlock(info.block());
            }
        }
    }

    private void applyOres() {
        BlockEsp esp = BlockEsp.getInstance();
        if (esp == null) {
            return;
        }
        int mask = selectedMask();
        boolean any = false;
        boolean applied = true;
        boolean active = this.isEnabled() && atWarpMine;
        for (OreInfo info : ORES) {
            if (active && this.ores.getValue(info.setting())) {
                applied &= esp.addBlock(info.block(), ColorUtil.getColor((info.rgb() >> 16) & 0xFF, (info.rgb() >> 8) & 0xFF, info.rgb() & 0xFF, 140));
                any = true;
            } else {
                esp.removeBlock(info.block());
            }
        }
        if (!this.isEnabled()) {
            return;
        }
        if (any) {
            esp.setEnabled(true);
        } else if (esp.getTargetBlocks().isEmpty()) {
            esp.setEnabled(false);
        }
        appliedMask = applied ? mask : -1;
    }

    private boolean missingSelectedOre(BlockEsp esp) {
        var targets = esp.getTargetBlocks();
        for (OreInfo info : ORES) {
            if (ores.getValue(info.setting()) && !targets.contains(info.block())) {
                return true;
            }
        }
        return false;
    }

    private boolean isAtWarpMine() {
        if (mc.world == null || mc.player == null) {
            return false;
        }
        if (isNearSavedMine()) {
            return true;
        }
        return mc.world.getEntitiesByClass(ArmorStandEntity.class,
                mc.player.getBoundingBox().expand(64.0), ArmorStandEntity::hasCustomName)
                .stream().anyMatch(stand -> {
                    String name = stand.getName().getString().replace(" ", "").toLowerCase(Locale.ROOT);
                    double dx = stand.getX() - mc.player.getX();
                    double dz = stand.getZ() - mc.player.getZ();
                    return name.contains("автошахт") && dx * dx + dz * dz <= 48.0 * 48.0
                            && Math.abs(stand.getY() - mc.player.getY()) <= 32.0;
                });
    }

    private boolean isNearSavedMine() {
        String[] parts = savedMine.getValue().split("\\|", -1);
        if (parts.length != 5 || !parts[0].equals(serverKey())
                || !parts[1].equals(mc.world.getRegistryKey().getValue().toString())) {
            return false;
        }
        try {
            double dx = mc.player.getX() - Double.parseDouble(parts[2]);
            double dy = mc.player.getY() - Double.parseDouble(parts[3]);
            double dz = mc.player.getZ() - Double.parseDouble(parts[4]);
            return dx * dx + dz * dz <= 64.0 * 64.0 && Math.abs(dy) <= 48.0;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private void rememberCurrentMine() {
        if (mc.world == null || mc.player == null) {
            return;
        }
        savedMine.set(serverKey() + "|" + mc.world.getRegistryKey().getValue()
                + "|" + mc.player.getX() + "|" + mc.player.getY() + "|" + mc.player.getZ());
        atWarpMine = true;
        appliedMask = -1;
        applyOres();
        if (Client.get() != null && Client.get().configManager() != null) {
            Client.get().configManager().autoSave();
        }
    }

    private String serverKey() {
        return mc.getCurrentServerEntry() == null ? "singleplayer"
                : mc.getCurrentServerEntry().address.toLowerCase(Locale.ROOT);
    }

    private int selectedMask() {
        int mask = 0;
        int bit = 1;
        for (BooleanSetting setting : ores.getValues()) {
            if (setting.getValue()) {
                mask |= bit;
            }
            bit <<= 1;
        }
        return mask;
    }

    private record OreInfo(net.minecraft.block.Block block, int rgb, String setting) {
    }
}
