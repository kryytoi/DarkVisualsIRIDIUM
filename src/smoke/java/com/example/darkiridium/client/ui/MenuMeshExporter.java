package com.example.darkiridium.client.ui;

import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.example.darkiridium.client.clickgui.GuiTheme;
import com.example.darkiridium.client.cosmetic.CosmeticMeshes;

/** Exports the production mesh without initializing Minecraft or an OpenGL context. */
public final class MenuMeshExporter {
    private record Vertex(float x, float y, long color) {}
    private record Preview(int width, int height, String palette, MainMenuStyle.Layout layout, int[] background,
                           CrystalScene.SceneBounds bounds, int primitives, List<Vertex> vertices) {}
    private record GuiPreview(int width, int height, ClickGuiLayout layout, GuiTheme theme, List<String> tabs,
                              String selected, String style, List<GuiTheme> themes, java.util.Map<String,Object> geometry) {}
    private record ModelVertex(float x,float y,float z,float u,float v) {}
    private record ModelFace(String material,Integer tint,List<ModelVertex> vertices) {}

    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]);
        Files.createDirectories(directory);
        for (CrystalPalette palette : CrystalPalette.values()) {
            export(directory, "menu-" + palette.id(), 640, 360, palette);
        }
        export(directory, "menu-compact", 426, 240, CrystalPalette.DEFAULT);
        exportGui(directory, "clickgui", 640, 360, GuiTheme.BUILTINS.getFirst());
        exportGui(directory, "clickgui-compact", 426, 240, GuiTheme.BUILTINS.getFirst());
        exportGui(directory, "clickgui-minimum", 320, 180, GuiTheme.BUILTINS.getFirst());
        exportGui(directory, "clickgui-light", 640, 360, GuiTheme.BUILTINS.get(2));
        exportGui(directory, "clickgui-reference", 600, 320, GuiTheme.BUILTINS.getFirst());
        exportGui(directory, "clickgui-cosmetics",640,360,GuiTheme.BUILTINS.getFirst());
        exportGui(directory, "clickgui-glass",640,360,GuiTheme.BUILTINS.getFirst());
        exportGlasses(directory);
    }

    private static void exportGui(Path directory, String name, int width, int height, GuiTheme theme) throws Exception {
        var layout = ClickGuiLayout.calculate(width,height);
        var geometry=new java.util.LinkedHashMap<String,Object>();
        geometry.put("panel",layout.panel()); geometry.put("logo",layout.logo()); geometry.put("navigation",layout.navigation());
        geometry.put("tabs",java.util.stream.IntStream.range(0,ClickGuiScreen.Tab.values().length).mapToObj(layout::tab).toList());
        geometry.put("close",layout.close()); geometry.put("create",layout.create()); geometry.put("settings",layout.settings());
        geometry.put("search",layout.search()); geometry.put("footerY",layout.footerY()); geometry.put("emptyTitleY",layout.emptyTitleY());
        geometry.put("contentY",layout.contentY()); geometry.put("cosmeticDetails",layout.cosmeticDetails()); geometry.put("cosmeticPreview",layout.cosmeticPreview());
        try (var writer = Files.newBufferedWriter(directory.resolve(name + ".json"))) {
            new GsonBuilder().create().toJson(new GuiPreview(width, height, layout, theme,
                    java.util.Arrays.stream(ClickGuiScreen.Tab.values()).map(tab -> tab.label).toList(),
                    name.endsWith("light") ? "Themes" : name.endsWith("cosmetics") ? "Cosmetics" : "Visuals",
                    name.endsWith("glass")?"LIQUID_GLASS":"DEFAULT",GuiTheme.BUILTINS,geometry), writer);
        }
        System.out.println(name + ": " + width + "x" + height);
    }
    private static void exportGlasses(Path directory) throws Exception {
        List<ModelFace> faces=new ArrayList<>();
        var player=net.minecraft.client.model.geom.builders.LayerDefinition.create(
                net.minecraft.client.model.player.PlayerModel.createMesh(net.minecraft.client.model.geom.builders.CubeDeformation.NONE,false),64,64).bakeRoot();
        appendModel(faces,player);
        var glasses=CosmeticMeshes.glasses();
        for(var surface:List.of(glasses.solid(),glasses.glass())) for(var face:surface) {
            var vertices=List.of(face.a(),face.b(),face.c(),face.c()).stream().map(v->new ModelVertex(
                    (float)v.position().x/16,(float)v.position().y/16,(float)v.position().z/16,.5f,.5f)).toList();
            faces.add(new ModelFace("mesh",face.a().color(),vertices));
        }
        try(var writer=Files.newBufferedWriter(directory.resolve("cosmetics-model.json"))) { new GsonBuilder().create().toJson(faces,writer); }
    }
    private static void appendModel(List<ModelFace> faces,net.minecraft.client.model.geom.ModelPart model) {
        model.visit(new com.mojang.blaze3d.vertex.PoseStack(),(pose,path,index,cube)-> {
            for(var polygon:cube.polygons) {
                List<ModelVertex> vertices=new ArrayList<>();
                for(var vertex:polygon.vertices()) {
                    var point=pose.pose().transformPosition(new org.joml.Vector3f(vertex.worldX(),vertex.worldY(),vertex.worldZ()));
                    if(!point.isFinite()) throw new AssertionError("Invalid glasses preview geometry");
                    vertices.add(new ModelVertex(point.x,point.y,point.z,vertex.u(),vertex.v()));
                }
                faces.add(new ModelFace("skin",null,vertices));
            }
        });
    }

    private static void export(Path directory, String name, int width, int height,
                               CrystalPalette palette) throws Exception {
        var layout = MainMenuStyle.layout(width, height);
        var bounds = CrystalScene.bounds(width, height, layout.left() + layout.width() + 24);
        GuiMesh mesh = CrystalScene.buildMesh(bounds, 0, 0, palette, new Matrix3x2f());
        if (!mesh.hasFiniteVertices() || mesh.primitiveCount() > CrystalScene.MAX_PRIMITIVES) {
            throw new AssertionError("Invalid preview mesh: " + name);
        }
        List<Vertex> vertices = new ArrayList<>();
        Vector2f position = new Vector2f();
        // Intercept the same vertex consumer calls submitted by the production renderer.
        VertexConsumer recorder = (VertexConsumer) Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),
                new Class<?>[]{VertexConsumer.class}, (proxy, method, arguments) -> {
                    switch (method.getName()) {
                        case "addVertexWith2DPose" -> ((Matrix3x2fc) arguments[0]).transformPosition(
                                position.set((float) arguments[1], (float) arguments[2]));
                        case "setColor" -> vertices.add(new Vertex(position.x, position.y,
                                Integer.toUnsignedLong((int) arguments[0])));
                        default -> throw new UnsupportedOperationException(method.getName());
                    }
                    return proxy;
                });
        mesh.buildVertices(recorder);
        try (var writer = Files.newBufferedWriter(directory.resolve(name + ".json"))) {
            new GsonBuilder().create().toJson(new Preview(width, height, palette.id(), layout,
                    new int[]{MainMenuStyle.BACKGROUND_TOP, MainMenuStyle.BACKGROUND},
                    bounds, mesh.primitiveCount(), vertices), writer);
        }
        System.out.println(name + ": " + mesh.primitiveCount() + " primitives, " + vertices.size() + " vertices");
    }
}
