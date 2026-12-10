package dev.wtfpolar.friend;

import net.minecraft.entity.Entity;
import dev.wtfpolar.Client;

public final class FriendUtils {
    private FriendUtils() {
    }

    public static boolean isFriend(Entity entity) {
        if (entity == null) {
            return false;
        }
        FriendManager manager = Client.get() == null ? null : Client.get().friendManager();
        return manager != null && manager.isFriend(entity.getName().getString());
    }

    public static boolean isFriend(String name) {
        FriendManager manager = Client.get() == null ? null : Client.get().friendManager();
        return manager != null && name != null && manager.isFriend(name);
    }
}