package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.cosmetic.CosmeticMeshes;
import com.example.darkiridium.client.cosmetic.Wardrobe;
import com.example.darkiridium.client.render.SceneMesh;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class GlassesGeometryTest {
    @Test void frameAndLensesHaveDepthAndSitInFrontOfBothEyes() {
        var glasses = CosmeticMeshes.glasses();
        for (var surface : List.of(glasses.solid(),glasses.glass())) {
            var points = vertices(surface).map(SceneMesh.Vertex::position).toList();
            assertTrue(points.stream().anyMatch(p->p.x<-3));
            assertTrue(points.stream().anyMatch(p->p.x>3));
            assertTrue(points.stream().anyMatch(p->p.z<-4.9));
            assertTrue(points.stream().allMatch(p->Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)));
        }
        assertTrue(vertices(glasses.glass()).allMatch(v->v.position().z<-4 && v.color()>>>24<255));
    }

    @Test void everyWardrobeItemHasAnOpaqueMeshWithValidNormals() {
        for (var item : Wardrobe.CATALOG) {
            var model=CosmeticMeshes.item(item);
            assertFalse(model.solid().isEmpty(),item.id());
            assertTrue(vertices(model.solid()).allMatch(v->v.normal().lengthSqr()>.98 && v.color()>>>24==255),item.id());
        }
    }

    @Test void everyLegacyAttachmentUsesFiniteClosedBlockSurfaces() {
        for(String id:List.of("nimbus","black","w1","w2","cap","china","kagune","morty","nike",
                "robot_tentacles","horns","katana","cat_ears","bandana","crown","hw_spider","hw_pumpkin",
                "pet_death","pet_zombie","hw_bone_wings")) {
            var model=CosmeticMeshes.legacy(id);
            assertValid(model,id);
        }
        assertFalse(CosmeticMeshes.propeller().isEmpty());
    }

    @Test void everyCatalogItemFitsThePlayerAndHasABoundedMesh() {
        for(var item:Wardrobe.CATALOG) assertValid(CosmeticMeshes.item(item),item.id());
    }

    @Test void blockFacesHaveOutwardNormalsAndTwelveTriangles() {
        var b=new SceneMesh.Builder();
        var center=new net.minecraft.world.phys.Vec3(2,3,4);
        b.box(center,1,2,3,0xffb397f5);
        assertEquals(12,b.bake().size());
        for(var f:b.bake()) {
            var midpoint=f.a().position().add(f.b().position()).add(f.c().position()).scale(1d/3);
            assertTrue(f.a().normal().dot(midpoint.subtract(center))>0);
        }
    }

    @Test void beamsAndFramesHaveUnitNormalsEvenWhenVertical() {
        for(var end:List.of(new net.minecraft.world.phys.Vec3(0,3,0),new net.minecraft.world.phys.Vec3(2,1,-3))) {
            var b=new SceneMesh.Builder();
            b.beam(net.minecraft.world.phys.Vec3.ZERO,end,.1,.2,0xffffffff);
            assertEquals(12,b.bake().size());
            assertTrue(vertices(b.bake()).allMatch(v->Math.abs(v.normal().length()-1)<1e-6));
        }
    }

    private static void assertValid(CosmeticMeshes.Model model,String id) {
        assertFalse(model.solid().isEmpty(),id);
        assertTrue(model.solid().size()<6000,id+" exceeds triangle budget");
        for(var mesh:List.of(model.solid(),model.glass())) {
            assertTrue(vertices(mesh).allMatch(v->{
                var p=v.position();
                return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)
                        &&Math.abs(p.x)<24&&Math.abs(p.y)<24&&Math.abs(p.z)<24
                        &&Math.abs(v.normal().length()-1)<1e-6;
            }),id);
        }
        assertTrue(vertices(model.solid()).allMatch(v->v.color()>>>24==255),id);
        assertTrue(vertices(model.glass()).allMatch(v->v.color()>>>24<255),id);
    }

    private static Stream<SceneMesh.Vertex> vertices(List<SceneMesh.Face> faces) {
        return faces.stream().flatMap(f->Stream.of(f.a(),f.b(),f.c()));
    }
}
