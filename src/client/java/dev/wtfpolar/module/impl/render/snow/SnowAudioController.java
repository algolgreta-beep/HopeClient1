package dev.wtfpolar.module.impl.render.snow;

import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Identifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.SoundInstance.AttenuationType;

public final class SnowAudioController implements AutoCloseable {
    private static final Identifier snowStepSound = Identifier.of("appleclient", "snow.step");
    private ClientWorld world;
    private SoundManager soundManager;
    private SnowWindSound snowWindSound;
    private int windRetryTicks;
    private long lastStepGameTime = Long.MIN_VALUE;

    public void tick(MinecraftClient client, boolean enabled) {
        if (enabled && client.player != null && client.world != null) {
            if (this.world != client.world || this.soundManager != client.getSoundManager()) {
                this.close();
                this.world = client.world;
                this.soundManager = client.getSoundManager();
            }

            float var3 = client.player.isSubmergedInWater() ? 0.05F : (this.world.isSkyVisible(client.player.getBlockPos()) ? 1.0F : 0.22F);
            if (this.snowWindSound != null) {
                this.snowWindSound.setExposure(var3);
            }

            if (!client.isPaused()) {
                if (this.snowWindSound != null && !this.snowWindSound.isDone() && this.soundManager.isPlaying(this.snowWindSound)) {
                    this.windRetryTicks = 0;
                } else {
                    int var10000 = this.windRetryTicks;
                    this.windRetryTicks = this.windRetryTicks + ~1 + 1;
                    if (var10000 > 0) {
                        return;
                    }

                    if (this.snowWindSound != null) {
                        this.soundManager.stop(this.snowWindSound);
                    }

                    this.snowWindSound = new SnowWindSound(var3);
                    this.soundManager.play(this.snowWindSound);
                    this.windRetryTicks = 20;
                }
            }
        } else {
            this.close();
        }
    }

    public boolean replaceStep(MinecraftClient client, BlockPos position, boolean landing) {
        ClientPlayerEntity var4 = client.player;
        if (var4 != null
            && client.world != null
            && !var4.isSpectator()
            && var4.isAlive()
            && !var4.isSilent()
            && !var4.hasVehicle()
            && !var4.getAbilities().flying
            && !var4.isGliding()
            && !var4.isTouchingWater()
            && !var4.isInLava()
            && client.world.isSkyVisible(var4.getBlockPos())
            && !client.world.getBlockState(position).getCollisionShape(client.world, position).isEmpty()) {
            if (this.world != client.world) {
                this.close();
                this.world = client.world;
                this.soundManager = client.getSoundManager();
            }

            long var5 = this.world.getTime();
            if (this.lastStepGameTime == var5) {
                return true;
            }

            this.lastStepGameTime = var5;
            float var7 = landing ? 0.65F : (var4.isSprinting() ? 0.5F : 0.38F);
            if (var4.isSneaking()) {
                var7 *= 0.55F;
            }

            float var8 = 0.94F + var4.getRandom().nextFloat() * 0.12F;
            client.getSoundManager()
                .play(
                    new PositionedSoundInstance(snowStepSound, SoundCategory.PLAYERS, var7, var8, SoundInstance.createRandom(), false, 0, AttenuationType.NONE, 0.0, 0.0, 0.0, true)
                );
            return true;
        } else {
            return false;
        }
    }

    @Override
    public void close() {
        if (this.snowWindSound != null) {
            this.snowWindSound.finish();
            if (this.soundManager != null) {
                this.soundManager.stop(this.snowWindSound);
            }
        }

        if (this.soundManager != null) {
            this.soundManager.stopSounds(snowStepSound, SoundCategory.PLAYERS);
        }

        this.snowWindSound = null;
        this.world = null;
        this.soundManager = null;
        this.windRetryTicks = 0;
        this.lastStepGameTime = Long.MIN_VALUE;
    }
}
