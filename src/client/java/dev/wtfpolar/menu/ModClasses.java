package dev.wtfpolar.menu;

final class ModClasses {
   private ModClasses() {
   }

   static Class<?> find(String name) {
      ClassLoader context = Thread.currentThread().getContextClassLoader();
      if (context != null) {
         try {
            return Class.forName(name, false, context);
         } catch (Throwable ignored) {
         }
      }
      try {
         return Class.forName(name, false, ModClasses.class.getClassLoader());
      } catch (Throwable ignored) {
      }
      try {
         return Class.forName(name);
      } catch (Throwable ignored) {
         return null;
      }
   }
}
