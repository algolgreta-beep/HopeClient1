package dev.wtfpolar.media;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.utils.math.ChatUtils;
import uk.co.caprica.vlcj.factory.MediaPlayerFactory;
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery;
import uk.co.caprica.vlcj.player.base.MediaPlayer;
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer;
import uk.co.caprica.vlcj.player.embedded.videosurface.CallbackVideoSurface;
import uk.co.caprica.vlcj.player.embedded.videosurface.VideoSurfaceAdapters;
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat;
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallback;
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallbackAdapter;
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat;

import java.nio.ByteBuffer;

public final class MediaScreen {
    private static final MediaScreen INSTANCE = new MediaScreen();
    private static final Identifier TEXTURE_ID = Identifier.of("white", "media_screen");
    private static final float SCREEN_WIDTH = 5.0f;
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Nightix-Media");

    private long frameCount = 0;

    private boolean active = false;

    private Vec3d center = Vec3d.ZERO;
    private float yaw;
    private float width = SCREEN_WIDTH;
    private float height = SCREEN_WIDTH * 9.0f / 16.0f;

    private MediaPlayerFactory factory;
    private EmbeddedMediaPlayer player;
    private ScreenRenderCallback renderAdapter;

    private volatile int[] framePixels;
    private volatile int frameW;
    private volatile int frameH;
    private volatile boolean dirty = false;
    private boolean sizePending = false;

    private NativeImageBackedTexture texture;
    private int texW;
    private int texH;

    private MediaScreen() {
    }

    public static MediaScreen get() {
        return INSTANCE;
    }

