package dev.wtfpolar.gui;

import java.util.function.Consumer;
import java.util.function.Supplier;

public final class Model {
    private Model() {
    }

    public static final class Root {
        public Brand brand;
        public String search;
        public Category[] categories;
    }

    public static final class Brand {
        public String name;
        public String version;
        public String tag;
    }

    public static final class Category {
        public String id;
        public String name;
        public String icon;
        public String subtitle;
        public Module[] modules;
    }

    public static final class Module {
        public String name;

        public String icon;
        public String bind;
        public boolean enabled;
        public boolean dim;
        public String[] desc;
        public Setting[] settings;

        public transient Runnable toggle;

        public transient java.util.function.BooleanSupplier state;

        public transient java.util.function.IntConsumer bindSync;
    }

    public static final class Setting {
        public String kind;
        public String name;
        public String[] desc;
        public String[] options;
        public int index;
        public int[] selected;
        public float min;
        public float max;
        public float step;
        public float value;
        public boolean on;
        public String key;
        public int keyCode = -1;
        public String text;
        public int color;

        public transient Consumer<Setting> sync;

        public transient Supplier<Boolean> visible = () -> true;
    }
}