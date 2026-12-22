package io.github.apiiidj.krypton.gui.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import meteordevelopment.meteorclient.renderer.MeteorVertexFormatElements;
import net.minecraft.client.gl.UniformType;
import net.minecraft.util.Identifier;

/** Pipeline for the signed-distance-field shader in {@code shaders/core/rounded}. */
public final class RoundedPipeline {
    // Meteor registers its own elements first, so the free ids are picked after it.
    private static final VertexFormatElement POSITION = MeteorVertexFormatElements.POS2;
    private static final VertexFormatElement LOCAL = vec2Element();
    private static final VertexFormatElement HALF_SIZE = vec2Element();
    private static final VertexFormatElement PARAMS = vec2Element();

    private static final VertexFormat FORMAT = VertexFormat.builder()
        .add("Position", POSITION)
        .add("Local", LOCAL)
        .add("HalfSize", HALF_SIZE)
        .add("Params", PARAMS)
        .add("Color", VertexFormatElement.COLOR)
        .build();

    public static final RenderPipeline PIPELINE = RenderPipeline.builder()
        .withUniform("MeshData", UniformType.UNIFORM_BUFFER)
        .withLocation(Identifier.of("krypton", "pipeline/rounded"))
        .withVertexFormat(FORMAT, VertexFormat.DrawMode.TRIANGLES)
        .withVertexShader(Identifier.of("krypton", "core/rounded"))
        .withFragmentShader(Identifier.of("krypton", "core/rounded"))
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .withDepthWrite(false)
        .withBlend(BlendFunction.TRANSLUCENT)
        .withCull(false)
        .build();

    private RoundedPipeline() {
    }

    private static VertexFormatElement vec2Element() {
        int id = 0;
        while (VertexFormatElement.byId(id) != null) id++;

        return VertexFormatElement.register(id, 0, VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.GENERIC, 2);
    }
}
