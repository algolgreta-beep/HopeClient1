package dev.wtfpolar.overlay.storage;

import dev.wtfpolar.friend.FriendUtils;

public final class FriendStore {
   private FriendStore() {
   }

   public static boolean isFriend2(String name) {
      return FriendUtils.isFriend(name);
   }
}
