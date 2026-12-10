package dev.wtfpolar.gui.gfx;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;

final class GlState {
    private int drawFbo, readFbo, program, vao, arrayBuffer, activeTexture, tex2D, sampler0;
    private int srcRgb, dstRgb, srcA, dstA, eqRgb, eqA;
    private final int[] viewport = new int[4];
    private final int[] scissorBox = new int[4];
    private boolean blend, depth, cull, scissor, stencil, srgb, depthMask;
    private boolean cmR, cmG, cmB, cmA;
    private boolean hasSampler;
    int targetFbo;

    void save() {
        hasSampler = GL.getCapabilities().OpenGL33;
        drawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        readFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        tex2D = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        sampler0 = hasSampler ? GL11.glGetInteger(GL33.GL_SAMPLER_BINDING) : 0;
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissorBox);
        blend = GL11.glIsEnabled(GL11.GL_BLEND);
        depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        srgb = GL11.glIsEnabled(GL30.GL_FRAMEBUFFER_SRGB);
        depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        srcA = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        dstA = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        eqRgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
        eqA = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer mask = stack.malloc(4);
            GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
            cmR = mask.get(0) != 0;
            cmG = mask.get(1) != 0;
            cmB = mask.get(2) != 0;
            cmA = mask.get(3) != 0;
        }
    }

    void applyOverlayState(int fbW, int fbH) {
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, targetFbo);
        GL11.glViewport(0, 0, fbW, fbH);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);
        GL11.glColorMask(true, true, true, true);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL20.glBlendEquationSeparate(GL14.GL_FUNC_ADD, GL14.GL_FUNC_ADD);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        if (hasSampler) {
            GL33.glBindSampler(0, 0);
        }
    }

    void restore() {
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex2D);
        if (hasSampler) {
            GL33.glBindSampler(0, sampler0);
        }
        GL13.glActiveTexture(activeTexture);
        GL20.glUseProgram(program);
        GL30.glBindVertexArray(vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFbo);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFbo);
        GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        GL11.glScissor(scissorBox[0], scissorBox[1], scissorBox[2], scissorBox[3]);
        set(GL11.GL_BLEND, blend);
        set(GL11.GL_DEPTH_TEST, depth);
        set(GL11.GL_CULL_FACE, cull);
        set(GL11.GL_SCISSOR_TEST, scissor);
        set(GL11.GL_STENCIL_TEST, stencil);
        set(GL30.GL_FRAMEBUFFER_SRGB, srgb);
        GL14.glBlendFuncSeparate(srcRgb, dstRgb, srcA, dstA);
        GL20.glBlendEquationSeparate(eqRgb, eqA);
        GL11.glDepthMask(depthMask);
        GL11.glColorMask(cmR, cmG, cmB, cmA);
    }

    private static void set(int cap, boolean enabled) {
        if (enabled) {
            GL11.glEnable(cap);
        } else {
            GL11.glDisable(cap);
        }
    }
}
