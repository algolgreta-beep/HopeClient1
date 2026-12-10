package dev.wtfpolar.module.api.settings;

import dev.wtfpolar.utils.animation.Animation;
import dev.wtfpolar.utils.animation.satoshi.EaseInOutQuad;
import dev.wtfpolar.utils.annotation.IMinecraft;
import lombok.Getter;
import dev.wtfpolar.module.api.Module;

import java.util.function.Supplier;

@Getter
public class Setting<Value> implements ISetting, IMinecraft {
    private Runnable onAction;
    private Runnable onSetVisible;
    private Value value;
    @Getter
    public final String name;
    private Supplier<Boolean> visible = () -> true;
    private Module parent;
    private final Animation animation = new Animation();
    private final dev.wtfpolar.utils.animation.satoshi.Animation animation1 = new EaseInOutQuad(300, 1);

    public Setting(String name, Value value) {
        this.name = name;
        this.value = value;
    }

    public Setting(Module parent, String name, Value value) {
        this.parent = parent;
        this.name = name;
        this.value = value;
        if (parent != null) {
            parent.getSettings().add(this);
        }
    }

    public Setting<Value> bind(Module owner) {
        if (owner == null || this.parent == owner) {
            return this;
        }
        this.parent = owner;
        if (!owner.getSettings().contains(this)) {
            owner.getSettings().add(this);
        }
        return this;
    }

    public Setting<?> set(Value value) {
        this.value = value;
        if (mc.world != null && mc.player != null && onAction != null) {
            onAction.run();
        }
        return this;
    }

    @Override
    public Setting<?> setVisible(Supplier<Boolean> value) {
        visible = value;
        if (mc.world != null && mc.player != null && onSetVisible != null) {
            onSetVisible.run();
        }
        return this;
    }

    public Setting<?> onAction(Runnable action) {
        this.onAction = action;
        return this;
    }

    public Setting<?> onSetVisible(Runnable action) {
        this.onSetVisible = action;
        return this;
    }
}