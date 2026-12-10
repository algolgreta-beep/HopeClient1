package dev.wtfpolar.utils.other;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import java.util.*;

public final class NameTagEffects {
    private record Entry(UUID uuid, int age, List<StatusEffectInstance> effects) {}
    private record Potion(int[] colors, List<StatusEffectInstance> effects) {}
    private final Map<Integer, List<Entry>> tracked = new HashMap<>();
    private final Map<Integer, Integer> lastUse = new HashMap<>();

    private static StatusEffectInstance effect(RegistryEntry<StatusEffect> type, int ticks, int amplifier) {
        return new StatusEffectInstance(type, ticks, amplifier);
    }
    private static final List<Potion> POTIONS = List.of(
        new Potion(new int[]{16738740}, List.of(effect(StatusEffects.SLOWNESS, 200, 9), effect(StatusEffects.BLINDNESS, 100, 9))),
        new Potion(new int[]{16777215}, List.of(effect(StatusEffects.REGENERATION, 900, 1))),
        new Potion(new int[]{10040115}, List.of(effect(StatusEffects.STRENGTH, 600, 4), effect(StatusEffects.SLOWNESS, 600, 3))),
        new Potion(new int[]{65535}, List.of(effect(StatusEffects.RESISTANCE, 12000, 0), effect(StatusEffects.HEALTH_BOOST, 1200, 2))),
        new Potion(new int[]{3355443}, List.of(effect(StatusEffects.STRENGTH, 1200, 3))),
        new Potion(new int[]{3329330}, List.of(effect(StatusEffects.POISON, 1200, 1), effect(StatusEffects.WITHER, 1200, 1), effect(StatusEffects.SLOWNESS, 1800, 2))),
        new Potion(new int[]{255, 4737096}, List.of(effect(StatusEffects.WEAKNESS, 1800, 1), effect(StatusEffects.WITHER, 1800, 2), effect(StatusEffects.BLINDNESS, 200, 0)))
    );

    public void clear() { tracked.clear(); lastUse.clear(); }
    public void remove(int id) { tracked.remove(id); }

    public void tick(Iterable<? extends PlayerEntity> players) {
        Set<Integer> present = new HashSet<>();
        for (PlayerEntity player : players) {
            present.add(player.getId());
            if (!player.isAlive()) { remove(player.getId()); continue; }
            if (player.isUsingItem() && player.getItemUseTimeLeft() == 1
                    && !Objects.equals(lastUse.get(player.getId()), player.age)) {
                lastUse.put(player.getId(), player.age);
                if (player.getActiveItem().isOf(Items.MILK_BUCKET)) remove(player.getId());
                if (player.getActiveItem().isOf(Items.POTION)) {
                    var contents = player.getActiveItem().get(DataComponentTypes.POTION_CONTENTS);
                    if (contents != null) {
                        List<StatusEffectInstance> effects = new ArrayList<>();
                        contents.getEffects().forEach(e -> {
                            if (!e.getEffectType().value().isInstant()) effects.add(new StatusEffectInstance(e));
                        });
                        add(player, effects);
                    }
                }
            }
            List<Entry> entries = tracked.get(player.getId());
            if (entries != null) {
                entries.removeIf(e -> !e.uuid.equals(player.getUuid()) || player.age < e.age
                        || e.effects.stream().noneMatch(f -> remaining(f, player.age - e.age) > 0));
                if (entries.isEmpty()) tracked.remove(player.getId());
            }
        }
        tracked.keySet().retainAll(present);
        lastUse.keySet().retainAll(present);
    }

    private void add(PlayerEntity player, List<StatusEffectInstance> effects) {
        if (!effects.isEmpty()) tracked.computeIfAbsent(player.getId(), id -> new ArrayList<>())
                .add(new Entry(player.getUuid(), player.age, List.copyOf(effects)));
    }

    public void splash(BlockPos pos, int color, Iterable<? extends PlayerEntity> players) {
        for (Potion potion : POTIONS) {
            if (Arrays.stream(potion.colors).noneMatch(c -> c == (color & 0xFFFFFF))) continue;
            Vec3d splash = pos.toCenterPos();
            for (PlayerEntity player : players) {
                if (!player.isAlive()) continue;
                Box box = player.getBoundingBox();
                Vec3d nearest = new Vec3d(Math.clamp(splash.x, box.minX, box.maxX),
                        Math.clamp(splash.y, box.minY, box.maxY), Math.clamp(splash.z, box.minZ, box.maxZ));
                double factor = 1.0 - splash.distanceTo(nearest) / 4.0;
                if (factor <= 0) continue;
                List<StatusEffectInstance> effects = new ArrayList<>();
                for (StatusEffectInstance effect : potion.effects) {
                    int duration = (int) Math.floor(effect.getDuration() * factor + 0.5);
                    if (duration > 20) effects.add(new StatusEffectInstance(effect.getEffectType(), duration, effect.getAmplifier()));
                }
                add(player, effects);
            }
            return;
        }
    }

    private static int remaining(StatusEffectInstance effect, int elapsed) {
        return effect.isInfinite() || effect.getDuration() > 1_000_000 ? Integer.MAX_VALUE : effect.getDuration() - Math.max(0, elapsed);
    }

    public List<StatusEffectInstance> effects(LivingEntity living) {
        List<StatusEffectInstance> result = new ArrayList<>();
        for (Entry entry : tracked.getOrDefault(living.getId(), List.of())) {
            if (!entry.uuid.equals(living.getUuid()) || living.age < entry.age) continue;
            for (StatusEffectInstance effect : entry.effects) {
                int remaining = remaining(effect, living.age - entry.age);
                if (remaining <= 0) continue;
                StatusEffectInstance candidate = new StatusEffectInstance(effect.getEffectType(), remaining, effect.getAmplifier());
                StatusEffectInstance existing = result.stream().filter(e -> e.getEffectType().equals(candidate.getEffectType())).findFirst().orElse(null);
                if (existing == null) result.add(candidate);
                else if (candidate.getAmplifier() > existing.getAmplifier()
                        || candidate.getAmplifier() == existing.getAmplifier() && candidate.getDuration() > existing.getDuration()) {
                    result.remove(existing); result.add(candidate);
                }
            }
        }
        return result.isEmpty() ? new ArrayList<>(living.getStatusEffects()) : result;
    }
}
