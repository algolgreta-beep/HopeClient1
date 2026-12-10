package dev.wtfpolar.gui.gfx;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public final class ShaderProgram {
    public final int id;
    private final Map<String, Integer> uniforms = new HashMap<>();

    private ShaderProgram(int id) {
        this.id = id;
    }

    public static ShaderProgram create(String vsh, String fsh, String... attribs) throws IOException {
        String base = "/assets/apple/shaders/";
        int vs = compile(GL20.GL_VERTEX_SHADER, GlUtil.readText(base + vsh), vsh);
        int fs = compile(GL20.GL_FRAGMENT_SHADER, GlUtil.readText(base + fsh), fsh);

        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vs);
        GL20.glAttachShader(program, fs);
        for (int i = 0; i < attribs.length; i++) {
            GL20.glBindAttribLocation(program, i, attribs[i]);
        }
        GL20.glLinkProgram(program);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetProgramInfoLog(program, 8192);
            GL20.glDeleteProgram(program);
            throw new IllegalStateException("Program link failed (" + vsh + " + " + fsh + "): " + log);
        }
        GL20.glDetachShader(program, vs);
        GL20.glDetachShader(program, fs);
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        return new ShaderProgram(program);
    }

    private static int compile(int type, String source, String name) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader, 8192);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException("Shader compile failed (" + name + "): " + log);
        }
        return shader;
    }

    public int loc(String name) {
        Integer cached = uniforms.get(name);
        if (cached != null) {
            return cached;
        }
        int location = GL20.glGetUniformLocation(id, name);
        uniforms.put(name, location);
        return location;
    }
}
