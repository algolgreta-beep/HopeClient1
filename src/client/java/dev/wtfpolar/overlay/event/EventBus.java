package dev.wtfpolar.overlay.event;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.stream.Collectors;

public class EventBus<T> implements EventDispatcher {
   private static final EventBus<Object> INSTANCE = new EventBus<>();
   private final Map<Field, Type> eventTypes = new ConcurrentHashMap<>();
   private final Map<Long, EventListener<T>> listenerFieldCache = new ConcurrentHashMap<>();
   private final Map<Type, Set<ListenerRegistration<T>>> registeredListeners = new ConcurrentHashMap<>();
   private final Map<Type, Set<ListenerRegistration<T>>> activeListeners = new ConcurrentHashMap<>();
   private boolean dispatching;
   private boolean rebuildPending;

   public boolean hasListeners(Class<?> value2) {
      Set<ListenerRegistration<T>> set = this.activeListeners.get(value2);
      return set != null && !set.isEmpty();
   }

   @Override
   public void subscribe(Object owner) {
      if (owner != null) {
         this.removeOwnerListeners(owner);
         Arrays.stream(owner.getClass().getDeclaredFields())
            .filter(field -> field.getType() == EventListener.class)
            .forEach(
               field2 -> {
                  EventListener<T> listener = this.readListenerField(owner, field2);
                  if (listener != null) {
                     this.registeredListeners
                        .computeIfAbsent(this.resolveEventType(field2), type -> new CopyOnWriteArraySet<>())
                        .add(
                           new ListenerRegistration<>(
                              owner,
                              listener,
                              field2.isAnnotationPresent(EventPriority.class) ? field2.getAnnotation(EventPriority.class).value() : 0
                           )
                        );
                  }
               }
            );
         this.scheduleListenerRebuild();
      }
   }

   @Override
   public void rebuildListeners() {
      this.activeListeners.clear();
      this.registeredListeners
         .forEach(
            (type, registrations) -> this.activeListeners
               .put(
                  type,
                  (Set)registrations.stream()
                     .sorted(Comparator.<ListenerRegistration<T>>comparingInt(reg -> reg.getPriority()).reversed())
                     .filter(reg -> reg.getListener() != null)
                     .collect(Collectors.toCollection(LinkedHashSet::new))
               )
         );
   }

   public static EventBus<Object> getInstance() {
      return INSTANCE;
   }

   private EventListener<T> readListenerField(Object object, Field field) {
      long identityHashCode2 = (long)System.identityHashCode(object) << 32 | field.hashCode() & 4294967295L;
      return this.listenerFieldCache.computeIfAbsent(identityHashCode2, it -> {
         boolean canAccess2 = field.canAccess(object);
         if (!canAccess2) {
            field.setAccessible(true);
         }

         try {
            if (field.get(object) instanceof EventListener<?> value2) {
               return (EventListener<T>)value2;
            }
         } catch (IllegalAccessException exception) {
            throw new RuntimeException("Error getting field value", exception);
         } finally {
            field.setAccessible(canAccess2);
         }

         return null;
      });
   }

   @Override
   public void unsubscribe(Object object) {
      if (object != null) {
         this.removeOwnerListeners(object);
         this.listenerFieldCache.keySet().removeIf(value2 -> value2 >>> 32 == System.identityHashCode(object));
         this.scheduleListenerRebuild();
      }
   }

   public void post(T t) {
      if (t != null) {
         Set<ListenerRegistration<T>> set = this.activeListeners.get(t.getClass());
         if (set != null && !set.isEmpty()) {
            this.dispatching = true;

            try {
               for (ListenerRegistration<T> listenerRegistration : set) {
                  listenerRegistration.getListener().onEvent(t);
               }
            } finally {
               this.dispatching = false;
               if (this.rebuildPending) {
                  this.rebuildPending = false;
                  this.rebuildListeners();
               }
            }
         }
      }
   }

   private void removeOwnerListeners(Object object) {
      this.registeredListeners.values().forEach(list -> list.removeIf(reg -> reg.getOwner() == object));
   }

   private void scheduleListenerRebuild() {
      if (this.dispatching) {
         this.rebuildPending = true;
      } else {
         this.rebuildListeners();
      }
   }

   private Type resolveEventType(Field field) {
      return this.eventTypes.computeIfAbsent(field, field2 -> ((ParameterizedType)field2.getGenericType()).getActualTypeArguments()[0]);
   }
}
