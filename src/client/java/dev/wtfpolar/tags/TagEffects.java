package dev.wtfpolar.tags;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

import java.util.*;

public final class TagEffects {
    private TagEffects() {}
    private static Object level;
    private static long lastTick = Long.MIN_VALUE;

    public static void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) { clear(); return; }
        if (level != mc.world) { clear(); level = mc.world; }
        long now = mc.world.getTime();
        if (now == lastTick) return;
        lastTick = now;
        serverEffectOwners.entrySet().removeIf(entry -> {
            Entity entity = mc.world.getEntityById(entry.getKey());
            boolean stale = entity == null || !entity.isAlive() || !entity.getUuid().equals(entry.getValue());
            if (stale) serverEffects.remove(entry.getKey());
            return stale;
        });
        trackers.removeIf(t -> {
            Entity entity = mc.world.getEntityById(t.entityId());
            return !(entity instanceof LivingEntity living) || !living.isAlive() || !entity.getUuid().equals(t.uuid())
                    || t.effects().stream().noneMatch(effect -> remaining(effect, now - t.startedAt()) > 0);
        });
        updatePotions();
    }

    public static void clear() {
        trackers.clear(); potions.clear(); serverEffects.clear(); serverEffectOwners.clear(); level = null; lastTick = Long.MIN_VALUE;
    }

    public static void remove(int entityId) {
        trackers.removeIf(t -> t.entityId() == entityId);
        serverEffects.remove(entityId);
        serverEffectOwners.remove(entityId);
    }

    public static float health(LivingEntity entity) {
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

    private record Tracker(List<StatusEffectInstance> effects, int entityId, UUID uuid, long startedAt) {
    }

    private static final Map<Integer, Set<net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect>>> serverEffects = new HashMap<>();
    private static final Map<Integer, UUID> serverEffectOwners = new HashMap<>();

    public static void serverEffect(int entityId, net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> type,
                                    int duration, int amplifier) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        tick();
        Entity entity = mc.world.getEntityById(entityId);
        if (!(entity instanceof LivingEntity)) return;
        if (!entity.getUuid().equals(serverEffectOwners.put(entityId, entity.getUuid()))) serverEffects.remove(entityId);
        serverEffects.computeIfAbsent(entityId, id -> new HashSet<>()).add(type);
        for (int i = trackers.size() - 1; i >= 0; i--) {
            Tracker tracker = trackers.get(i);
            if (tracker.entityId() != entityId) continue;
            var effects = tracker.effects().stream().filter(effect -> !effect.getEffectType().equals(type)).toList();
            if (effects.isEmpty()) trackers.remove(i);
            else trackers.set(i, new Tracker(effects, entityId, tracker.uuid(), tracker.startedAt()));
        }
        if (duration > 0 || duration == -1)
            trackers.add(new Tracker(List.of(new StatusEffectInstance(type, duration, amplifier)), entityId, entity.getUuid(), mc.world.getTime()));
    }

    private static int remaining(StatusEffectInstance effect, long elapsed) {
        if (effect.isInfinite() || effect.getDuration() > 1_000_000) return Integer.MAX_VALUE;
        return (int)Math.max(0L, effect.getDuration() - Math.max(0L, elapsed));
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
                if (serverEffects.getOrDefault(living.getId(), Set.of()).contains(e.getEffectType())) continue;
                if (e.getEffectType().value().isInstant()) continue;
                int dur = (int) (factor * e.getDuration() + 0.5);
                if (dur > 20) applied.add(new StatusEffectInstance(e.getEffectType(), dur, e.getAmplifier()));
            }
            if (!applied.isEmpty()) trackers.add(new Tracker(applied, living.getId(), living.getUuid(), mc.world.getTime()));
        }
    }

    public static List<StatusEffectInstance> trackedEffects(LivingEntity living) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || !living.isAlive()) { remove(living.getId()); return List.of(); }
        long now = mc.world.getTime();
        List<Tracker> matching = new ArrayList<>();
        for (int i = trackers.size() - 1; i >= 0; i--) {
            Tracker t = trackers.get(i);
            if (t.entityId() != living.getId()) continue;
            if (!living.getUuid().equals(t.uuid())) trackers.remove(i);
            else matching.add(t);
        }
        List<StatusEffectInstance> effects = new ArrayList<>();
        for (Tracker t : matching) {
            for (StatusEffectInstance e : t.effects()) {
                int remaining = remaining(e, now - t.startedAt());
                if (remaining <= 0) continue;
                StatusEffectInstance cur = e.isInfinite() || e.getDuration() > 1_000_000 ? e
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
        var known = serverEffects.getOrDefault(living.getId(), Set.of());
        for (StatusEffectInstance effect : living.getStatusEffects()) {
            if (known.contains(effect.getEffectType())) continue;
            if (!effect.isInfinite() && effect.getDuration() <= 0) continue;
            if (effects.stream().noneMatch(existing -> existing.getEffectType().equals(effect.getEffectType()))) effects.add(effect);
        }
        return effects;
    }

}
