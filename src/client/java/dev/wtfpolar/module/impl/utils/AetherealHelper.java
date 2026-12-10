package dev.wtfpolar.module.impl.utils;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.Settings;
import baritone.api.process.IBaritoneProcess;
import baritone.api.event.events.TabCompleteEvent;
import baritone.api.event.listener.AbstractGameEventListener;
import baritone.api.utils.Rotation;
import baritone.api.utils.RotationUtils;
import baritone.api.utils.input.Input;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.events.orbit.EventPriority;
import dev.wtfpolar.manager.event_impl.EventLook;
import dev.wtfpolar.manager.event_impl.MotionEvent;
import dev.wtfpolar.manager.event_impl.EventMoveInput;
import dev.wtfpolar.manager.event_impl.EventRotation;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.manager.event_impl.EventPacket;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.utils.aethereal.AetherealHelpTranslator;
import dev.wtfpolar.utils.aethereal.AetherealItemHelper;
import dev.wtfpolar.utils.aethereal.AetherealMultipointHelper;
import dev.wtfpolar.utils.aethereal.AetherealRotationController;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import baritone.api.utils.RayTraceUtils;
import dev.wtfpolar.utils.aethereal.AetherealTargetHelper;
import dev.wtfpolar.utils.aethereal.GCDFixer;
import baritone.api.pathing.movement.IMovement;
import baritone.api.pathing.path.IPathExecutor;
import baritone.api.utils.BetterBlockPos;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PhantomEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.item.Items;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

@ModuleInfo(name = "BaritoneHelper", category = Category.OTHER, desc = "Улучшает Baritone", autoEnabled = true)
public final class AetherealHelper extends Module {
   public static AetherealHelper INSTANCE;

   private final BooleanSetting smoothRotation = new BooleanSetting(this, "Плавная ротация", true);
   private final BooleanSetting multiPoint = new BooleanSetting(this, "Мультипоинты", true);
   private final BooleanSetting humanAim = new BooleanSetting(this, "Человечный аим", true);
   private final BooleanSetting firstPersonRotation = new BooleanSetting(this, "Ротация от 1 лица", false);
   private final BooleanSetting antiCheat = new BooleanSetting(this, "Совместимость с АЧ", true);
   private final BooleanSetting pathWeave = new BooleanSetting(this, "Виляние при беге", false);
   private final BooleanSetting avoidMobs = new BooleanSetting(this, "Обход мобов", true);
   private final BooleanSetting avoidPits = new BooleanSetting(this, "Обход ям", true);
   private final BooleanSetting russianNames = new BooleanSetting(this, "Русские названия", true);
   private final BooleanSetting humanJumps = new BooleanSetting(this, "Прыжки на прямой", true);

   private long lastMobRepathTime = 0L;

   private float cameraYaw;
   private float cameraPitch;
   private float prevCameraYaw;
   private float prevCameraPitch;
   private boolean wasCameraDetached;

   private float silentYaw;
   private float silentPitch;
   private boolean hasSilentRotation;

   private float renderHeadYaw = Float.NaN;
   private float prevRenderHeadYaw = Float.NaN;
   private float renderBodyYaw = Float.NaN;
   private float prevRenderBodyYaw = Float.NaN;
   private float renderPitch = Float.NaN;
   private float prevRenderPitch = Float.NaN;

   private Rotation currentTickRotation;
   private int lastRotationTick = -1;
   private int easingOutTicks = 0;
   private static final int MAX_EASING_OUT_TICKS = 8;

   private static boolean listenerRegistered = false;
   private static boolean inLogger = false;

   private static final Consumer<Text> wrappedLogger = text -> {
      if (inLogger || false) return;
      inLogger = true;
      try {
         if (INSTANCE.isRussianNamesEnabled() && text != null) {
            text = AetherealHelpTranslator.translateText(text);
         }
         if (mc != null && mc.inGameHud != null && mc.inGameHud.getChatHud() != null) {
            mc.inGameHud.getChatHud().addMessage(text);
         }
      } catch (Throwable ignored) {
      } finally {
         inLogger = false;
      }
   };

   public AetherealHelper() {
      INSTANCE = this;
      ensureListenerRegistered();
      hookAetherealLogger();
      applyAetherealSettings();
   }

   public static void ensureListenerRegistered() {
      if (listenerRegistered) return;
      try {
         IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
         if (baritone != null) {
            baritone.getGameEventHandler().registerEventListener(new AbstractGameEventListener() {
               @Override
               public void onPreTabComplete(TabCompleteEvent event) {
                  if (INSTANCE.isRussianNamesEnabled()) {
                     event.completions = AetherealItemHelper.processCompletions(event.prefix, event.completions);
                  }
               }

               @Override
               public void onPlayerRotationMove(baritone.api.event.events.RotationMoveEvent event) {
                  if (INSTANCE.isEnabled() && (isAetherealActive() || INSTANCE.easingOutTicks > 0 || AetherealRotationController.hasActiveRotation())) {
                     try {
                        Rotation rot = INSTANCE.updateTickRotation();
                        if (rot != null) {
                           event.setYaw(rot.getYaw());
                           event.setPitch(rot.getPitch());
                        }
                     } catch (Throwable ignored) {
                     }
                  }
               }
            });
            listenerRegistered = true;
         }
      } catch (Throwable ignored) {
      }
   }

   public static void hookAetherealLogger() {
      try {
         Settings s = BaritoneAPI.getSettings();
         if (s != null && s.logger != null && s.logger.value != wrappedLogger) {
            s.logger.value = wrappedLogger;
         }
      } catch (Throwable ignored) {
      }
   }

   public static void hookBaritoneLogger() {
      hookAetherealLogger();
   }

