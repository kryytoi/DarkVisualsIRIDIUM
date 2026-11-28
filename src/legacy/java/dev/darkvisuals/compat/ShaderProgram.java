package dev.darkvisuals.compat;

import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import java.io.InputStreamReader;
import java.util.*;

public final class ShaderProgram implements AutoCloseable {
    private final ShaderProgramKey key;
    private final Map<String,GlUniform> uniforms=new LinkedHashMap<>();
    private final List<String> samplers=new ArrayList<>();
    private final Map<String,RenderPipeline> pipelines=new HashMap<>();
    private Identifier vertex,fragment;
    private final boolean builtin;
    ShaderProgram(ShaderProgramKey key) {
        this.key=key; builtin=key.configId().getNamespace().equals("minecraft");
        if(builtin) return;
        Identifier config=Identifier.fromNamespaceAndPath(key.configId().getNamespace(),"shaders/"+key.configId().getPath()+".json");
        try(var reader=new InputStreamReader(Minecraft.getInstance().getResourceManager().open(config),java.nio.charset.StandardCharsets.UTF_8)) {
            var json=JsonParser.parseReader(reader).getAsJsonObject();
            vertex=Identifier.parse(json.get("vertex").getAsString()); fragment=Identifier.parse(json.get("fragment").getAsString());
            if(json.has("samplers")) for(var value:json.getAsJsonArray("samplers")) samplers.add(value.getAsJsonObject().get("name").getAsString());
            if(json.has("uniforms")) for(var value:json.getAsJsonArray("uniforms")) {
                var uniform=value.getAsJsonObject(); int count=uniform.get("count").getAsInt();
                var array=uniform.getAsJsonArray("values"); var initial=new float[count];
                for(int i=0;i<count;i++) initial[i]=array.get(Math.min(i,array.size()-1)).getAsFloat();
                uniforms.put(uniform.get("name").getAsString(),new GlUniform(count,uniform.get("type").getAsString().equals("int"),initial));
            }
        } catch(Exception failure) { throw new IllegalStateException("Cannot load migrated shader "+config,failure); }
    }
    public GlUniform getUniform(String name) { return uniforms.get(name); }
    public GlUniform getUniformOrDefault(String name) { return uniforms.computeIfAbsent(name,n->new GlUniform(4,false,new float[4])); }
    public Map<String,GlUniform> uniforms() { return uniforms; }
    public List<String> samplers() { return builtin && key!=ShaderProgramKeys.POSITION_COLOR && key!=ShaderProgramKeys.RENDERTYPE_LINES?List.of("Sampler0"):samplers; }
    public RenderPipeline pipeline(VertexFormat format,VertexFormat.Mode mode) {
        String variant=mode+"/"+format.hashCode()+"/"+RenderSystem.depth+"/"+RenderSystem.depthWrite+"/"+RenderSystem.cull+"/"+RenderSystem.blend+"/"+RenderSystem.logic;
        return pipelines.computeIfAbsent(variant,unused-> {
            RenderPipeline.Builder builder;
            if(builtin) {
                if(key==ShaderProgramKeys.RENDERTYPE_LINES)
                    builder=RenderPipeline.builder(RenderPipelines.LINES_SNIPPET);
                else {
                    builder=RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                            .withVertexShader(Identifier.parse("darkiridium:core/legacy_world"))
                            .withFragmentShader(Identifier.parse("darkiridium:core/legacy_world"));
                    if(key!=ShaderProgramKeys.POSITION_COLOR) builder.withShaderDefine("TEXTURED").withSampler("Sampler0");
                    if(key==ShaderProgramKeys.POSITION_TEX) builder.withShaderDefine("NO_COLOR");
                }
            } else {
                builder=RenderPipeline.builder().withVertexShader(vertex).withFragmentShader(fragment);
                samplers.forEach(builder::withSampler);
                uniforms.keySet().forEach(name->builder.withUniform(name+"Data",UniformType.UNIFORM_BUFFER));
            }
            builder.withLocation(Identifier.fromNamespaceAndPath("darkiridium","pipeline/legacy/"+key.configId().getPath()+"/"+pipelines.size()))
                    .withVertexFormat(format,mode).withCull(RenderSystem.cull).withDepthWrite(RenderSystem.depthWrite)
                    .withColorLogic(RenderSystem.logic)
                    .withDepthTestFunction(RenderSystem.depth?DepthTestFunction.LEQUAL_DEPTH_TEST:DepthTestFunction.NO_DEPTH_TEST);
            if(RenderSystem.blend!=null) builder.withBlend(RenderSystem.blend); else builder.withoutBlend();
            return RenderPipelines.register(builder.build());
        });
    }
    public void close() { uniforms.values().forEach(GlUniform::close); }
}
