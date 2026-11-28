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

    private static Stream<SceneMesh.Vertex> vertices(List<SceneMesh.Face> faces) {
        return faces.stream().flatMap(f->Stream.of(f.a(),f.b(),f.c()));
    }
}
