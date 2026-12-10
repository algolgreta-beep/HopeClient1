package dev.wtfpolar.media.island;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;

public final class CoverTexture {

    private static final Logger LOGGER = LoggerFactory.getLogger("Apple/CoverTexture");
    private static final Identifier ID = Identifier.of("apple", "dynamic_island/cover");
    private static volatile String currentTrackKey = "";
    private static volatile String lastFastArtist = "";
    private static volatile String lastFastTitle = "";
    private static volatile boolean isRealArtwork = false;
    private static volatile NativeImageBackedTexture activeTexture;

    private CoverTexture() {
    }

    public static boolean isRealArtwork() {
        return isRealArtwork;
    }

    public static Identifier get() {
        return get(MediaSession.artist(), MediaSession.title());
    }

    public static Identifier get(String artist, String title) {
        if (title == null || title.isBlank()) {
            title = MediaSession.title();
            artist = MediaSession.artist();
        }
        if (title == null || title.isBlank()) {
            return null;
        }
        if (activeTexture != null && isRealArtwork
                && title.equals(lastFastTitle)
                && (artist == null ? lastFastArtist.isEmpty() : artist.equals(lastFastArtist))) {
            return ID;
        }
        String trackKey = (artist == null ? "" : artist.trim()) + "|" + title.trim();

        if (trackKey.equalsIgnoreCase(currentTrackKey) && activeTexture != null && isRealArtwork) {
            return ID;
        }

        try {
            CoverArt.ensure(artist, title);
        } catch (Throwable ex) {
            LOGGER.warn("Failed to request cover art", ex);
        }

        NativeImage image = null;
        boolean fromRealSource = false;

        if (MediaSession.hasCurrentLocalCover(artist, title)) {
            File localFile = MediaSession.coverFile();
            if (localFile != null && localFile.exists() && localFile.length() > 0L) {
                try {
                    byte[] localBytes = Files.readAllBytes(localFile.toPath());
                    image = decodeImage(localBytes);
                    fromRealSource = image != null;
                } catch (Throwable ignored) {
                }
            }
        }

        byte[] bytes = CoverArt.bytesFor(artist, title);
        if (image == null && bytes != null && bytes.length > 0) {
            try {
                image = NativeImage.read(bytes);
                fromRealSource = image != null;
            } catch (Throwable ignored) {
                image = decodeImage(bytes);
                fromRealSource = image != null;
            }
        }

        if (trackKey.equalsIgnoreCase(currentTrackKey) && activeTexture != null && !fromRealSource) {
            if (image != null) {
                image.close();
            }
            return ID;
        }

        if (image == null) {
            image = generateProceduralAlbumArt(artist, title);
            fromRealSource = false;
        }

        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.getTextureManager() != null) {
                if (activeTexture != null) {
                    try {
                        activeTexture.close();
                    } catch (Throwable ignored) {
                    }
                    activeTexture = null;
                }

                NativeImageBackedTexture newTexture = new NativeImageBackedTexture(() -> "Apple Media Cover", image);
                newTexture.upload();
                mc.getTextureManager().registerTexture(ID, newTexture);
                activeTexture = newTexture;
                currentTrackKey = trackKey;
                lastFastArtist = artist == null ? "" : artist;
                lastFastTitle = title;
                isRealArtwork = fromRealSource;
                return ID;
            }
        } catch (Throwable ex) {
            LOGGER.warn("Failed to upload cover texture", ex);
        }
        return null;
    }

    private static NativeImage decodeImage(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        try {
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(bytes));
            if (src != null && src.getWidth() > 0 && src.getHeight() > 0) {
                int srcW = src.getWidth();
                int srcH = src.getHeight();
                int cropSize = Math.min(srcW, srcH);
                int cropX = (srcW - cropSize) / 2;
                int cropY = (srcH - cropSize) / 2;
                int targetSize = Math.min(256, cropSize);

                BufferedImage formatted = new BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = formatted.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.drawImage(src, 0, 0, targetSize, targetSize, cropX, cropY, cropX + cropSize, cropY + cropSize, null);
                g.dispose();

                NativeImage nativeImage = new NativeImage(NativeImage.Format.RGBA, targetSize, targetSize, false);
                int[] pixels = formatted.getRGB(0, 0, targetSize, targetSize, null, 0, targetSize);
                for (int y = 0; y < targetSize; y++) {
                    int rowOffset = y * targetSize;
                    for (int x = 0; x < targetSize; x++) {
                        nativeImage.setColorArgb(x, y, pixels[rowOffset + x]);
                    }
                }
                return nativeImage;
            }
        } catch (Throwable ex) {
            LOGGER.warn("Failed to decode cover image", ex);
        }
        try {
            return NativeImage.read(bytes);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static NativeImage generateProceduralAlbumArt(String artist, String title) {
        int w = 128, h = 128;
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        int hash = (artist + "|" + title).hashCode();
        float hue1 = (Math.abs(hash % 360)) / 360.0f;
        float hue2 = (hue1 + 0.33f) % 1.0f;
        int col1 = java.awt.Color.HSBtoRGB(hue1, 0.85f, 0.45f);
        int col2 = java.awt.Color.HSBtoRGB(hue2, 0.90f, 0.82f);
        int r1 = (col1 >> 16) & 0xFF, g1 = (col1 >> 8) & 0xFF, b1 = col1 & 0xFF;
        int r2 = (col2 >> 16) & 0xFF, g2 = (col2 >> 8) & 0xFF, b2 = col2 & 0xFF;

        for (int y = 0; y < h; y++) {
            float ny = (float) y / (h - 1);
            for (int x = 0; x < w; x++) {
                float nx = (float) x / (w - 1);
                float diag = (nx * 0.7f + ny * 0.7f);

                float rPix = r1 + (r2 - r1) * diag;
                float gPix = g1 + (g2 - g1) * diag;
                float bPix = b1 + (b2 - b1) * diag;

                float wave = (float) Math.sin(nx * 5.2f + ny * 3.8f + (hash & 15)) * 0.5f + 0.5f;
                float wave2 = (float) Math.cos(nx * 7.5f - ny * 6.2f) * 0.5f + 0.5f;
                float waveFactor = wave * 0.22f + wave2 * 0.15f;

                rPix = rPix * (0.80f + waveFactor);
                gPix = gPix * (0.80f + waveFactor);
                bPix = bPix * (0.80f + waveFactor);

                float vx = (nx - 0.5f) * 2.0f;
                float vy = (ny - 0.5f) * 2.0f;
                float dist = (float) Math.sqrt(vx * vx + vy * vy);
                float vig = Math.max(0.0f, 1.0f - dist * dist * 0.38f);
                rPix *= vig;
                gPix *= vig;
                bPix *= vig;

                if (x <= 1 || x >= 126 || y <= 1 || y >= 126) {
                    rPix = Math.min(255.0f, rPix * 0.45f + 80.0f);
                    gPix = Math.min(255.0f, gPix * 0.45f + 80.0f);
                    bPix = Math.min(255.0f, bPix * 0.45f + 80.0f);
                }

                int ir = Math.min(255, Math.max(0, (int) rPix));
                int ig = Math.min(255, Math.max(0, (int) gPix));
                int ib = Math.min(255, Math.max(0, (int) bPix));

                int argb = 0xFF000000 | (ir << 16) | (ig << 8) | ib;
                img.setColorArgb(x, y, argb);
            }
        }
        return img;
    }

    public static void invalidate() {
        currentTrackKey = "";
        lastFastArtist = "";
        lastFastTitle = "";
        isRealArtwork = false;
    }
}
