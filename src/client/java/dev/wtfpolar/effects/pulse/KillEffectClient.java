package dev.wtfpolar.effects.pulse;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.text.Text;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EntityPose;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.render.entity.EntityRenderManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class KillEffectClient implements ClientModInitializer {
   private static final Logger LOGGER = LoggerFactory.getLogger("killeffect_java");
   private static final long TARGET_TIMEOUT = TimeUnit.SECONDS.toNanos(5L);
   private static final int MAX_ACTIVE_EFFECTS = 16;
   private static final int MAX_TRACKED_TARGETS = 64;
   private static KillEffectClient instance;
   private static volatile List<ParticleEffect> renderEffects = List.of();
   private final Deque<ParticleEffect> effects = new ArrayDeque<>();
   private final LinkedHashMap<LivingEntity, KillEffectClient.RecentHit> recentHits = new LinkedHashMap<>();
   private final IdentityHashMap<LivingEntity, Long> triggeredDeaths = new IdentityHashMap<>();
   EffectConfig config;
   private ClientWorld trackedLevel;

   public void onInitializeClient() {
      if (instance != null) return;
      this.config = EffectConfig.load();
      instance = this;
      this.config.enabled = false;
      LOGGER.info(
         "Kill Effect: enabled={}, mode={}, targets={}, requireNetherite={}",
         new Object[]{this.config.enabled, this.config.mode, this.config.targets, this.config.requireNetherite}
      );
      AttackEntityCallback.EVENT
         .register(
            (AttackEntityCallback)(player, level, hand, entity, hitResult) -> {
               if (this.config.enabled
                  && level instanceof ClientWorld clientLevel
                  && player == MinecraftClient.getInstance().player
                  && !player.isSpectator()
                  && entity instanceof LivingEntity target
                  && target != player
                  && target.isAlive()) {
                  this.rememberHit(clientLevel, target, "attack");
               }

               return ActionResult.PASS;
            }
         );
      if (!this.config.duelFeedServers.isEmpty()) {
         ClientReceiveMessageEvents.GAME.register(this::onDuelResult);
      }

      ClientTickEvents.END_CLIENT_TICK.register(this::tick);
      GameCompat.registerRender(context -> {
         List<ParticleEffect> visuals = renderEffects;
         if (!visuals.isEmpty()) {
            Vec3d camera = context.camera();
            if (camera != null) {
               long now = System.nanoTime();

               for (ParticleEffect effect : visuals) {
                  ShahedVisual shahed = effect.shahedVisual();
                  if (shahed != null) {
                     shahed.submit(context, camera, now);
                  }

                  EntityVisual snapshot = effect.entityVisual();
                  if (snapshot != null) {
                     snapshot.submit(context, camera, now);
                  }

                  EnergyVisual energy = effect.energyVisual();
                  if (energy != null) {
                     energy.submit(context, camera, now);
                  }

                  PrisonVisual prison = effect.prisonVisual();
                  if (prison != null) {
                     prison.submit(context, camera, now);
                  }

                  if (this.config.debug && effect.markFirstRender()) {
                     LOGGER.info("Kill Effect: effect reached the level render callback");
                  }
               }
            }
         }
      });
      GameCompat.initializeShahedGpu();
      GameCompat.registerShahedGpuRenderer(() -> renderEffects.stream().map(ParticleEffect::shahedVisual).filter(visual -> visual != null).toList());
      GameCompat.registerShahedGpuCleanup();
   }

   static KillEffectClient getOrCreate() {
      if (instance == null) new KillEffectClient().onInitializeClient();
      return instance;
   }
   void clearEffects() {
      if (this.trackedLevel != null) for (ParticleEffect effect : this.effects) effect.clear(this.trackedLevel);
      this.effects.clear(); renderEffects = List.of(); this.recentHits.clear(); this.triggeredDeaths.clear();
   }
   void preview(LivingEntity target) {
      MinecraftClient client = MinecraftClient.getInstance();
      this.setLevel(client.world);
      if (target != null && client.world != null) { this.addEffect(client, target, Site.of(target)); renderEffects = List.copyOf(this.effects); }
   }

   private void tick(MinecraftClient client) {
      if (GameCompat.consumeToggleKey()) {
         this.config.enabled = !this.config.enabled;
         if (!this.config.enabled) {
            if (this.trackedLevel != null) {
               for (ParticleEffect effect : this.effects) {
                  effect.clear(this.trackedLevel);
               }
            }

            this.effects.clear();
            renderEffects = List.of();
            this.recentHits.clear();
            this.triggeredDeaths.clear();
         }

         LOGGER.info("Kill Effect: {} by keybind", this.config.enabled ? "enabled" : "disabled");
      }

      this.setLevel(client.world);
      if (this.trackedLevel != null && client.player != null && this.config.enabled && !client.isPaused()) {
         long now = System.nanoTime();
         this.triggeredDeaths.values().removeIf(time -> now - time > TARGET_TIMEOUT);
         Iterator<Entry<LivingEntity, KillEffectClient.RecentHit>> pending = this.recentHits.entrySet().iterator();

         while (pending.hasNext()) {
            Entry<LivingEntity, KillEffectClient.RecentHit> entry = pending.next();
            LivingEntity target = entry.getKey();
            KillEffectClient.RecentHit hit = entry.getValue();
            KillEffectClient.Death death = hit.death();
            if (death == null && now - hit.time() > TARGET_TIMEOUT) {
               pending.remove();
               if (this.config.debug) {
                  LOGGER.info("Kill Effect: tracking expired for entity {} without a death signal (removed={})", target.getId(), target.isRemoved());
               }
            } else if (death != null || showsDeath(target)) {
               pending.remove();
               if (this.triggeredDeaths.put(target, now) == null) {
                  if (this.config.debug) {
                     LOGGER.info(
                        "Kill Effect: starting {} for entity {} ({})",
                        new Object[]{this.config.mode, target.getId(), death != null ? death.signal() : "client death state"}
                     );
                  }

                  this.addEffect(client, target, death != null ? death.site() : KillEffectClient.Site.of(target));
               }
            }
         }

         this.effects.removeIf(effectx -> effectx.tick(this.trackedLevel));
         renderEffects = this.effects.stream().filter(ParticleEffect::hasVisual).toList();
      }
   }

   private void setLevel(ClientWorld level) {
      if (this.trackedLevel != level) {
         if (this.trackedLevel != null) {
            for (ParticleEffect effect : this.effects) {
               effect.clear(this.trackedLevel);
            }
         }

         this.trackedLevel = level;
         this.recentHits.clear();
         this.triggeredDeaths.clear();
         this.effects.clear();
         renderEffects = List.of();
      }
   }

   private void rememberHit(ClientWorld level, LivingEntity target, String signal) {
      this.setLevel(level);
      if (!this.eligible(target)) {
         if (this.config.debug) {
            LOGGER.info("Kill Effect: entity {} ({}) excluded by target filters", target.getId(), target.getType());
         }
      } else if (!this.triggeredDeaths.containsKey(target) && !target.isRemoved()) {
         long now = System.nanoTime();
         KillEffectClient.RecentHit previous = this.recentHits.remove(target);
         this.recentHits.put(target, new KillEffectClient.RecentHit(now, KillEffectClient.Site.of(target), previous == null ? null : previous.death()));
         if (this.recentHits.size() > 64) {
            this.recentHits.pollFirstEntry();
         }

         if (this.config.debug) {
            LOGGER.info("Kill Effect: tracking entity {} ({}) from {}", new Object[]{target.getId(), target.getType(), signal});
         }
      }
   }

   public static void onDamageEvent(ClientWorld level, LivingEntity target, Entity attacker) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (instance != null
         && instance.config.enabled
         && level == client.world
         && client.player != null
         && target != client.player
         && !client.player.isSpectator()) {
         if (attacker == client.player) {
            instance.rememberHit(level, target, "server damage event");
         } else if (attacker != null && instance.trackedLevel == level) {
            KillEffectClient.RecentHit hit = instance.recentHits.get(target);
            if (hit != null && hit.death() == null) {
               instance.recentHits.remove(target);
               if (instance.config.debug) {
                  LOGGER.info("Kill Effect: stopped tracking entity {} after damage from another entity", target.getId());
               }
            }
         }
      }
   }

   public static void onDeathEvent(ClientWorld level, LivingEntity target) {
      recordDeath(level, target, "server death event");
   }

   public static void onEntityData(ClientWorld level, LivingEntity target) {
      if (showsDeath(target)) {
         recordDeath(level, target, "synced death state");
      }
   }

   private static boolean showsDeath(LivingEntity target) {
      return target.isDead() || target.deathTime > 0 || target.getPose() == EntityPose.DYING;
   }

   private static void recordDeath(ClientWorld level, LivingEntity target, String signal) {
      if (instance != null && instance.config.enabled && level == instance.trackedLevel) {
         long now = System.nanoTime();
         KillEffectClient.RecentHit hit = instance.recentHits.get(target);
         if (hit != null && hit.death() == null && now - hit.time() <= TARGET_TIMEOUT) {
            instance.recentHits
               .put(target, new KillEffectClient.RecentHit(hit.time(), hit.site(), new KillEffectClient.Death(signal, KillEffectClient.Site.of(target))));
         }
      }
   }

   private void onDuelResult(Text message, boolean overlay) {
      MinecraftClient client = MinecraftClient.getInstance();
      ServerInfo server = client.getCurrentServerEntry();
      if (this.config.enabled && client.player != null && !client.player.isSpectator() && this.trackedLevel == client.world && server != null) {
         EffectConfig.DuelOrder order = null;

         for (Entry<String, EffectConfig.DuelOrder> rule : this.config.duelFeedServers.entrySet()) {
            if (rule.getKey().strip().equalsIgnoreCase(server.address)) {
               order = rule.getValue();
               break;
            }
         }

         if (order != null) {
            String defeated = DuelFeed.defeatedPlayer(message.getString(), client.player.getNameForScoreboard(), order == EffectConfig.DuelOrder.WINNER_FIRST);
            if (defeated != null) {
               long now = System.nanoTime();

               for (Entry<LivingEntity, KillEffectClient.RecentHit> entry : this.recentHits.reversed().entrySet()) {
                  KillEffectClient.RecentHit hit = entry.getValue();
                  if (now - hit.time() > TARGET_TIMEOUT) {
                     break;
                  }

                  if (entry.getKey() instanceof PlayerEntity player && player.getNameForScoreboard().equalsIgnoreCase(defeated)) {
                     if (hit.death() == null) {
                        entry.setValue(new KillEffectClient.RecentHit(hit.time(), hit.site(), new KillEffectClient.Death("server duel result", hit.site())));
                     }

                     return;
                  }
               }

               if (this.config.debug) {
                  LOGGER.info("Kill Effect: duel result did not match a recent eligible hit");
               }
            }
         }
      }
   }

   private void addEffect(MinecraftClient client, LivingEntity target, KillEffectClient.Site site) {
      if (this.effects.size() >= 16) {
         this.effects.removeFirst().clear(this.trackedLevel);
      }

      Vec3d position = site.feet();
      boolean shahed = this.config.mode == EffectMode.SHAHED;
      boolean prison = this.config.mode == EffectMode.PRISON_REALM;
      Vec3d camera = !shahed && !prison ? position : GameCompat.camera(client);
      ShahedSurface surface = !shahed && !prison ? null : ShahedSurface.find(this.trackedLevel, target, position, site.onGround());
      double phase = shahed ? ThreadLocalRandom.current().nextFloat() * 10.0F : 0.0;
      ShahedGround ground = shahed ? ShahedGround.capture(this.trackedLevel, surface, phase / (Math.PI * 2)) : ShahedGround.EMPTY;
      double ambient = !shahed && !prison ? 1.0 : 0.65 + 0.35 * GameCompat.skyLight(this.trackedLevel, BlockPos.ofFloored(position)) / 15.0;
      EntityRenderManager dispatcher = client.getEntityRenderDispatcher();
      EntitySnapshot shahedModel = shahed ? EntityVisual.captureModel(dispatcher, target) : null;
      long startedAt = System.nanoTime();
      EntityVisual entity = shahed ? null : EntityVisual.capture(dispatcher, target, position, this.config.mode, startedAt);
      this.effects
         .addLast(new ParticleEffect(this.trackedLevel, target, position, camera, this.config, surface, ground, phase, ambient, entity, shahedModel, startedAt));
   }

   public static boolean hidesVanillaEntity(Entity entity) {
      if (!(entity instanceof LivingEntity)) {
         return false;
      }

      long now = System.nanoTime();

      for (ParticleEffect effect : renderEffects) {
         if (effect.hides(entity, now)) {
            return true;
         }
      }

      return false;
   }

   private boolean eligible(LivingEntity target) {
      if (!(target instanceof PlayerEntity)) {
         return !this.config.requireNetherite && target instanceof MobEntity
            ? this.config.targets.contains(target instanceof AnimalEntity ? EffectConfig.Target.ANIMALS : EffectConfig.Target.MOBS)
            : false;
      } else {
         return this.config.targets.contains(EffectConfig.Target.PLAYERS) && (!this.config.requireNetherite || wearsNetherite(target));
      }
   }

   private static boolean wearsNetherite(LivingEntity target) {
      return target.getEquippedStack(EquipmentSlot.HEAD).getItem() == Items.NETHERITE_HELMET
         || target.getEquippedStack(EquipmentSlot.CHEST).getItem() == Items.NETHERITE_CHESTPLATE
         || target.getEquippedStack(EquipmentSlot.LEGS).getItem() == Items.NETHERITE_LEGGINGS
         || target.getEquippedStack(EquipmentSlot.FEET).getItem() == Items.NETHERITE_BOOTS;
   }

   private record Death(String signal, KillEffectClient.Site site) {
   }

   private record RecentHit(long time, KillEffectClient.Site site, KillEffectClient.Death death) {
   }

   private record Site(Vec3d feet, boolean onGround) {
      static KillEffectClient.Site of(LivingEntity target) {
         return new KillEffectClient.Site(target.getEntityPos(), target.isOnGround());
      }
   }
}