   public static void stopAllBaritones() {
      try {
         for (IBaritone baritone : BaritoneAPI.getProvider().getAllBaritones()) {
            if (baritone == null) continue;
            if (baritone.getPathingBehavior() != null) {
               baritone.getPathingBehavior().cancelEverything();
               baritone.getPathingBehavior().forceCancel();
            }
            if (baritone.getCustomGoalProcess() != null && baritone.getCustomGoalProcess().isActive()) {
               baritone.getCustomGoalProcess().onLostControl();
            }
            if (baritone.getMineProcess() != null && baritone.getMineProcess().isActive()) {
               baritone.getMineProcess().onLostControl();
            }
            if (baritone.getFollowProcess() != null && baritone.getFollowProcess().isActive()) {
               baritone.getFollowProcess().onLostControl();
            }
            if (baritone.getBuilderProcess() != null && baritone.getBuilderProcess().isActive()) {
               baritone.getBuilderProcess().onLostControl();
            }
            if (baritone.getExploreProcess() != null && baritone.getExploreProcess().isActive()) {
               baritone.getExploreProcess().onLostControl();
            }
            if (baritone.getFarmProcess() != null && baritone.getFarmProcess().isActive()) {
               baritone.getFarmProcess().onLostControl();
            }
            if (baritone.getGetToBlockProcess() != null && baritone.getGetToBlockProcess().isActive()) {
               baritone.getGetToBlockProcess().onLostControl();
            }
            if (baritone.getElytraProcess() != null && baritone.getElytraProcess().isActive()) {
               baritone.getElytraProcess().onLostControl();
            }
            if (baritone.getInputOverrideHandler() != null) {
               baritone.getInputOverrideHandler().clearAllKeys();
            }
         }
      } catch (Throwable ignored) {
      }
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (event.isReceive()) {
         var packet = event.getPacket();
         if (packet instanceof GameJoinS2CPacket || packet instanceof DisconnectS2CPacket || packet instanceof PlayerRespawnS2CPacket) {
            mc.execute(() -> {
               stopAllBaritones();
               this.easingOutTicks = 0;
               this.hasSilentRotation = false;
               this.currentTickRotation = null;
               this.lastRotationTick = -1;
               AetherealRotationController.reset();
            });
         }
      }
   }

   public boolean isRussianNamesEnabled() {
      return isEnabled() && russianNames.getValue();
   }

   public static boolean isAetherealActive() {
      if (false) {
         return false;
      }
      try {
         if (false) {
            return true;
         }
         IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
         if (baritone == null) return false;
         return (baritone.getPathingControlManager() != null && baritone.getPathingControlManager().mostRecentInControl().map(IBaritoneProcess::isActive).orElse(false))
            || (baritone.getPathingBehavior() != null && (baritone.getPathingBehavior().isPathing() || baritone.getPathingBehavior().hasPath()))
            || baritone.getMineProcess().isActive()
            || baritone.getCustomGoalProcess().isActive()
            || baritone.getFollowProcess().isActive()
            || baritone.getBuilderProcess().isActive()
            || baritone.getExploreProcess().isActive()
            || baritone.getFarmProcess().isActive()
            || baritone.getGetToBlockProcess().isActive()
            || baritone.getElytraProcess().isActive();
      } catch (Throwable t) {
         return false;
      }
   }

   public static boolean isBaritoneActive() {
      return isAetherealActive();
   }

   public boolean shouldBlockPlayerInteraction() {
      return isEnabled() && isAetherealActive();
   }

