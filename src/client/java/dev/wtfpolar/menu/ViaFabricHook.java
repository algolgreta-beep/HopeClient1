package dev.wtfpolar.menu;

import net.minecraft.client.gui.screen.Screen;

final class ViaFabricHook {
   private static Boolean present;
   private static Object config;

   private ViaFabricHook() {
   }

   static boolean available() {
      if (present == null) {
         present = ModClasses.find("com.viaversion.fabric.mc12111.ViaFabric") != null;
      }
      return present;
   }

   private static Object config() {
      if (!available()) return null;
      if (config == null) {
         try {
            Class<?> type = ModClasses.find("com.viaversion.fabric.mc12111.ViaFabric");
            if (type == null) return null;
            config = type.getField("config").get(null);
         } catch (Throwable t) {
            return null;
         }
      }
      return config;
   }

   private static Object call(String name, Class<?>[] types, Object... args) {
      Object cfg = config();
      if (cfg == null) return null;
      try {
         return cfg.getClass().getMethod(name, types).invoke(cfg, args);
      } catch (Throwable t) {
         return null;
      }
   }

   private static Object protocol(String name, Class<?>[] types, Object... args) {
      try {
         Class<?> utils = ModClasses.find("com.viaversion.fabric.common.util.ProtocolUtils");
         if (utils == null) return null;
         return utils.getMethod(name, types).invoke(null, args);
      } catch (Throwable t) {
         return null;
      }
   }

   static String protocolName() {
      Object raw = call("getClientSideVersion", new Class<?>[0]);
      int id = raw instanceof Integer value ? value : 0;
      Object name = protocol("getProtocolName", new Class<?>[]{int.class}, id);
      return name == null ? String.valueOf(id) : String.valueOf(name);
   }

   static Integer parse(String text) {
      Object parsed = protocol("parseProtocolId", new Class<?>[]{String.class}, text);
      return parsed instanceof Integer id ? id : null;
   }

   static boolean clientSide() {
      return Boolean.TRUE.equals(call("isClientSideEnabled", new Class<?>[0]));
   }

   static boolean hideButton() {
      return Boolean.TRUE.equals(call("isHideButton", new Class<?>[0]));
   }

   static void setClientSide(boolean on) {
      call("setClientSideEnabled", new Class<?>[]{boolean.class}, on);
   }

   static void setHideButton(boolean on) {
      call("setHideButton", new Class<?>[]{boolean.class}, on);
   }

   static void setVersion(int id) {
      call("setClientSideVersion", new Class<?>[]{int.class}, id);
   }

   static void save() {
      call("save", new Class<?>[0]);
   }

   static Screen nativeScreen(Screen parent) {
      if (!available()) return null;
      try {
         Class<?> type = ModClasses.find("com.viaversion.fabric.mc12111.gui.ViaConfigScreen");
         Object screen = type.getConstructor(Screen.class).newInstance(parent);
         return screen instanceof Screen s ? s : null;
      } catch (Throwable t) {
         return null;
      }
   }

   static final class Version {
      final String name;
      final int id;
      final boolean supported;
      final boolean selected;

      Version(String name, int id, boolean supported, boolean selected) {
         this.name = name;
         this.id = id;
         this.supported = supported;
         this.selected = selected;
      }
   }

   static java.util.List<Version> versions() {
      java.util.List<Version> out = new java.util.ArrayList<>();
      Class<?> protocol = ModClasses.find("com.viaversion.viaversion.api.protocol.version.ProtocolVersion");
      if (protocol == null) return out;
      Class<?> utils = ModClasses.find("com.viaversion.fabric.common.util.ProtocolUtils");
      int current = currentVersion();
      try {
         java.lang.reflect.Method getName = protocol.getMethod("getName");
         java.lang.reflect.Method getId = protocol.getMethod("getVersion");
         java.lang.reflect.Method snapshot = protocol.getMethod("isSnapshot");
         java.lang.reflect.Method supported = utils == null ? null : utils.getMethod("isSupportedClientSide", protocol);
         for (Object entry : (Iterable<?>) protocol.getMethod("getProtocols").invoke(null)) {
            if (Boolean.TRUE.equals(snapshot.invoke(entry))) continue;
            boolean ok = supported == null || Boolean.TRUE.equals(supported.invoke(null, entry));
            int id = (Integer) getId.invoke(entry);
            out.add(new Version(String.valueOf(getName.invoke(entry)), id, ok, id == current));
         }
      } catch (Throwable ignored) {
      }
      out.sort((a, b) -> Integer.compare(b.id, a.id));
      return out;
   }

   static int currentVersion() {
      Object raw = call("getClientSideVersion", new Class<?>[0]);
      return raw instanceof Integer value ? value : 0;
   }

   static String connection() {
      Class<?> via = ModClasses.find("com.viaversion.viaversion.api.Via");
      if (via == null) return null;
      try {
         Object manager = via.getMethod("getManager").invoke(null);
         Object connections = manager.getClass().getMethod("getConnectionManager").invoke(manager);
         Object all = connections.getClass().getMethod("getConnections").invoke(connections);
         for (Object connection : (Iterable<?>) all) {
            Object info = connection.getClass().getMethod("getProtocolInfo").invoke(connection);
            if (info == null) continue;
            Object client = info.getClass().getMethod("protocolVersion").invoke(info);
            Object server = info.getClass().getMethod("serverProtocolVersion").invoke(info);
            if (client == null || server == null) continue;
            String clientName = String.valueOf(client.getClass().getMethod("getName").invoke(client));
            String serverName = String.valueOf(server.getClass().getMethod("getName").invoke(server));
            return clientName + " → " + serverName;
         }
      } catch (Throwable ignored) {
      }
      return null;
   }
}