    public void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(this::render);
    }

    public boolean isActive() {
        return active;
    }

    public void place(String url) {
        stop(true);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        Vec3d eye = mc.player.getEyePos();
        double yawRad = Math.toRadians(mc.player.getYaw());
        double fx = -Math.sin(yawRad);
        double fz = Math.cos(yawRad);
        center = eye.add(fx * 4.5D, -0.6D, fz * 4.5D);
        yaw = mc.player.getYaw();
        width = SCREEN_WIDTH;
        height = SCREEN_WIDTH * 9.0f / 16.0f;
        active = true;
        ChatUtils.addChatMessage("§e[Экран] §7Ставлю экран (" + String.format("%.1f", width)
                + "×" + String.format("%.1f", height) + " блока)...");

        YtDlp.resolve(url, directUrl -> MinecraftClient.getInstance().execute(() -> {
            if (!active) {
                return;
            }
            play(directUrl);
        }), error -> {
            if (active) {
                active = false;
                ChatUtils.addChatMessage("§e[Экран] §c" + error);
            }
        });
    }

    private void play(String directUrl) {
        if (!ensurePlayer()) {
            active = false;
            ChatUtils.addChatMessage("§e[Экран] §cVLC не найден. Установи плеер с videolan.org и перезапусти игру.");
            return;
        }
        ChatUtils.addChatMessage("§e[Экран] §aЗапускаю видео!");
        boolean ok = false;
        try {
            ok = player.media().play(directUrl);
        } catch (Throwable t) {
            LOG.error("[Media] play() исключение", t);
        }
        LOG.info("[Media] media().play() -> {}", ok);
        if (!ok) {
            active = false;
            ChatUtils.addChatMessage("§e[Экран] §cVLC не смог открыть поток видео.");
        }
    }

    public void togglePause() {
        if (player != null && active) {
            player.controls().pause();
        }
    }

    public void setVolume(int volume) {
        if (player != null) {
            player.audio().setVolume(Math.max(0, Math.min(100, volume)));
        }
    }

    public void stop(boolean silent) {
        active = false;
        if (player != null) {
            try {
                player.controls().stop();
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
        if (factory != null) {
            try {
                factory.release();
            } catch (Exception ignored) {
            }
            factory = null;
        }
        renderAdapter = null;
        framePixels = null;
        frameW = 0;
        frameH = 0;
        dirty = false;
        sizePending = false;
        if (!silent) {
            ChatUtils.addChatMessage("§e[Экран] §7Экран убран.");
        }
    }

    private boolean ensurePlayer() {
        if (player != null) {
            return true;
        }
        try {
            if (!new NativeDiscovery().discover()) {
                return false;
            }
            factory = new MediaPlayerFactory("--no-video-title-show", "--quiet");
            player = factory.mediaPlayers().newEmbeddedMediaPlayer();
            renderAdapter = new ScreenRenderCallback();

            CallbackVideoSurface surface = new CallbackVideoSurface(new BufferFormatCallback() {
                @Override
                public BufferFormat getBufferFormat(int sourceWidth, int sourceHeight) {
                    LOG.info("[Media] Формат буфера от VLC: {}x{}", sourceWidth, sourceHeight);
                    synchronized (MediaScreen.this) {
                        if (renderAdapter != null) {
                            renderAdapter.setBuffer(new int[sourceWidth * sourceHeight]);
                        }
                        frameW = sourceWidth;
                        frameH = sourceHeight;
                        sizePending = true;
                    }
                    return new RV32BufferFormat(sourceWidth, sourceHeight);
                }

                @Override
                public void allocatedBuffers(ByteBuffer[] buffers) {
                }
            }, renderAdapter, true, VideoSurfaceAdapters.getVideoSurfaceAdapter());
            player.videoSurface().set(surface);
            return true;
        } catch (Throwable t) {
            ChatUtils.addChatMessage("§e[Экран] §cОшибка запуска плеера: " + t.getMessage());
            return false;
        }
    }

    private final class ScreenRenderCallback extends RenderCallbackAdapter {
        private ScreenRenderCallback() {
            super(new int[1]);
        }

        @Override
        protected void onDisplay(MediaPlayer mediaPlayer, int[] data) {
            frameCount++;
            if (frameCount == 1 || frameCount % 300 == 0) {
                LOG.info("[Media] Кадр #{} ({}x{})", frameCount, frameW, frameH);
            }
            framePixels = data;
            dirty = true;
        }
    }

    private void render(WorldRenderContext ctx) {
        if (!active) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            return;
        }
        MatrixStack matrices = ctx.matrices();
        if (matrices == null) {
            return;
        }

        if (sizePending) {
            rebuildTexture(mc);
            sizePending = false;
        }
        if (dirty && texture != null && framePixels != null
                && texW == frameW && texH == frameH && framePixels.length >= frameW * frameH) {
            uploadFrame();
        }
        if (texture == null) {
            ensurePlaceholder(mc);
        }
        if (texture == null) {
            return;
        }
        boolean showingVideo = texW > 8 || texH > 8;
        int cr = showingVideo ? 255 : 35;
        int cg = showingVideo ? 255 : 35;
        int cb = showingVideo ? 255 : 55;
        int ca = showingVideo ? 255 : 220;

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cam = camera.getCameraPos();
        double yawRad = Math.toRadians(yaw);
        float fx = (float) (-Math.sin(yawRad));
        float fz = (float) Math.cos(yawRad);
        float rx = (float) (-Math.cos(yawRad));
        float rz = (float) (-Math.sin(yawRad));

        float cx = (float) (center.x - cam.x);
        float cy = (float) (center.y - cam.y);
        float cz = (float) (center.z - cam.z);
        float hw = width / 2.0f;
        float hh = height / 2.0f;

        float tlx = cx - rx * hw, tly = cy + hh, tlz = cz - rz * hw;
        float trx = cx + rx * hw, trY = cy + hh, trz = cz + rz * hw;
        float brx = cx + rx * hw, bry = cy - hh, brz = cz + rz * hw;
        float blx = cx - rx * hw, bly = cy - hh, blz = cz - rz * hw;

        int light = LightmapTextureManager.pack(15, 15);
        matrices.push();
        VertexConsumer vc = consumers(ctx).getBuffer(RenderLayers.entityTranslucent(TEXTURE_ID));
        MatrixStack.Entry pose = matrices.peek();

        vertex(vc, pose, tlx, tly, tlz, 0f, 0f, light, -fx, 1f, -fz, cr, cg, cb, ca);
        vertex(vc, pose, trx, trY, trz, 1f, 0f, light, -fx, 1f, -fz, cr, cg, cb, ca);
        vertex(vc, pose, brx, bry, brz, 1f, 1f, light, -fx, 1f, -fz, cr, cg, cb, ca);
        vertex(vc, pose, blx, bly, blz, 0f, 1f, light, -fx, 1f, -fz, cr, cg, cb, ca);

        vertex(vc, pose, trx, trY, trz, 0f, 0f, light, fx, 1f, fz, cr, cg, cb, ca);
        vertex(vc, pose, tlx, tly, tlz, 1f, 0f, light, fx, 1f, fz, cr, cg, cb, ca);
        vertex(vc, pose, blx, bly, blz, 1f, 1f, light, fx, 1f, fz, cr, cg, cb, ca);
        vertex(vc, pose, brx, bry, brz, 0f, 1f, light, fx, 1f, fz, cr, cg, cb, ca);
        matrices.pop();
        flushIfNeeded(ctx);
    }

    private net.minecraft.client.render.VertexConsumerProvider consumers(WorldRenderContext ctx) {
        net.minecraft.client.render.VertexConsumerProvider p = ctx.consumers();
        if (p != null) {
            return p;
        }
        return MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers();
    }

    private void flushIfNeeded(WorldRenderContext ctx) {
        if (ctx.consumers() == null) {
            var immediate = MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers();
            if (immediate instanceof net.minecraft.client.render.VertexConsumerProvider.Immediate imm) {
                imm.draw();
            }
        }
    }

    private static void vertex(VertexConsumer vc, MatrixStack.Entry pose,
                               float x, float y, float z, float u, float v, int light,
                               float nx, float ny, float nz, int r, int g, int b, int a) {
        vc.vertex(pose, x, y, z)
                .color(r, g, b, a)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(light)
                .normal(pose, nx, ny, nz);
    }

    private void ensurePlaceholder(MinecraftClient mc) {
        try {
            NativeImage img = new NativeImage(NativeImage.Format.RGBA, 8, 8, false);
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 8; x++) {
                    img.setColor(x, y, 0xFFFFFFFF);
                }
            }
            texture = new NativeImageBackedTexture(() -> "nightix_media_placeholder", img);
            texW = 8;
            texH = 8;
            mc.getTextureManager().registerTexture(TEXTURE_ID, texture);
            LOG.info("[Media] Плейсхолдер-текстура создана");
        } catch (Throwable t) {
            LOG.error("[Media] Ошибка создания плейсхолдера", t);
        }
    }

    private void rebuildTexture(MinecraftClient mc) {
        int[] px = framePixels;
        int w = frameW;
        int h = frameH;
        if (px == null || w <= 0 || h <= 0) {
            sizePending = true;
            return;
        }
        if (texture != null && texW == w && texH == h) {
            return;
        }
        if (texture != null) {
            texture.close();
            texture = null;
        }
        texture = new NativeImageBackedTexture(() -> "nightix_media_screen",
                new NativeImage(NativeImage.Format.RGBA, w, h, false));
        texW = w;
        texH = h;
        mc.getTextureManager().registerTexture(TEXTURE_ID, texture);
        dirty = true;
    }

    private void uploadFrame() {
        int[] px = framePixels;
        NativeImage img = texture.getImage();
        if (px == null || img == null || img.getWidth() != frameW || img.getHeight() != frameH) {
            dirty = false;
            return;
        }
        int w = frameW;
        int h = frameH;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                img.setColor(x, y, px[row + x]);
            }
        }
        texture.upload();
        dirty = false;
    }
}
