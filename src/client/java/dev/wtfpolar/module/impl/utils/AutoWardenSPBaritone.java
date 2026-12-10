package dev.wtfpolar.module.impl.utils;

import net.minecraft.util.math.BlockPos;
import dev.wtfpolar.utils.math.MathUtil;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

final class AutoWardenSPBaritone {
    private AutoWardenSPBaritone() {
    }

    static boolean isAvailable() {
        try {
            Class<?> api = Class.forName("baritone.api.BaritoneAPI");
            Object provider = api.getMethod("getProvider").invoke(null);
            Object primary = provider.getClass().getMethod("getPrimaryBaritone").invoke(provider);
            return primary != null;
        } catch (Throwable t) {
            return false;
        }
    }

    static void configure() {
        try {
            Object settings = settings();
            if (settings == null) return;
            setBool(settings, "allowBreak", false);
            setBool(settings, "allowPlace", false);
            setBool(settings, "allowParkour", true);
            setBool(settings, "allowParkourPlace", false);
            setBool(settings, "allowParkourAscend", true);
            setBool(settings, "allowInventory", false);
            setBool(settings, "allowSprint", true);
            setBool(settings, "chatControl", false);
            setBool(settings, "chatDebug", false);
            setBool(settings, "freeLook", false);
            setBool(settings, "smoothLook", true);
            setDouble(settings, "randomLooking", 0.35);
            setInt(settings, "smoothLookTicks", MathUtil.randomInt(9, 14));

            Field blocksToAvoid = settings.getClass().getField("blocksToAvoid");
            Object holder = blocksToAvoid.get(settings);
            Class<?> blocksClass = Class.forName("net.minecraft.block.Blocks");
            Object shrieker = blocksClass.getField("SCULK_SHRIEKER").get(null);
            Object sensor = blocksClass.getField("SCULK_SENSOR").get(null);
            Object calibrated = blocksClass.getField("CALIBRATED_SCULK_SENSOR").get(null);
            List<Object> list = new java.util.ArrayList<>(java.util.List.of(shrieker, sensor, calibrated));
            holder.getClass().getField("value").set(holder, list);
        } catch (Throwable ignored) {
        }
    }

    static boolean isPathing() {
        try {
            Object b = bar();
            if (b == null) return false;
            Object behavior = b.getClass().getMethod("getPathingBehavior").invoke(b);
            return (boolean) behavior.getClass().getMethod("isPathing").invoke(behavior);
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean isCustomGoalActive() {
        try {
            Object b = bar();
            if (b == null) return false;
            Object process = b.getClass().getMethod("getCustomGoalProcess").invoke(b);
            return (boolean) process.getClass().getMethod("isActive").invoke(process);
        } catch (Throwable t) {
            return false;
        }
    }

    static void cancel() {
        try {
            Object b = bar();
            if (b == null) return;
            Object behavior = b.getClass().getMethod("getPathingBehavior").invoke(b);
            behavior.getClass().getMethod("cancelEverything").invoke(behavior);
        } catch (Throwable ignored) {
        }
    }

    static void goToBlock(BlockPos pos) {
        try {
            Object b = bar();
            if (b == null) return;
            Object process = b.getClass().getMethod("getCustomGoalProcess").invoke(b);
            Object goal = Class.forName("baritone.api.pathing.goals.GoalGetToBlock")
                    .getConstructor(BlockPos.class).newInstance(pos);
            process.getClass().getMethod("setGoalAndPath", Class.forName("baritone.api.pathing.goals.Goal"))
                    .invoke(process, goal);
        } catch (Throwable ignored) {
        }
    }

    static void goToXZ(int x, int z) {
        try {
            Object b = bar();
            if (b == null) return;
            Object process = b.getClass().getMethod("getCustomGoalProcess").invoke(b);
            Object goal = Class.forName("baritone.api.pathing.goals.GoalXZ")
                    .getConstructor(int.class, int.class).newInstance(x, z);
            process.getClass().getMethod("setGoalAndPath", Class.forName("baritone.api.pathing.goals.Goal"))
                    .invoke(process, goal);
        } catch (Throwable ignored) {
        }
    }

    static void runAway(BlockPos[] from, double distance) {
        try {
            Object b = bar();
            if (b == null) return;
            Object process = b.getClass().getMethod("getCustomGoalProcess").invoke(b);
            Object goal = Class.forName("baritone.api.pathing.goals.GoalRunAway")
                    .getConstructor(double.class, BlockPos[].class).newInstance(distance, from);
            process.getClass().getMethod("setGoalAndPath", Class.forName("baritone.api.pathing.goals.Goal"))
                    .invoke(process, goal);
        } catch (Throwable ignored) {
        }
    }

    private static Object bar() throws Exception {
        Class<?> api = Class.forName("baritone.api.BaritoneAPI");
        Object provider = api.getMethod("getProvider").invoke(null);
        return provider.getClass().getMethod("getPrimaryBaritone").invoke(provider);
    }

    private static Object settings() throws Exception {
        Class<?> api = Class.forName("baritone.api.BaritoneAPI");
        return api.getMethod("getSettings").invoke(null);
    }

    private static void setBool(Object settings, String name, boolean value) throws Exception {
        Field f = settings.getClass().getField(name);
        Object holder = f.get(settings);
        holder.getClass().getField("value").set(holder, value);
    }

    private static void setInt(Object settings, String name, int value) throws Exception {
        Field f = settings.getClass().getField(name);
        Object holder = f.get(settings);
        holder.getClass().getField("value").set(holder, value);
    }

    private static void setDouble(Object settings, String name, double value) throws Exception {
        Field f = settings.getClass().getField(name);
        Object holder = f.get(settings);
        holder.getClass().getField("value").set(holder, value);
    }
}
