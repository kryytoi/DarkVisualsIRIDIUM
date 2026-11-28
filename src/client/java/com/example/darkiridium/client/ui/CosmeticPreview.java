package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.render.SceneMesh;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class CosmeticPreview {
    private static final Vec3 KEY = new Vec3(-.43,-.58,-.69).normalize();
    private record Projected(float x, float y, double z, int color) {}
    private record Triangle(Projected a, Projected b, Projected c) {
        double depth() { return a.z + b.z + c.z; }
    }
    private final List<SceneMesh.Face> solid, glass;
    private final Vec3 center;
    private final double radius;

    CosmeticPreview(List<SceneMesh.Face> solid, List<SceneMesh.Face> glass) {
        this.solid=solid;
        this.glass=glass;
        var points=solid.stream().flatMap(f->java.util.stream.Stream.of(f.a().position(),f.b().position(),f.c().position())).toList();
        double minX=Double.POSITIVE_INFINITY,minY=minX,minZ=minX,maxX=-minX,maxY=maxX,maxZ=maxX;
        for(var p:points) {
            minX=Math.min(p.x,minX); minY=Math.min(p.y,minY); minZ=Math.min(p.z,minZ);
            maxX=Math.max(p.x,maxX); maxY=Math.max(p.y,maxY); maxZ=Math.max(p.z,maxZ);
        }
        center=new Vec3((minX+maxX)/2,(minY+maxY)/2,(minZ+maxZ)/2);
        radius=points.stream().mapToDouble(center::distanceTo).max().orElse(1);
    }

    void draw(GuiGraphics g,int x,int y,int w,int h,float yaw,boolean back) {
        if(w<3||h<3) return;
        var mesh=new GuiMesh(g,x,y,w,h);
        float cx=x+w*.5f,cy=y+h*.46f;
        float size=Math.min(w,h);
        float turn=back?yaw+(float)Math.PI:yaw;
        mesh.halo(cx,y+h*.86f,size*.29f,size*.079f,SceneMesh.alpha(SceneMesh.INK,.17));
        var triangles=new ArrayList<Triangle>(solid.size()+glass.size());
        projectFaces(triangles,solid,cx,cy,size,turn,false);
        projectFaces(triangles,glass,cx,cy,size,turn,true);
        triangles.sort(Comparator.comparingDouble(Triangle::depth).reversed());
        for(var t:triangles) {
            var a=t.a; var b=t.b; var c=t.c;
            mesh.triangle(a.x,a.y,b.x,b.y,c.x,c.y,a.color,b.color,c.color);
        }
        mesh.submit(g);
    }

    private void projectFaces(List<Triangle> out,List<SceneMesh.Face> faces,float cx,float cy,float size,float yaw,boolean transparent) {
        for(var face:faces) {
            var a=project(face.a(),cx,cy,size,yaw);
            var b=project(face.b(),cx,cy,size,yaw);
            var c=project(face.c(),cx,cy,size,yaw);
            if(transparent && (b.x-a.x)*(c.y-a.y)-(c.x-a.x)*(b.y-a.y)>0) continue;
            out.add(new Triangle(a,b,c));
        }
    }

    private Projected project(SceneMesh.Vertex v,float cx,float cy,float size,float yaw) {
        float pitch=-.24f;
        Vec3 p=v.position().subtract(center).scale(1/radius).yRot(yaw).xRot(pitch);
        Vec3 normal=v.normal().yRot(yaw).xRot(pitch);
        double scale=1.1*size/(3.15+p.z);
        return new Projected((float)(cx+p.x*scale),(float)(cy+p.y*scale),p.z,SceneMesh.lit(v.color(),normal,KEY));
    }
}
