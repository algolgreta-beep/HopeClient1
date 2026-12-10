package dev.wtfpolar.overlay.render;

import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;

public record TextureReference(Identifier id, TextureSetup setup) {
}
