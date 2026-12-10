package dev.wtfpolar.module.impl.render;

import dev.wtfpolar.tags.TagEffects;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import net.minecraft.util.Identifier;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.DefaultSkinHelper;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.nametags.NameTagItemRenderer;
import dev.wtfpolar.utils.other.Instance;
import dev.wtfpolar.utils.other.Projection;
import dev.wtfpolar.utils.render.Draw;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

import java.util.List;
import java.util.Optional;

@ModuleInfo(
        name = "NameTags",
        desc = "Отображает информацию о сущностях над их головой",
        category = Category.RENDER
)
public class NameTag extends Module {

    private static final Font GT = Fonts.gt_regular;
    private static final float FONT_SIZE = 7.5F;
    private static final float PADDING = 2.0F;
    private record EffectRow(String text, float width, int color) {}
    private final java.util.Map<Entity, List<EffectRow>> effectRows = new java.util.IdentityHashMap<>();
    private final java.util.Map<Entity, Text> nameRows = new java.util.IdentityHashMap<>();
    private Object cachedWorld;
    private int cachedAge = -1;

    private List<EffectRow> effectsFor(Entity entity) {
        return effectRows.computeIfAbsent(entity, key -> {
            if (!(key instanceof LivingEntity living)) return List.of();
            List<EffectRow> rows = new java.util.ArrayList<>();
            for (StatusEffectInstance effect : TagEffects.trackedEffects(living)) {
                String line = effectLine(effect);
                rows.add(new EffectRow(line, GT.getWidth(line, FONT_SIZE),
                        effect.getEffectType().value().getColor() | 0xFF000000));
            }
            return rows;
        });
    }

    public static NameTag get() {
        try {
            return Instance.get(NameTag.class);
        } catch (Throwable t) {
            return null;
        }
    }

        public static boolean hidesVanilla() {
        NameTag t = get();
        return t != null && t.isEnabled();
    }

    public final BooleanSetting skinHead = new BooleanSetting(this, "Голова скина", true);
    public final BooleanSetting handItemNames = new BooleanSetting(this, "Названия предметов в руках", true);
    public final BooleanSetting potionEffects = new BooleanSetting(this, "Эффекты зелий", true);
    public final ModeSetting potionPosition = new ModeSetting(this, "Положение зелий", "Снизу", "Слева", "Справа")
            .setVisible(() -> potionEffects.getValue());
    private final MultiBooleanSetting tracked = new MultiBooleanSetting(this, "Отслеживаемые сущности",
            new BooleanSetting("Игроки", true),
            new BooleanSetting("Животные", false),
            new BooleanSetting("Мобы", false),
            new BooleanSetting("Предметы", false));

    {
        settings(tracked);
    }