   @EventHandler(priority = EventPriority.LOWEST)
   public void onMoveInput(EventMoveInput event) {
      if (mc.player == null) return;
      if (isEnabled() && isAetherealActive()) {
         try {
            IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
            if (baritone != null && baritone.getInputOverrideHandler() != null) {
               var handler = baritone.getInputOverrideHandler();
               boolean f = handler.isInputForcedDown(Input.MOVE_FORWARD);
               boolean b = handler.isInputForcedDown(Input.MOVE_BACK);
               boolean l = handler.isInputForcedDown(Input.MOVE_LEFT);
               boolean r = handler.isInputForcedDown(Input.MOVE_RIGHT);
               boolean j = handler.isInputForcedDown(Input.JUMP);
               boolean s = handler.isInputForcedDown(Input.SNEAK);
               boolean sp = handler.isInputForcedDown(Input.SPRINT);

               if (!sp && baritone.getPathingBehavior() != null && baritone.getPathingBehavior().isPathing()) {
                  baritone.api.event.events.SprintStateEvent sEvent = new baritone.api.event.events.SprintStateEvent();
                  baritone.getGameEventHandler().onPlayerSprintState(sEvent);
                  if (sEvent.getState() != null) {
                     sp = sEvent.getState();
                  }
               }

               if (s) {
                  sp = false;
               }

               if (sp && AetherealRotationController.hasActiveRotation()) {
                  float targetYaw = AetherealRotationController.getCurrentYaw();
                  float deltaYaw = Math.abs(MathHelper.wrapDegrees(targetYaw - mc.player.getYaw()));
                  if (deltaYaw > 30.0F) {
                     sp = false;
                  }
               }

               if (avoidMobs.getValue() && mc.world != null && (baritone.getPathingBehavior() == null || !baritone.getPathingBehavior().isPathing())) {
                  Entity nearestThreat = null;
                  double nearestDist = Double.MAX_VALUE;
                  for (Entity e : mc.world.getOtherEntities(mc.player, mc.player.getBoundingBox().expand(5.0D))) {
                     if (isDangerousMob(e) && mc.player.canSee(e)) {
                        double d = mc.player.distanceTo(e);
                        if (d < nearestDist) {
                           nearestDist = d;
                           nearestThreat = e;
                        }
                     }
                  }

                  if (nearestThreat != null && nearestDist < 4.2D) {
                     sp = false;

                     double tdx = mc.player.getX() - nearestThreat.getX();
                     double tdz = mc.player.getZ() - nearestThreat.getZ();
                     float yawRad = (float) Math.toRadians(mc.player.getYaw());
                     float relX = (float) (tdx * Math.cos(yawRad) + tdz * Math.sin(yawRad));
                     float relZ = (float) (-tdx * Math.sin(yawRad) + tdz * Math.cos(yawRad));

                     if (relZ < 0 && nearestDist < 3.2D) {
                        if (relX > 0) {
                           l = true;
                           r = false;
                        } else {
                           r = true;
                           l = false;
                        }
                     }

                     if (nearestDist < 2.4D) {
                        f = false;
                        b = true;
                     }
                  }
               }



               if (avoidPits.getValue() && mc.player.isOnGround() && mc.world != null && (baritone.getPathingBehavior() == null || !baritone.getPathingBehavior().isPathing())) {
                  float curF = (f ? 1.0F : 0.0F) - (b ? 1.0F : 0.0F);
                  float curS = (l ? 1.0F : 0.0F) - (r ? 1.0F : 0.0F);
                  if (curF != 0.0F || curS != 0.0F) {
                     float moveYaw = mc.player.getYaw() + (float) Math.toDegrees(Math.atan2(-curS, curF));
                     double rad = Math.toRadians(moveYaw);
                     double stepDist = sp ? 0.72D : 0.52D;
                     double targetX = mc.player.getX() - Math.sin(rad) * stepDist;
                     double targetZ = mc.player.getZ() + Math.cos(rad) * stepDist;
                     int footY = (int) Math.floor(mc.player.getY());

                     BlockPos groundAhead = new BlockPos((int) Math.floor(targetX), footY - 1, (int) Math.floor(targetZ));
                     boolean isPlannedPathStep = false;
                     if (baritone.getPathingBehavior() != null && baritone.getPathingBehavior().isPathing()) {
                        IPathExecutor exec = baritone.getPathingBehavior().getCurrent();
                        if (exec != null && exec.getPath() != null) {
                           int curIdx = exec.getPosition();
                           var movements = exec.getPath().movements();
                           if (movements != null && curIdx >= 0 && curIdx < movements.size()) {
                              BetterBlockPos dest = movements.get(curIdx).getDest();
                              if (dest.x == groundAhead.getX() && dest.z == groundAhead.getZ()) {
                                 isPlannedPathStep = true;
                              }
                           }
                        }
                     }

                     if (!isPlannedPathStep && isHazardOrPit(groundAhead, footY)) {
                        sp = false;
                        j = false;
                        s = true;
                        f = false;
                     }
                  }
               }


               float forward = (f ? 1.0F : 0.0F) - (b ? 1.0F : 0.0F);
               float strafe = (l ? 1.0F : 0.0F) - (r ? 1.0F : 0.0F);
               event.setForward(forward);
               event.setStrafe(strafe);
               event.setJumping(j);

               if (hasSilentRotation() || isCameraDetached()) {
                  dev.wtfpolar.utils.aethereal.MovingUtil.fixMovement(event, this.silentYaw, mc.player.getYaw());
               }

               event.setInput(new net.minecraft.util.PlayerInput(
                  event.getForward() > 0.0F,
                  event.getForward() < 0.0F,
                  event.getStrafe() > 0.0F,
                  event.getStrafe() < 0.0F,
                  j,
                  s,
                  sp && event.getForward() > 0.8F
               ));
               return;
            }
         } catch (Throwable ignored) {
         }
         event.setForward(0.0F);
         event.setStrafe(0.0F);
         event.setJumping(false);
      }
   }

   private final java.util.Random spaceRng = new java.util.Random();
   private int spaceHold;
   private int spaceCooldown;
   private int spaceStreak;
   private int spaceStreakLimit;
   private boolean spaceWasGround = true;

