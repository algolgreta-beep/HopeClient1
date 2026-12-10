package dev.wtfpolar.menu.gfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlBackend;
import net.minecraft.client.texture.GlTexture;

final class LegacyGL {

    private LegacyGL() {
    }

    static int mainFramebufferId() {
        net.minecraft.client.gl.Framebuffer main = MinecraftClient.getInstance().getFramebuffer();
        GlTexture color = (GlTexture) main.getColorAttachment();
        GlBackend backend = (GlBackend) com.mojang.blaze3d.systems.RenderSystem.getDevice();
        return color.getOrCreateFramebuffer(backend.getBufferManager(), main.useDepthAttachment ? main.getDepthAttachment() : null);
    }

    static int mainWidth() {
        return MinecraftClient.getInstance().getFramebuffer().textureWidth;
    }

    static int mainHeight() {
        return MinecraftClient.getInstance().getFramebuffer().textureHeight;
    }
}
