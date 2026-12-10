package dev.wtfpolar.alt;

import dev.wtfpolar.utils.animation.Animation;

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;

public class Account {

    public enum Type { OFFLINE }

    public String name;
    public Type type;
    public long created;
    public boolean favorite;

    public final transient Animation hoverAnim = new Animation();
    public final transient Animation selectAnim = new Animation();
    public final transient Animation presentAnim = new Animation();
    public final transient Animation favoriteAnim = new Animation();
    public transient float drawX = Float.NaN;
    public transient float drawY = Float.NaN;

    public Account(String name, Type type, long created) {
        this.name = name;
        this.type = type;
        this.created = created;
    }

    public Account(String name) {
        this(name, Type.OFFLINE, System.currentTimeMillis());
    }

    public UUID offlineUuid() {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    public String headUrl() {
        return "https://minotar.net/helm/" + name + "/64.png";
    }

    public String createdText() {
        return new SimpleDateFormat("HH:mm dd.MM.yy").format(new Date(created));
    }
}
