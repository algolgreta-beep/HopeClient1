package dev.wtfpolar.module.impl.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

public final class BlizzardPipelines {

    public static final RenderPipeline SNOW_WORLD_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("appleclient", "pipeline/snow_world"))
                    .withVertexShader(Identifier.of("appleclient", "core/snow_world"))
                    .withFragmentShader(Identifier.of("appleclient", "core/snow_world"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .build()
    );

    public static final RenderLayer SNOW_WORLD = RenderLayer.of(
            "snow_world",
            RenderSetup.builder(SNOW_WORLD_PIPELINE)
                    .translucent()
                    .expectedBufferSize(65536)
                    .build()
    );

    public static final RenderPipeline QUADS_DEPTH_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("appleclient", "pipeline/quads_depth"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .build()
    );

    public static final RenderLayer QUADS_DEPTH_LAYER = RenderLayer.of(
            "apple_quads_depth",
            RenderSetup.builder(QUADS_DEPTH_PIPELINE)
                    .translucent()
                    .expectedBufferSize(8192)
                    .build()
    );
}