    @EventHandler
    public void onEffectPacket(dev.wtfpolar.manager.event_impl.EventPacket event) {
        if (!event.isReceive() || !potionEffects.getValue()) return;
        var packet = event.getPacket();
        var world = mc.world;
        if (world == null) return;
        if (!(packet instanceof net.minecraft.network.packet.s2c.play.EntityStatusEffectS2CPacket)
                && !(packet instanceof net.minecraft.network.packet.s2c.play.RemoveEntityStatusEffectS2CPacket)
                && !(packet instanceof net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket)) return;
        mc.execute(() -> {
            if (!isEnabled() || mc.world != world) return;
            if (packet instanceof net.minecraft.network.packet.s2c.play.EntityStatusEffectS2CPacket effect) {
                TagEffects.serverEffect(effect.getEntityId(), effect.getEffectId(), effect.getDuration(), effect.getAmplifier());
            } else if (packet instanceof net.minecraft.network.packet.s2c.play.RemoveEntityStatusEffectS2CPacket removed) {
                TagEffects.serverEffect(removed.entityId(), removed.effect(), 0, 0);
            } else if (packet instanceof net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket status && status.getStatus() == 35) {
                Entity entity = status.getEntity(world);
                if (entity != null) TagEffects.remove(entity.getId());
            }
        });
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        TagEffects.clear();
        effectRows.clear(); nameRows.clear(); cachedWorld = null; cachedAge = -1;
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.world == null || mc.player == null) return;
        TagEffects.tick();
        if (cachedWorld != mc.world || cachedAge != mc.player.age) {
            cachedWorld = mc.world;
            cachedAge = mc.player.age;
            effectRows.clear();
            nameRows.clear();
        }
        DrawContext ctx = event.getDrawContext();
        float pt = event.getPartialTicks();

        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player) continue;
            String key;
            if (entity instanceof PlayerEntity) {
                key = "игроки";
            } else if (entity instanceof HostileEntity) {
                key = "мобы";
            } else if (entity instanceof AnimalEntity || entity instanceof ShulkerEntity || entity instanceof VillagerEntity) {
                key = "животные";
            } else {
                key = (entity instanceof ItemEntity || entity instanceof ArrowEntity) ? "предметы" : null;
            }
            if (key == null || !tracked.getValue(key)) continue;

            try {
                int color = (entity instanceof PlayerEntity && isFriend(entity.getName().getString()))
                        ? argb(0, 100, 0, 120) : argb(0, 0, 0, 80);
                Vec3d interpolated = new Vec3d(
                        entity.lastRenderX + (entity.getX() - entity.lastRenderX) * pt,
                        entity.lastRenderY + (entity.getY() - entity.lastRenderY) * pt,
                        entity.lastRenderZ + (entity.getZ() - entity.lastRenderZ) * pt);
                Vec3d entityPos = interpolated.add(0.0, entity.getHeight() + 0.25F, 0.0);
                float[] screenPos = project(entityPos.x, entityPos.y, entityPos.z);
                if (!onScreen(screenPos)) continue;

                if (entity instanceof ItemEntity || entity instanceof ArrowEntity) {
                    drawItem(entity, screenPos, FONT_SIZE, PADDING, color);
                } else {
                    drawNameTag(ctx, entity, screenPos, FONT_SIZE, PADDING, color);
                    List<EffectRow> rows = potionEffects.getValue() ? effectsFor(entity) : List.of();
                    if (rows.isEmpty()) continue;
                    float[] feet = project(interpolated.x, interpolated.y - 0.25, interpolated.z);
                    if (feet != null) {
                        float[] effectAnchor = feet;
                        if (!potionPosition.is("Снизу")) {
                            var box = entity.getBoundingBox();
                            float left = Float.POSITIVE_INFINITY, right = Float.NEGATIVE_INFINITY;
                            for (int corner = 0; corner < 8; corner++) {
                                float[] point = project((corner & 1) == 0 ? box.minX : box.maxX,
                                        (corner & 2) == 0 ? box.minY : box.maxY,
                                        (corner & 4) == 0 ? box.minZ : box.maxZ);
                                if (point != null) { left = Math.min(left, point[0]); right = Math.max(right, point[0]); }
                            }
                            if (Float.isFinite(left) && Float.isFinite(right))
                                effectAnchor = new float[] {potionPosition.is("Слева") ? left : right,
                                        (screenPos[1] + feet[1]) / 2};
                        }
                        drawEffects(rows, effectAnchor, FONT_SIZE, PADDING, color);
                    }
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private void drawNameTag(DrawContext ctx, Entity entity, float[] screenPos, float fontSize, float padding, int color) {
        Text text = nameRows.computeIfAbsent(entity, key -> createNameText((LivingEntity) key));
        float textWidth = width(text, fontSize);
        float textHeight = GT.getHeight(fontSize);
        float textX = screenPos[0] - textWidth / 2.0F;
        float textY = screenPos[1];
        Identifier skin = null;
        if (skinHead.getValue() && entity instanceof PlayerEntity player) {
            skin = player instanceof AbstractClientPlayerEntity clientPlayer
                    ? clientPlayer.getSkin().body().texturePath()
                    : DefaultSkinHelper.getSkinTextures(player.getUuid()).body().texturePath();
        }
        boolean apple = entity instanceof PlayerEntity player && Globals.logoAllowed(player.getUuid());
        float headSize = textHeight;
        float iconWidth = (skin != null ? headSize + padding : 0) + (apple ? headSize + padding : 0);
        float bgWidth = textWidth + iconWidth + padding * 2.0F;
        float bgX = screenPos[0] - bgWidth / 2;
        textX = bgX + padding;
        float iconX = textX;
        textX += iconWidth;
        Draw.rect(bgX, textY, bgWidth, textHeight, color, 0.0F);
        if (skin != null) {
            Draw.texture(skin, iconX, textY, headSize, headSize, 8F/64, 8F/64, 16F/64, 16F/64, 0xFFFFFFFF, 1, 0);
            Draw.texture(skin, iconX, textY, headSize, headSize, 40F/64, 8F/64, 48F/64, 16F/64, 0xFFFFFFFF, 1, 0);
            iconX += headSize + padding;
        }
        if (apple) Draw.texture(Identifier.of("client", "textures/menu/logo.png"), iconX, textY,
                headSize, headSize, 0, 0, 1, 1, 0xFFFFFFFF, 1, 0);
        drawText(text, textX, textY, fontSize);
        drawArmor(ctx, entity, bgWidth, bgX, textY, color, textHeight);
        if (handItemNames.getValue() && entity instanceof PlayerEntity player) {
            float armorTop = textY - textHeight - textHeight * 0.3F;
            drawHandNames(player, screenPos[0], armorTop - padding, fontSize, padding, color);
        }
    }

    private static Text createNameText(LivingEntity entity) {
        Text name = entity.getName();
        MutableText display = name.copy().setStyle(name.getStyle().withColor(16777215));
        display.getSiblings().replaceAll(sibling -> sibling.copy().setStyle(sibling.getStyle().withColor(16777215)));
        return (entity.getScoreboardTeam() != null
                ? entity.getScoreboardTeam().getPrefix().copy().append(display)
                : display).copy()
                .append(Text.literal(" " + (int) TagEffects.health((LivingEntity) entity))
                        .setStyle(Style.EMPTY.withColor(16711680)));
    }

    private void drawHandNames(PlayerEntity player, float centerX, float bottomY, float fontSize, float padding, int color) {
        List<Text> lines = new java.util.ArrayList<>(2);
        boolean mainIsRight = player.getMainArm() == net.minecraft.util.Arm.RIGHT;
        if (!player.getMainHandStack().isEmpty()) {
            lines.add(Text.literal(mainIsRight ? "Правая: " : "Левая: ")
                    .append(player.getMainHandStack().getName().copy()));
        }
        if (!player.getOffHandStack().isEmpty()) {
            lines.add(Text.literal(mainIsRight ? "Левая: " : "Правая: ")
                    .append(player.getOffHandStack().getName().copy()));
        }
        float lineHeight = GT.getHeight(fontSize);
        float rowY = bottomY - lines.size() * (lineHeight + padding);
        for (Text line : lines) {
            float lineWidth = width(line, fontSize);
            float x = centerX - lineWidth / 2;
            Draw.rect(x - padding, rowY, lineWidth + padding * 2, lineHeight, color, 0);
            drawText(line, x, rowY, fontSize);
            rowY += lineHeight + padding;
        }
    }

    private void drawArmor(DrawContext ctx, Entity entity, float nameTagWidth, float nameTagX, float nameTagY, int color, float textHeight) {
        if (!(entity instanceof PlayerEntity player)) return;
        float spacing = textHeight * 0.3F;
        ItemStack[] stacks = {player.getMainHandStack(), player.getEquippedStack(EquipmentSlot.HEAD),
                player.getEquippedStack(EquipmentSlot.CHEST), player.getEquippedStack(EquipmentSlot.LEGS),
                player.getEquippedStack(EquipmentSlot.FEET), player.getOffHandStack()};
        int count = 0;
        for (ItemStack s : stacks) if (!s.isEmpty()) count++;
        if (count == 0) return;
        float x = nameTagX + (nameTagWidth - (count * textHeight + (count - 1) * spacing)) / 2.0F;
        float y = nameTagY - textHeight - spacing;
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) continue;
            Draw.rect(x, y, textHeight, textHeight, color, 0.0F);
            NameTagItemRenderer.draw(ctx, stack, x, y, textHeight, 1.0F);
            x += textHeight + spacing;
        }
    }

    private void drawEffects(List<EffectRow> effects, float[] screenPos, float fontSize, float padding, int color) {
        float lineHeight = GT.getHeight(fontSize);
        float maxWidth = 0.0F;
        for (EffectRow effect : effects) {
            maxWidth = Math.max(maxWidth, effect.width());
        }
        float textX = screenPos[0] - maxWidth / 2.0F;
        float textY = screenPos[1] + padding;
        if (!potionPosition.is("Снизу")) {
            screenPos = new float[] {potionPosition.is("Слева") ? screenPos[0] - padding * 3 - maxWidth / 2
                    : screenPos[0] + padding * 3 + maxWidth / 2, screenPos[1]};
            textX = screenPos[0] - maxWidth / 2;
            textY = screenPos[1] - effects.size() * lineHeight / 2;
        }
        Draw.rect(textX - padding, textY, maxWidth + padding * 2.0F, effects.size() * lineHeight, color, 0.0F);
        float lineY = textY;
        for (EffectRow effect : effects) {
            GT.draw(effect.text(), screenPos[0] - effect.width() / 2.0F, lineY, fontSize, effect.color());
            lineY += lineHeight;
        }
    }

    private static String effectLine(StatusEffectInstance effect) {
        int seconds = effect.getDuration() / 20;
        String duration = effect.isInfinite() || effect.getDuration() > 1000000 ? " ∞"
                : " - " + (seconds / 60) + ":" + ((seconds % 60 < 10 ? "0" : "") + seconds % 60);
        return Text.translatable(((StatusEffect) effect.getEffectType().value()).getTranslationKey()).getString()
                + " " + roman(effect.getAmplifier()) + duration;
    }

    private void drawItem(Entity entity, float[] screenPos, float fontSize, float padding, int color) {
        MutableText text = entity instanceof ItemEntity ie ? ie.getStack().getName().copy() : entity.getName().copy();
        if (entity instanceof ItemEntity item && item.getStack().getCount() > 1) {
            text.append(Text.literal(" x" + item.getStack().getCount()));
        }
        float textWidth = width(text, fontSize);
        float textHeight = GT.getHeight(fontSize);
        float textX = screenPos[0] - textWidth / 2.0F;
        float textY = screenPos[1];
        Draw.rect(textX - padding, textY, textWidth + padding * 2.0F, textHeight, color, 0.0F);
        drawText(text, textX, textY, fontSize);
    }


        private static float width(Text text, float size) {
        return GT.getWidth(text.getString(), size);
    }

        private static void drawText(Text text, float x, float y, float size) {
        float curX = x;
        String root = text.getContent().visit((StringVisitable.Visitor<String>) Optional::of).orElse("");
        if (!root.isEmpty()) {
            int col = text.getStyle().getColor() != null ? text.getStyle().getColor().getRgb() : -1;
            col = (col & 0x00FFFFFF) | (255 << 24);
            GT.draw(root, curX, y, size, col);
            curX += GT.getWidth(root, size);
        }
        for (Text part : text.getSiblings()) {
            String str = part.getString();
            int col = part.getStyle().getColor() != null ? part.getStyle().getColor().getRgb() : -1;
            col = (col & 0x00FFFFFF) | (255 << 24);
            GT.draw(str, curX, y, size, col);
            curX += GT.getWidth(str, size);
        }
    }

        private float[] project(double x, double y, double z) {
        Vec3d p = Projection.projectPoint(new Vec3d(x, y, z));
        if (p == null) return null;
        double factor = 2.0 / Math.max(1.0, mc.getWindow().getScaleFactor());
        return new float[]{(float) (p.x * factor), (float) (p.y * factor)};
    }

    private boolean onScreen(float[] s) {
        return s != null && s[0] >= 0 && s[1] >= 0
                && s[0] <= mc.getWindow().getScaledWidth() && s[1] <= mc.getWindow().getScaledHeight();
    }

        private static String roman(int amplifier) {
        String[] s = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return (amplifier < 0 || amplifier >= s.length) ? String.valueOf(amplifier + 1) : s[amplifier];
    }

    private static int argb(int r, int g, int b, int a) {
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static boolean isFriend(String name) {
        try {
            return dev.wtfpolar.Client.get().friendManager().isFriend(name);
        } catch (Throwable t) {
            return false;
        }
    }
}