   @EventHandler
   public void onHumanJump(EventUpdate e) {
      if (mc.player == null || mc.world == null || !isEnabled() || !humanJumps.getValue()) return;
      try {
         IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
         if (baritone == null || baritone.getPathingBehavior() == null || !baritone.getPathingBehavior().isPathing()) {
            spaceStreak = 0;
            spaceHold = 0;
            return;
         }
         var handler = baritone.getInputOverrideHandler();
         boolean allowed = handler.isInputForcedDown(Input.MOVE_FORWARD)
               && !handler.isInputForcedDown(Input.MOVE_BACK)
               && !handler.isInputForcedDown(Input.SNEAK)
               && !handler.isInputForcedDown(Input.JUMP)
               && mc.player.isSprinting()
               && !mc.player.isTouchingWater() && !mc.player.isInLava()
               && mc.player.getHungerManager().getFoodLevel() > 6
               && AetherealRotationController.isStraightRun5Blocks()
               && mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0, 1.3, 0))
               && mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(mc.player.getVelocity().x * 4.0, 0.6, mc.player.getVelocity().z * 4.0));
         if (pressSpace(allowed)) handler.setInputForceState(Input.JUMP, true);
      } catch (Throwable ignored) {
      }
   }

   private boolean pressSpace(boolean allowed) {
      boolean ground = mc.player.isOnGround();
      if (!allowed) {
         spaceHold = 0;
         spaceStreak = 0;
         spaceWasGround = ground;
         return false;
      }
      if (spaceHold > 0) {
         spaceHold--;
         spaceWasGround = ground;
         return true;
      }
      if (ground && !spaceWasGround) {
         spaceCooldown = spaceRng.nextInt(100) < 70 ? spaceRng.nextInt(2) : 2 + spaceRng.nextInt(4);
      }
      spaceWasGround = ground;
      if (spaceCooldown > 0) {
         spaceCooldown--;
         return false;
      }
      if (!ground) return false;
      if (spaceStreakLimit <= 0) spaceStreakLimit = 2 + spaceRng.nextInt(9);
      if (spaceStreak >= spaceStreakLimit) {
         spaceStreak = 0;
         spaceStreakLimit = 0;
         spaceCooldown = 10 + spaceRng.nextInt(31);
         return false;
      }
      if (spaceRng.nextInt(100) < 12) {
         spaceCooldown = 1 + spaceRng.nextInt(3);
         return false;
      }
      spaceStreak++;
      int r = spaceRng.nextInt(100);
      spaceHold = r < 55 ? 0 : (r < 85 ? 1 : 2);
      return true;
   }

   private boolean isDangerousMob(Entity entity) {
      if (entity == null || !entity.isAlive() || entity == mc.player) return false;
      if (entity instanceof HostileEntity) return true;
      if (entity instanceof SlimeEntity) return true;
      if (entity instanceof PhantomEntity) return true;
      if (entity instanceof MobEntity mob) {
         return mob.getTarget() == mc.player;
      }
      return false;
   }

   private boolean isHazardOrPit(BlockPos groundAhead, int footY) {
      if (mc.world == null) return false;

      var state = mc.world.getBlockState(groundAhead);
      boolean hasSupport = !state.getCollisionShape(mc.world, groundAhead).isEmpty();

      if (!hasSupport) {
         BlockPos twoDown = groundAhead.down();
         var twoDownState = mc.world.getBlockState(twoDown);
         boolean twoDownSupport = !twoDownState.getCollisionShape(mc.world, twoDown).isEmpty();

         if (!twoDownSupport) {
            return true;
         }

         boolean n = !mc.world.getBlockState(groundAhead.north()).getCollisionShape(mc.world, groundAhead.north()).isEmpty();
         boolean s = !mc.world.getBlockState(groundAhead.south()).getCollisionShape(mc.world, groundAhead.south()).isEmpty();
         boolean e = !mc.world.getBlockState(groundAhead.east()).getCollisionShape(mc.world, groundAhead.east()).isEmpty();
         boolean w = !mc.world.getBlockState(groundAhead.west()).getCollisionShape(mc.world, groundAhead.west()).isEmpty();
         if (n && s && e && w) {
            return true;
         }

         if (twoDownState.isOf(Blocks.LAVA) 
            || twoDownState.isOf(Blocks.FIRE)
            || twoDownState.isOf(Blocks.SOUL_FIRE)
            || twoDownState.isOf(Blocks.CACTUS)) {
            return true;
         }
      }

      BlockPos feetAhead = groundAhead.up();
      var feetState = mc.world.getBlockState(feetAhead);
      if (feetState.isOf(Blocks.LAVA) 
         || feetState.isOf(Blocks.FIRE)
         || feetState.isOf(Blocks.SOUL_FIRE)
         || feetState.isOf(Blocks.CACTUS)) {
         return true;
      }

      return false;
   }

   @Override
   public void onEnable() {
      super.onEnable();
      applyAetherealSettings();
      ensureListenerRegistered();
      hookAetherealLogger();
   }

   public boolean hasSilentRotation() {
      return isEnabled() && (isAetherealActive() || this.easingOutTicks > 0) && !firstPersonRotation.getValue() && hasSilentRotation;
   }

   public float getSilentYaw() {
      return silentYaw;
   }

   public float getSilentPitch() {
      return silentPitch;
   }

   public Rotation updateTickRotation() {
      if (mc.player == null || mc.world == null || !isEnabled()) {
         this.easingOutTicks = 0;
         this.hasSilentRotation = false;
         this.currentTickRotation = null;
         this.lastRotationTick = -1;
         AetherealRotationController.reset();
         return null;
      }

      boolean active = isAetherealActive();
      if (!active) {
         if (AetherealRotationController.hasActiveRotation() && this.easingOutTicks == 0) {
            this.easingOutTicks = MAX_EASING_OUT_TICKS;
         }

         if (this.easingOutTicks > 0) {
            this.easingOutTicks--;
            Rotation returnTarget;
            if (wasCameraDetached) {
               returnTarget = new Rotation(this.cameraYaw, this.cameraPitch);
            } else {
               returnTarget = new Rotation(mc.player.getYaw(), mc.player.getPitch());
            }

            float diff = (float) Math.hypot(
               MathHelper.wrapDegrees(returnTarget.getYaw() - AetherealRotationController.getCurrentYaw()),
               returnTarget.getPitch() - AetherealRotationController.getCurrentPitch()
            );

            if (diff < 1.0F || this.easingOutTicks <= 0) {
               this.easingOutTicks = 0;
               this.hasSilentRotation = false;
               if (wasCameraDetached && mc.player != null) {
                  mc.player.setYaw(this.cameraYaw);
                  mc.player.setPitch(this.cameraPitch);
                  mc.player.lastYaw = this.cameraYaw;
                  mc.player.lastPitch = this.cameraPitch;
                  this.wasCameraDetached = false;
               }
               this.currentTickRotation = null;
               this.lastRotationTick = -1;
               AetherealRotationController.reset();
               return null;
            }

            currentTickRotation = AetherealRotationController.processTarget(returnTarget, false);
            if (firstPersonRotation.getValue()) {
               mc.player.setYaw(currentTickRotation.getYaw());
               mc.player.setPitch(currentTickRotation.getPitch());
               this.hasSilentRotation = false;
            } else {
               this.silentYaw = currentTickRotation.getYaw();
               this.silentPitch = currentTickRotation.getPitch();
               this.hasSilentRotation = true;
               updateRenderBodyYaw();
            }
            return currentTickRotation;
         }

         this.hasSilentRotation = false;
         this.currentTickRotation = null;
         this.lastRotationTick = -1;
         AetherealRotationController.reset();
         return null;
      }

      this.easingOutTicks = 0;
      int currentTick = mc.player.age;
      if (currentTick == lastRotationTick && currentTickRotation != null) {
         return currentTickRotation;
      }
      lastRotationTick = currentTick;

      Rotation targetRot = resolveTargetRotation();
      if (targetRot == null) {
         if (AetherealRotationController.hasActiveRotation()) {
            float curPitch = AetherealRotationController.getCurrentPitch();
            if (Math.abs(curPitch) > 1.0F) {
               float relaxedPitch = MathHelper.lerp(0.12F, curPitch, 0.0F);
               Rotation relaxed = new Rotation(AetherealRotationController.getCurrentYaw(), relaxedPitch);
               currentTickRotation = AetherealRotationController.processTarget(relaxed, false);
            } else {
               currentTickRotation = new Rotation(AetherealRotationController.getCurrentYaw(), curPitch);
            }
         } else {
            currentTickRotation = new Rotation(mc.player.getYaw(), mc.player.getPitch());
         }
      } else {
         if (smoothRotation.getValue()) {
            currentTickRotation = targetRot;
         } else {
            float snapYaw = mc.player.getYaw() + GCDFixer.getFixRotate(targetRot.getYaw() - mc.player.getYaw());
            float snapPitch = MathHelper.clamp(mc.player.getPitch() + GCDFixer.getFixRotate(targetRot.getPitch() - mc.player.getPitch()), -90.0F, 90.0F);
            currentTickRotation = new Rotation(snapYaw, snapPitch);
         }
      }

      if (firstPersonRotation.getValue()) {
         mc.player.setYaw(currentTickRotation.getYaw());
         mc.player.setPitch(currentTickRotation.getPitch());
         this.hasSilentRotation = false;
         this.renderHeadYaw = Float.NaN;
         this.renderBodyYaw = Float.NaN;
         this.renderPitch = Float.NaN;
      } else {
         this.silentYaw = currentTickRotation.getYaw();
         this.silentPitch = currentTickRotation.getPitch();
         this.hasSilentRotation = true;
         updateRenderBodyYaw();
      }

      try {
         IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
         if (baritone != null) {
            AetherealTargetHelper.setPacketRotation(baritone, currentTickRotation);
         }
      } catch (Throwable ignored) {
      }

      return currentTickRotation;
   }

   private void updateRenderBodyYaw() {
      if (mc.player == null) return;
      if (Float.isNaN(this.renderHeadYaw)) {
         this.renderHeadYaw = this.silentYaw;
         this.prevRenderHeadYaw = this.silentYaw;
         this.renderPitch = this.silentPitch;
         this.prevRenderPitch = this.silentPitch;
         this.renderBodyYaw = mc.player.bodyYaw;
         this.prevRenderBodyYaw = this.renderBodyYaw;
      } else {
         this.prevRenderHeadYaw = this.renderHeadYaw;
         this.renderHeadYaw = this.silentYaw;
         this.prevRenderPitch = this.renderPitch;
         this.renderPitch = this.silentPitch;
         this.prevRenderBodyYaw = this.renderBodyYaw;
      }

      double dx = mc.player.getX() - mc.player.lastX;
      double dz = mc.player.getZ() - mc.player.lastZ;
      float distSq = (float) (dx * dx + dz * dz);
      float targetBodyYaw = this.renderBodyYaw;

      if (distSq > 0.0025F) {
         float moveAngle = (float) MathHelper.atan2(dz, dx) * (180.0F / (float) Math.PI) - 90.0F;
         float diff = MathHelper.abs(MathHelper.wrapDegrees(this.renderHeadYaw - moveAngle));
         if (95.0F < diff && diff < 265.0F) {
            targetBodyYaw = moveAngle - 180.0F;
         } else {
            targetBodyYaw = moveAngle;
         }
      } else if (mc.player.input != null && (mc.player.input.getMovementInput().y != 0.0F || mc.player.input.getMovementInput().x != 0.0F)) {
         float moveAngle = (float) Math.toDegrees(dev.wtfpolar.utils.aethereal.MovingUtil.direction(this.renderHeadYaw, mc.player.input.getMovementInput().y, mc.player.input.getMovementInput().x));
         float diff = MathHelper.abs(MathHelper.wrapDegrees(this.renderHeadYaw - moveAngle));
         if (95.0F < diff && diff < 265.0F) {
            targetBodyYaw = moveAngle - 180.0F;
         } else {
            targetBodyYaw = moveAngle;
         }
      }

      float turnDelta = MathHelper.wrapDegrees(targetBodyYaw - this.renderBodyYaw);
      this.renderBodyYaw += turnDelta * 0.22F;

      float clampDiff = MathHelper.wrapDegrees(this.renderHeadYaw - this.renderBodyYaw);
      float maxNeckAngle = 65.0F;
      if (Math.abs(clampDiff) > maxNeckAngle) {
         this.renderBodyYaw += clampDiff - MathHelper.sign(clampDiff) * maxNeckAngle;
      }
      this.renderBodyYaw = MathHelper.wrapDegrees(this.renderBodyYaw);
   }

   public float getRenderHeadYaw(float tickDelta) {
      if (Float.isNaN(this.renderHeadYaw)) return this.silentYaw;
      return MathHelper.lerpAngleDegrees(tickDelta, this.prevRenderHeadYaw, this.renderHeadYaw);
   }

   public float getRenderBodyYaw(float tickDelta) {
      if (Float.isNaN(this.renderBodyYaw)) return this.silentYaw;
      return MathHelper.lerpAngleDegrees(tickDelta, this.prevRenderBodyYaw, this.renderBodyYaw);
   }

   public float getRenderPitch(float tickDelta) {
      if (Float.isNaN(this.renderPitch)) return this.silentPitch;
      return MathHelper.lerp(tickDelta, this.prevRenderPitch, this.renderPitch);
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onMotion(MotionEvent event) {
      if (mc.player == null || mc.world == null) return;
      if (isEnabled() && (isAetherealActive() || this.easingOutTicks > 0 || AetherealRotationController.hasActiveRotation())) {
         Rotation rot = updateTickRotation();
         if (rot != null) {
            event.setYaw(rot.getYaw());
            event.setPitch(rot.getPitch());
         }
      } else {
         this.easingOutTicks = 0;
         this.hasSilentRotation = false;
         this.currentTickRotation = null;
         this.lastRotationTick = -1;
         AetherealRotationController.reset();
      }
   }

   private boolean isDescendMovement(IBaritone baritone) {
      if (baritone == null || baritone.getPathingBehavior() == null) return false;
      IPathExecutor executor = baritone.getPathingBehavior().getCurrent();
      if (executor != null && executor.getPath() != null) {
         List<IMovement> movements = executor.getPath().movements();
         int curIdx = executor.getPosition();
         if (movements != null && curIdx >= 0 && curIdx < movements.size()) {
            IMovement movement = movements.get(curIdx);
            BetterBlockPos src = movement.getSrc();
            BetterBlockPos dest = movement.getDest();
            if (dest.y < src.y) {
               return true;
            }
         }
      }
      return mc.player != null && !mc.player.isOnGround() && mc.player.getVelocity().y < -0.08;
   }

   private Rotation resolveTargetRotation() {
      try {

         IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
         if (baritone != null) {
            Rotation baritoneTarget = AetherealTargetHelper.getTargetRotation(baritone);
            boolean isBreaking = (mc.interactionManager != null && mc.interactionManager.isBreakingBlock())
               || (baritone.getInputOverrideHandler() != null && baritone.getInputOverrideHandler().isInputForcedDown(Input.CLICK_LEFT));
            boolean isPlacing = (baritone.getInputOverrideHandler() != null && baritone.getInputOverrideHandler().isInputForcedDown(Input.CLICK_RIGHT));

            BlockPos miningBlock = null;
            if (miningBlock == null && baritone.getPlayerContext() != null && baritone.getPlayerContext().getSelectedBlock().isPresent()) {
               BlockPos sel = baritone.getPlayerContext().getSelectedBlock().get();
               if (mc.world != null && !mc.world.getBlockState(sel).isAir() && mc.player != null && mc.player.getEyePos().squaredDistanceTo(sel.toCenterPos()) <= 36.0) {
                  miningBlock = sel;
               }
            }

            boolean isMining = isBreaking || (miningBlock != null) || (baritone.getMineProcess().isActive() && miningBlock != null);

            if (isPlacing && baritoneTarget != null) {
               return AetherealRotationController.processTarget(baritoneTarget, true);
            }

            if (isMining) {
               if (miningBlock != null) {
                  if (multiPoint.getValue() && mc.world != null && !mc.world.getBlockState(miningBlock).isAir()) {
                     Optional<Rotation> multiRot = AetherealMultipointHelper.calculateBestBlockRotation(miningBlock);
                     if (multiRot.isPresent()) {
                        return AetherealRotationController.processTarget(multiRot.get(), true);
                     }
                  }
                  float baseYaw = AetherealRotationController.hasActiveRotation() ? AetherealRotationController.getCurrentYaw() : mc.player.getYaw();
                  float basePitch = AetherealRotationController.hasActiveRotation() ? AetherealRotationController.getCurrentPitch() : mc.player.getPitch();
                  Vec3d center = miningBlock.toCenterPos();
                  Rotation rawRot = RotationUtils.calcRotationFromVec3d(mc.player.getEyePos(), center, new Rotation(baseYaw, basePitch));
                  return AetherealRotationController.processTarget(rawRot, true);
               }

               if (baritoneTarget != null) {
                  return AetherealRotationController.processTarget(baritoneTarget, true);
               }
            }

            boolean pathing = baritone.getPathingBehavior() != null && (baritone.getPathingBehavior().isPathing() || baritone.getPathingBehavior().hasPath());
            if (pathing) {
               Rotation pathRot = calculatePathingRotation(baritone, baritoneTarget);
               if (pathRot != null) {
                  return AetherealRotationController.processTarget(pathRot, false);
               }
            }

            if (baritoneTarget != null) {
               float cleanPitch = MathHelper.clamp(baritoneTarget.getPitch(), -15.0F, 5.0F);
               return AetherealRotationController.processTarget(new Rotation(baritoneTarget.getYaw(), cleanPitch), false);
            }

            if (AetherealRotationController.hasActiveRotation()) {
               float curPitch = AetherealRotationController.getCurrentPitch();
               if (curPitch > 5.0F || curPitch < -15.0F) {
                  float liftedPitch = MathHelper.lerp(0.18F, curPitch, 0.0F);
                  Rotation liftedRot = new Rotation(AetherealRotationController.getCurrentYaw(), liftedPitch);
                  return AetherealRotationController.processTarget(liftedRot, false);
               }
            }
         }
      } catch (Throwable ignored) {
      }

      return null;
   }

   private Rotation calculatePathingRotation(IBaritone baritone, Rotation baritoneTarget) {
      Rotation safeTarget = baritoneTarget != null ? new Rotation(baritoneTarget.getYaw(), MathHelper.clamp(baritoneTarget.getPitch(), -20.0F, 5.0F)) : null;
      if (baritone == null || baritone.getPathingBehavior() == null) {
         return safeTarget;
      }
      IPathExecutor executor = baritone.getPathingBehavior().getCurrent();
      if (executor == null || executor.getPath() == null) {
         return safeTarget;
      }

      List<BetterBlockPos> positions = executor.getPath().positions();
      List<IMovement> movements = executor.getPath().movements();
      int curIdx = executor.getPosition();

      boolean isDescend = false;
      double moveDx = 0.0;
      double moveDz = 0.0;
      if (movements != null && curIdx >= 0 && curIdx < movements.size()) {
         IMovement movement = movements.get(curIdx);
         BetterBlockPos src = movement.getSrc();
         BetterBlockPos dest = movement.getDest();
         if (dest.y < src.y) {
            isDescend = true;
            moveDx = dest.x - src.x;
            moveDz = dest.z - src.z;
         }
      }

      if (!isDescend && mc.player != null && !mc.player.isOnGround() && mc.player.getVelocity().y < -0.08) {
         double vx = mc.player.getVelocity().x;
         double vz = mc.player.getVelocity().z;
         if (Math.hypot(vx, vz) > 0.05) {
            isDescend = true;
            moveDx = vx;
            moveDz = vz;
         }
      }

      if (positions != null && !positions.isEmpty() && mc.player != null && mc.world != null) {
         Vec3d eyePos = mc.player.getEyePos();
         int startIdx = Math.max(0, curIdx);
         if (startIdx >= positions.size() - 1) {
            return baritoneTarget != null ? new Rotation(baritoneTarget.getYaw(), MathHelper.clamp(baritoneTarget.getPitch(), -20.0F, 5.0F)) : null;
         }

         BetterBlockPos p0 = positions.get(startIdx);
         BetterBlockPos p1 = positions.get(startIdx + 1);
         int dirX = p1.x - p0.x;
         int dirY = p1.y - p0.y;
         int dirZ = p1.z - p0.z;

         int maxStraightIdx = startIdx + 1;
         int scanLimit = Math.min(positions.size() - 1, startIdx + 5);
         for (int i = startIdx + 2; i <= scanLimit; i++) {
            BetterBlockPos prev = positions.get(i - 1);
            BetterBlockPos curr = positions.get(i);
            if (curr.x - prev.x == dirX && curr.y - prev.y == dirY && curr.z - prev.z == dirZ) {
               maxStraightIdx = i;
            } else {
               break;
            }
         }

         Vec3d targetPoint = null;
         double lookAheadDist = 2.0D;
         double accumulatedDist = 0.0D;

         Vec3d prevPoint = new Vec3d(p0.x + 0.5, p0.y + mc.player.getEyeHeight(mc.player.getPose()), p0.z + 0.5);

         for (int i = startIdx + 1; i <= maxStraightIdx; i++) {
            BetterBlockPos currPos = positions.get(i);
            Vec3d currPoint = new Vec3d(currPos.x + 0.5, currPos.y + mc.player.getEyeHeight(mc.player.getPose()), currPos.z + 0.5);

            double segLen = Math.hypot(currPoint.x - prevPoint.x, currPoint.z - prevPoint.z);
            if (accumulatedDist + segLen >= lookAheadDist && segLen > 0.001) {
               double ratio = MathHelper.clamp((lookAheadDist - accumulatedDist) / segLen, 0.0, 1.0);
               targetPoint = prevPoint.lerp(currPoint, ratio);
               break;
            }

            accumulatedDist += segLen;
            prevPoint = currPoint;
            targetPoint = currPoint;
         }

         if (targetPoint != null) {
            float baseYaw = AetherealRotationController.hasActiveRotation() ? AetherealRotationController.getCurrentYaw() : mc.player.getYaw();
            float basePitch = AetherealRotationController.hasActiveRotation() ? AetherealRotationController.getCurrentPitch() : mc.player.getPitch();
            Rotation pathAheadRot = RotationUtils.calcRotationFromVec3d(eyePos, targetPoint, new Rotation(baseYaw, basePitch));

            if (isDescend) {
               float descendYaw = (moveDx != 0.0 || moveDz != 0.0) ? (float) Math.toDegrees(Math.atan2(-moveDx, moveDz)) : pathAheadRot.getYaw();
               float clampedPitch = MathHelper.clamp(pathAheadRot.getPitch(), 0.0F, 10.0F);
               return new Rotation(descendYaw, clampedPitch);
            }
            float levelPitch = MathHelper.clamp(pathAheadRot.getPitch(), -20.0F, 5.0F);
            return new Rotation(pathAheadRot.getYaw(), levelPitch);
         }
      }

      if (isDescend && (moveDx != 0.0 || moveDz != 0.0)) {
         float forwardYaw = (float) Math.toDegrees(Math.atan2(-moveDx, moveDz));
         return new Rotation(forwardYaw, 5.0F);
      }

      if (baritoneTarget != null) {
         float levelPitch = MathHelper.clamp(baritoneTarget.getPitch(), -20.0F, 5.0F);
         return new Rotation(baritoneTarget.getYaw(), levelPitch);
      }

      return safeTarget;
   }

   public boolean isCameraDetached() {
      boolean active = isEnabled()
         && (isBaritoneActive() || this.easingOutTicks > 0 || AetherealRotationController.hasActiveRotation())
         && !firstPersonRotation.getValue()
         && mc != null
         && mc.options != null
         && mc.options.getPerspective().isFirstPerson();

      if (active && !wasCameraDetached && mc.player != null) {
         this.cameraYaw = mc.player.getYaw();
         this.cameraPitch = mc.player.getPitch();
         this.prevCameraYaw = this.cameraYaw;
         this.prevCameraPitch = this.cameraPitch;
         this.wasCameraDetached = true;
      } else if (!active && wasCameraDetached) {
         if (mc.player != null) {
            mc.player.setYaw(this.cameraYaw);
            mc.player.setPitch(this.cameraPitch);
            mc.player.lastYaw = this.cameraYaw;
            mc.player.lastPitch = this.cameraPitch;
         }
         this.wasCameraDetached = false;
         this.hasSilentRotation = false;
      }
      return active;
   }

   public float getCameraYaw(float tickDelta) {
      return MathHelper.lerp(tickDelta, this.prevCameraYaw, this.cameraYaw);
   }

   public float getCameraPitch(float tickDelta) {
      return MathHelper.lerp(tickDelta, this.prevCameraPitch, this.cameraPitch);
   }

   public float getCameraYaw() {
      return this.cameraYaw;
   }

   public float getCameraPitch() {
      return this.cameraPitch;
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onLook(EventLook event) {
      if (isCameraDetached()) {
         float dy = (float) (event.getYaw() * 0.15D);
         float dp = (float) (event.getPitch() * 0.15D);
         this.cameraYaw += dy;
         this.prevCameraYaw += dy;
         this.cameraPitch = MathHelper.clamp(this.cameraPitch + dp, -90.0F, 90.0F);
         this.prevCameraPitch = MathHelper.clamp(this.prevCameraPitch + dp, -90.0F, 90.0F);
         event.cancel();
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onRotation(EventRotation event) {
      if (isCameraDetached()) {
         event.setYaw(this.cameraYaw);
         event.setPitch(this.cameraPitch);
      }
   }

   public boolean isSmoothRotationEnabled() {
      return isEnabled() && smoothRotation.getValue();
   }

   public boolean isMultiPointEnabled() {
      return isEnabled() && multiPoint.getValue();
   }

   public boolean isHumanAimEnabled() {
      return isEnabled() && humanAim.getValue();
   }

   public boolean isPathWeaveEnabled() {
      return isEnabled() && pathWeave.getValue();
   }

   @Override
   public void onDisable() {
      this.easingOutTicks = 0;
      this.currentTickRotation = null;
      this.lastRotationTick = -1;
      this.renderHeadYaw = Float.NaN;
      this.prevRenderHeadYaw = Float.NaN;
      this.renderBodyYaw = Float.NaN;
      this.prevRenderBodyYaw = Float.NaN;
      this.renderPitch = Float.NaN;
      this.prevRenderPitch = Float.NaN;
      AetherealRotationController.reset();
      if (wasCameraDetached && mc.player != null) {
         mc.player.setYaw(this.cameraYaw);
         mc.player.setPitch(this.cameraPitch);
         mc.player.lastYaw = this.cameraYaw;
         mc.player.lastPitch = this.cameraPitch;
         this.wasCameraDetached = false;
      }
      this.hasSilentRotation = false;
      try {
         IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
         if (baritone != null && baritone.getPathingBehavior() != null) {
            baritone.getPathingBehavior().cancelEverything();
         }
      } catch (Throwable ignored) {
      }
      try {
         Settings s = BaritoneAPI.getSettings();
         if (s != null) {
            s.freeLook.value = false;
            s.blockFreeLook.value = false;
         }
      } catch (Throwable ignored) {
      }
      super.onDisable();
   }

   public boolean isAvoidMobsEnabled() {
      return isEnabled() && avoidMobs.getValue();
   }

   public boolean isAvoidPitsEnabled() {
      return isEnabled() && avoidPits.getValue();
   }

   public boolean isFirstPersonRotationEnabled() {
      return isEnabled() && firstPersonRotation.getValue();
   }

   public void applyAetherealSettings() {
      try {
         Settings s = BaritoneAPI.getSettings();
         if (s != null) {
            boolean ac = antiCheat.getValue();
            s.allowBreak.value = true;
            s.allowPlace.value = true;
            s.freeLook.value = true;
            s.blockFreeLook.value = false;
            s.antiCheatCompatibility.value = ac;
            s.smoothLook.value = false;
            s.sprintAscends.value = false;
            s.overshootTraverse.value = true;
            s.allowParkour.value = true;
            s.allowParkourAscend.value = true;
            s.allowParkourPlace.value = true;
            s.sprintInWater.value = false;
            s.elytraFreeLook.value = false;
            s.randomLooking.value = 0.0D;
            s.randomLooking113.value = 0.0D;
            s.mineScanDroppedItems.value = false;
            s.allowInventory.value = true;

            if (s.acceptableThrowawayItems.value == null || !s.acceptableThrowawayItems.value.contains(Items.COBBLED_DEEPSLATE)) {
               s.acceptableThrowawayItems.value = new ArrayList<>(List.of(
                  Items.COBBLESTONE, Items.COBBLED_DEEPSLATE, Items.DEEPSLATE,
                  Items.DIRT, Items.STONE, Items.NETHERRACK, Items.TUFF,
                  Items.ANDESITE, Items.DIORITE, Items.GRANITE
               ));
            }

            boolean mobs = avoidMobs.getValue();
            s.avoidance.value = mobs;
            s.mobAvoidanceCoefficient.value = mobs ? 15.0D : 1.5D;
            s.mobAvoidanceRadius.value = mobs ? 7 : 4;
            s.mobSpawnerAvoidanceCoefficient.value = mobs ? 5.0D : 2.0D;
            s.mobSpawnerAvoidanceRadius.value = mobs ? 14 : 8;

            s.maxFallHeightNoWater.value = 3;
            s.maxFallHeightBucket.value = 20;
            s.allowWaterBucketFall.value = true;
            s.allowDownward.value = true;
            s.allowDiagonalDescend.value = true;
            s.allowOvershootDiagonalDescend.value = true;
            s.assumeSafeWalk.value = false;
            s.strictLiquidCheck.value = true;
            s.repackOnAnyBlockChange.value = false;
            s.movementTimeoutTicks.value = 300;
            s.pauseMiningForFallingBlocks.value = true;
         }
      } catch (Throwable ignored) {
      }
   }

   public void applyBaritoneSettings() {
      applyAetherealSettings();
   }

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.player == null) return;
      this.prevCameraYaw = this.cameraYaw;
      this.prevCameraPitch = this.cameraPitch;
      ensureListenerRegistered();
      hookAetherealLogger();
      applyAetherealSettings();
      isCameraDetached();
   }
}
