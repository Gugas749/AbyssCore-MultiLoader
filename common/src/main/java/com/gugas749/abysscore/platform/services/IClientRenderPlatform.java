package com.gugas749.abysscore.platform.services;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;

import java.util.List;

/**
 * CLIENT ONLY. Rendering calls whose names changed between 1.20.1 and 1.21.1 (vertex building, buffers).
 * Get it from {@code ClientServices.RENDER}, never from the server.
 */
public interface IClientRenderPlatform {

    /** One POSITION_TEX_COLOR vertex, position transformed by {@code pose}. */
    void vertexTexColor(VertexConsumer vc, Matrix4f pose, float x, float y, float z, float u, float v,
                        int r, int g, int b, int a);

    /** One POSITION_COLOR vertex, position transformed by {@code pose}. */
    void vertexColor(VertexConsumer vc, Matrix4f pose, float x, float y, float z, int r, int g, int b, int a);

    /** A buffer source with one fixed buffer per render type (so they don't flush each other). */
    MultiBufferSource.BufferSource fixedBuffers(List<RenderType> types);

    /**
     * Uploads static POSITION_COLOR quads (4 vertices each) to the GPU.
     * xyz = 3 floats per vertex, rgba = 4 floats per vertex. Returns a handle for {@link #drawStatic}.
     */
    Object uploadStatic(float[] xyz, float[] rgba);

    /** Draws a handle from {@link #uploadStatic} with a POSITION_COLOR shader. */
    void drawStatic(Object handle, Matrix4f modelView, Matrix4f projection, ShaderInstance shader);
}
