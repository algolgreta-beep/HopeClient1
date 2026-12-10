package dev.wtfpolar.module.impl.movement.kodek;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

public class KodekBikeModel {

    private static final int GRP_BODY = 0;
    private static final int GRP_STEERING = 1;
    private static final int GRP_FRONTWHEEL = 2;
    private static final int GRP_REARWHEEL = 3;

    private float[][][][] meshData;
    private float[][] pivots;
    private int numGroups;
    private boolean loaded;

    public KodekBikeModel(String resourcePath) {
        loadMesh(resourcePath);
    }

    private void loadMesh(String resourcePath) {
        try (InputStream is = KodekBikeModel.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                System.err.println("[KODEK] mesh not found: " + resourcePath);
                return;
            }
            DataInputStream dis = new DataInputStream(new GZIPInputStream(is));

            byte[] magic = new byte[4];
            dis.readFully(magic);
            dis.readUnsignedShort();
            numGroups = dis.readUnsignedShort();

            meshData = new float[numGroups][][][];
            pivots = new float[numGroups][3];

            for (int g = 0; g < numGroups; g++) {
                int groupId = dis.readUnsignedByte();
                pivots[groupId][0] = dis.readFloat();
                pivots[groupId][1] = dis.readFloat();
                pivots[groupId][2] = dis.readFloat();
                int quadCount = dis.readInt();
                meshData[groupId] = new float[quadCount][4][8];
                for (int q = 0; q < quadCount; q++) {
                    for (int v = 0; v < 4; v++) {
                        for (int c = 0; c < 8; c++) {
                            meshData[groupId][q][v][c] = dis.readFloat();
                        }
                    }
                }
            }
            loaded = true;
        } catch (IOException e) {
            System.err.println("[KODEK] failed to load mesh " + resourcePath + ": " + e.getMessage());
        }
    }

    public boolean isLoaded() {
        return loaded;
    }

    private void renderGroup(int gid, MatrixStack ms, VertexConsumer vc, int light, int overlay,
                             float rotX, float rotY) {
        if (gid >= numGroups || meshData[gid] == null) return;

        ms.push();
        float px = pivots[gid][0], py = pivots[gid][1], pz = pivots[gid][2];
        if (rotX != 0f || rotY != 0f) {
            ms.translate(px, py, pz);
            if (rotX != 0f) ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rotX));
            if (rotY != 0f) ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rotY));
            ms.translate(-px, -py, -pz);
        }

        MatrixStack.Entry entry = ms.peek();
        Matrix4f pm = entry.getPositionMatrix();
        for (float[][] quad : meshData[gid]) {
            for (float[] v : quad) {
                vc.vertex(pm, v[0], v[1], v[2])
                        .color(255, 255, 255, 255)
                        .texture(v[3], 1.0f - v[4])
                        .overlay(overlay)
                        .light(light)
                        .normal(entry, v[5], v[6], v[7]);
            }
        }
        ms.pop();
    }

    private void renderFrontWheel(MatrixStack ms, VertexConsumer vc, int light, int overlay,
                                  float steerDeg, float spinDeg) {
        if (GRP_FRONTWHEEL >= numGroups || meshData[GRP_FRONTWHEEL] == null) return;

        ms.push();
        float sx = pivots[GRP_STEERING][0], sy = pivots[GRP_STEERING][1], sz = pivots[GRP_STEERING][2];
        if (steerDeg != 0f) {
            ms.translate(sx, sy, sz);
            ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(steerDeg));
            ms.translate(-sx, -sy, -sz);
        }
        float fx = pivots[GRP_FRONTWHEEL][0], fy = pivots[GRP_FRONTWHEEL][1], fz = pivots[GRP_FRONTWHEEL][2];
        if (spinDeg != 0f) {
            ms.translate(fx, fy, fz);
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(spinDeg));
            ms.translate(-fx, -fy, -fz);
        }

        MatrixStack.Entry entry = ms.peek();
        Matrix4f pm = entry.getPositionMatrix();
        for (float[][] quad : meshData[GRP_FRONTWHEEL]) {
            for (float[] v : quad) {
                vc.vertex(pm, v[0], v[1], v[2])
                        .color(255, 255, 255, 255)
                        .texture(v[3], 1.0f - v[4])
                        .overlay(overlay)
                        .light(light)
                        .normal(entry, v[5], v[6], v[7]);
            }
        }
        ms.pop();
    }

    public void render(MatrixStack ms, VertexConsumer vc, int light, int overlay,
                       float pitch, float yaw, float roll, float steerRad, float wheelRad) {
        if (!loaded) return;

        ms.push();

        ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0f - yaw));

        if (pitch != 0f) {
            float pivZ = pitch > 0 ? pivots[GRP_REARWHEEL][2] : pivots[GRP_FRONTWHEEL][2];
            ms.translate(0, 0, pivZ);
            ms.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
            ms.translate(0, 0, -pivZ);
        }
        if (roll != 0f) {
            ms.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-roll));
        }

        float steerDeg = (float) Math.toDegrees(steerRad);
        float spinDeg = (float) Math.toDegrees(wheelRad);

        renderGroup(GRP_BODY, ms, vc, light, overlay, 0f, 0f);
        renderGroup(GRP_STEERING, ms, vc, light, overlay, 0f, -steerDeg);
        renderFrontWheel(ms, vc, light, overlay, -steerDeg, -spinDeg);
        renderGroup(GRP_REARWHEEL, ms, vc, light, overlay, -spinDeg, 0f);

        ms.pop();
    }
}
