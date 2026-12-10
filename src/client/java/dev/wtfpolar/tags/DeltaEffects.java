package dev.wtfpolar.tags;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

import java.util.*;

public final class DeltaEffects {
    private DeltaEffects() {}
    private static Object level;

    public static void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) { trackers.clear(); potions.clear(); level = null; return; }
        if (level != mc.world) { trackers.clear(); potions.clear(); level = mc.world; }
        updatePotions();
    }

    public static float deltaHealth(LivingEntity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) {
            try {
                net.minecraft.scoreboard.Scoreboard sb = mc.world.getScoreboard();
                for (net.minecraft.scoreboard.ScoreboardObjective obj : sb.getObjectives()) {
                    net.minecraft.scoreboard.ReadableScoreboardScore score = sb.getScore(entity, obj);
                    if (score != null) return score.getScore();
                }
            } catch (Throwable ignored) {
            }
        }
        return entity.getHealth() + entity.getAbsorptionAmount();
    }

    private record Tracker(List<StatusEffectInstance> effects, int entityId, int age) {
    }

    private record PotionTrack(net.minecraft.entity.projectile.thrown.ThrownItemEntity entity,
                               List<StatusEffectInstance> effects, Vec3d lastPos) {
    }

    private static final List<Tracker> trackers = new ArrayList<>();
    private static final Map<Integer, PotionTrack> potions = new HashMap<>();

    public static void updatePotions() {
        MinecraftClient mc = MinecraftClient.getInstance();
        java.util.Set<Integer> alive = new java.util.HashSet<>();
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof net.minecraft.entity.projectile.thrown.ThrownItemEntity thrown)) continue;
            ItemStack stack = thrown.getStack();
            if (!stack.isOf(net.minecraft.item.Items.SPLASH_POTION)) continue;
            alive.add(e.getId());
            PotionTrack old = potions.get(e.getId());
            List<StatusEffectInstance> effects = old != null ? old.effects() : readEffects(stack);
            potions.put(e.getId(), new PotionTrack(thrown, effects, new Vec3d(e.getX(), e.getY(), e.getZ())));
        }
        Iterator<Map.Entry<Integer, PotionTrack>> it = potions.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, PotionTrack> en = it.next();
            if (alive.contains(en.getKey())) continue;
            it.remove();
            applySplash(en.getValue());
        }
    }

    private static List<StatusEffectInstance> readEffects(ItemStack stack) {
        List<StatusEffectInstance> out = new ArrayList<>();
        try {
            net.minecraft.component.type.PotionContentsComponent pc =
                    stack.get(net.minecraft.component.DataComponentTypes.POTION_CONTENTS);
            if (pc != null) pc.getEffects().forEach(out::add);
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static void applySplash(PotionTrack track) {
        if (track.effects().isEmpty()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        net.minecraft.util.math.Box area = new net.minecraft.util.math.Box(track.lastPos(), track.lastPos()).expand(4.0, 2.0, 4.0);
        for (LivingEntity living : mc.world.getEntitiesByClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            double distSq = living.squaredDistanceTo(track.lastPos());
            if (distSq >= 16.0) continue;
            double factor = 1.0 - Math.sqrt(distSq) / 4.0;
            List<StatusEffectInstance> applied = new ArrayList<>();
            for (StatusEffectInstance e : track.effects()) {
                if (e.getEffectType().value().isInstant()) continue;
                int dur = (int) (factor * e.getDuration() + 0.5);
                if (dur > 20) applied.add(new StatusEffectInstance(e.getEffectType(), dur, e.getAmplifier()));
            }
            if (!applied.isEmpty()) trackers.add(new Tracker(applied, living.getId(), living.age));
        }
    }

    public static List<StatusEffectInstance> trackedEffects(LivingEntity living) {
        List<Tracker> matching = new ArrayList<>();
        for (int i = trackers.size() - 1; i >= 0; i--) {
            Tracker t = trackers.get(i);
            if (t.entityId() != living.getId()) continue;
            if (living.age < t.age()) trackers.remove(i);
            else matching.add(t);
        }
        List<StatusEffectInstance> effects = new ArrayList<>();
        for (Tracker t : matching) {
            for (StatusEffectInstance e : t.effects()) {
                int remaining = e.getDuration() - Math.max(0, living.age - t.age());
                if (remaining <= 0) continue;
                StatusEffectInstance cur = e.getDuration() > 1_000_000 ? e
                        : new StatusEffectInstance(e.getEffectType(), remaining, e.getAmplifier());
                StatusEffectInstance existing = null;
                for (StatusEffectInstance x : effects) {
                    if (x.getEffectType().equals(e.getEffectType())) { existing = x; break; }
                }
                if (existing == null) effects.add(cur);
                else if (cur.getAmplifier() > existing.getAmplifier()
                        || (cur.getAmplifier() == existing.getAmplifier() && cur.getDuration() > existing.getDuration())) {
                    effects.remove(existing);
                    effects.add(cur);
                }
            }
        }
        if (effects.isEmpty()) effects = new ArrayList<>(living.getStatusEffects());
        return effects;
    }

}
