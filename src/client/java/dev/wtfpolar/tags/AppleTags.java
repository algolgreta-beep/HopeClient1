package dev.wtfpolar.tags;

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
public class AppleTags extends Module {

    private static final Font GT = Fonts.gt_regular;
    private static final float FONT_SIZE = 7.5F;
    private static final float PADDING = 2.0F;

    public static AppleTags get() {
        try {
            return Instance.get(AppleTags.class);
        } catch (Throwable t) {
            return null;
        }
    }

        public static boolean hidesVanilla() {
        AppleTags t = get();
        return t != null && t.isEnabled();
    }

    private final MultiBooleanSetting tracked = new MultiBooleanSetting(this, "Отслеживаемые сущности",
            new BooleanSetting("Игроки", true),
            new BooleanSetting("Животные", false),
            new BooleanSetting("Мобы", false),
            new BooleanSetting("Предметы", false));

    {
        settings(tracked);
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (mc.world == null || mc.player == null) return;
        TagEffects.tick();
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
                    float[] feet = project(interpolated.x, interpolated.y - 0.25, interpolated.z);
                    if (feet != null) drawEffects(entity, feet, FONT_SIZE, PADDING, color);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private void drawNameTag(DrawContext ctx, Entity entity, float[] screenPos, float fontSize, float padding, int color) {
        Text name = entity.getName();
        MutableText display = name.copy().setStyle(name.getStyle().withColor(16777215));
        display.getSiblings().replaceAll(sibling -> sibling.copy().setStyle(sibling.getStyle().withColor(16777215)));
        Text text = (entity.getScoreboardTeam() != null
                ? entity.getScoreboardTeam().getPrefix().copy().append(display)
                : display).copy()
                .append(Text.literal(" " + (int) TagEffects.health((LivingEntity) entity))
                        .setStyle(Style.EMPTY.withColor(16711680)));
        float textWidth = width(text, fontSize);
        float textHeight = GT.getHeight(fontSize);
        float textX = screenPos[0] - textWidth / 2.0F;
        float textY = screenPos[1];
        float bgX = textX - padding;
        float bgWidth = textWidth + padding * 2.0F;
        Draw.rect(bgX, textY, bgWidth, textHeight, color, 0.0F);
        drawText(text, textX, textY, fontSize);
        drawArmor(ctx, entity, bgWidth, bgX, textY, color, textHeight);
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
            NameTagItemRenderer.draw(ctx, stack.copy(), x, y, textHeight, 1.0F);
            x += textHeight + spacing;
        }
    }

    private void drawEffects(Entity entity, float[] screenPos, float fontSize, float padding, int color) {
        if (!(entity instanceof LivingEntity living)) return;
        List<StatusEffectInstance> effects = TagEffects.trackedEffects(living);
        float lineHeight = GT.getHeight(fontSize);
        float maxWidth = 0.0F;
        for (StatusEffectInstance effect : effects) {
            maxWidth = Math.max(maxWidth, GT.getWidth(effectLine(effect), fontSize));
        }
        float textX = screenPos[0] - maxWidth / 2.0F;
        float textY = screenPos[1] + padding;
        Draw.rect(textX - padding, textY, maxWidth + padding * 2.0F, effects.size() * lineHeight, color, 0.0F);
        float lineY = textY;
        for (StatusEffectInstance effect : effects) {
            String line = effectLine(effect);
            int c = (((StatusEffect) effect.getEffectType().value()).getColor() & 16777215) | (255 << 24);
            GT.draw(line, screenPos[0] - GT.getWidth(line, fontSize) / 2.0F, lineY, fontSize, c);
            lineY += lineHeight;
        }
    }

    private static String effectLine(StatusEffectInstance effect) {
        int seconds = effect.getDuration() / 20;
        String duration = effect.getDuration() > 1000000 ? " ∞"
                : " - " + (seconds / 60) + ":" + String.format("%02d", seconds % 60);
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
