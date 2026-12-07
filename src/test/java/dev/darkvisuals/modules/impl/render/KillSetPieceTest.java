package dev.darkvisuals.modules.impl.render;

import com.example.darkiridium.client.render.SceneMesh;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class KillSetPieceTest {
    @Test void allSetPiecesProduceFiniteBoundedGeometryThroughoutTheirTimeline() {
        for(var mode:List.of(KillEffect.Mode.TORNADO,KillEffect.Mode.FROST,KillEffect.Mode.NEW_YEAR,KillEffect.Mode.RAGDOLL)) {
            var effect=new KillSetPiece(Vec3.ZERO,.6f,1.8f,new Vec3(0,0,5));
            for(int frame=0;frame<=40;frame++) {
                var meshes=effect.geometry(mode,frame/40d,.5f,new Color(0xb397f5));
                var solid=meshes.solid().bake(); var air=meshes.air().bake();
                assertTrue(solid.size()+air.size()<8000,mode+" triangle budget");
                for(var face:Stream.concat(solid.stream(),air.stream()).toList()) for(var v:List.of(face.a(),face.b(),face.c())) {
                    Vec3 p=v.position();
                    assertTrue(Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z),mode+" finite position");
                    assertTrue(p.length()<12,mode+" bounded extent");
                    assertTrue(Double.isFinite(v.normal().lengthSqr()),mode+" finite normal");
                }
                assertTrue(solid.stream().flatMap(f->Stream.of(f.a(),f.b(),f.c())).allMatch(v->v.color()>>>24==255),
                        mode+" translucent fragments must not write depth");
            }
        }
    }

    @Test void ragdollPickingSelectsOnlyBlocksInTheViewRay() {
        var effect=new KillSetPiece(Vec3.ZERO,.6f,1.8f,new Vec3(0,0,5));
        assertTrue(effect.pick(new Vec3(0,1,4),new Vec3(0,0,-1))<5);
        assertEquals(Double.POSITIVE_INFINITY,effect.pick(new Vec3(0,1,4),new Vec3(0,0,1)));
        assertEquals(Double.POSITIVE_INFINITY,effect.pick(new Vec3(4,1,4),new Vec3(0,0,-1)));
    }
}
