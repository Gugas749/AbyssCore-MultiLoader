package com.gugas749.abysscore.platform;

import com.gugas749.abysscore.platform.services.IClientRenderPlatform;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;

/** CLIENT ONLY. 1.21.1 vertex / buffer calls. */
public class NeoForgeClientRenderPlatform implements IClientRenderPlatform {

    @Override
    public void vertexTexColor(VertexConsumer vc, Matrix4f pose, float x, float y, float z, float u, float v,
                               int r, int g, int b, int a) {
        vc.addVertex(pose, x, y, z).setUv(u, v).setColor(r, g, b, a);
    }

    @Override
    public void vertexColor(VertexConsumer vc, Matrix4f pose, float x, float y, float z, int r, int g, int b, int a) {
        vc.addVertex(pose, x, y, z).setColor(r, g, b, a);
    }

    @Override
    public MultiBufferSource.BufferSource fixedBuffers(List<RenderType> types) {
        SequencedMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
        for (RenderType type : types) fixed.put(type, new ByteBufferBuilder(type.bufferSize()));
        return MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(1 << 12));
    }

    @Override
    public Object uploadStatic(float[] xyz, float[] rgba) {
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int n = xyz.length / 3;
        for (int i = 0; i < n; i++) {
            buf.addVertex(xyz[i * 3], xyz[i * 3 + 1], xyz[i * 3 + 2])
                    .setColor(rgba[i * 4], rgba[i * 4 + 1], rgba[i * 4 + 2], rgba[i * 4 + 3]);
        }
        VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vb.bind();
        vb.upload(buf.buildOrThrow());
        VertexBuffer.unbind();
        return vb;
    }

    @Override
    public void drawStatic(Object handle, Matrix4f modelView, Matrix4f projection, ShaderInstance shader) {
        VertexBuffer vb = (VertexBuffer) handle;
        vb.bind();
        vb.drawWithShader(modelView, projection, shader);
        VertexBuffer.unbind();
    }
}
