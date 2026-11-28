package dev.darkvisuals.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Keeps the former 4D GUI pose and the new 2D GUI pose in sync. */
public final class GuiPose extends PoseStack {
    private final GuiGraphics graphics;
    private int depth=1;
    private GuiPose(GuiGraphics graphics) {
        this.graphics=graphics;
        var pose=graphics.pose();
        super.mulPose(new Matrix4f().m00(pose.m00()).m01(pose.m01()).m10(pose.m10()).m11(pose.m11()).m30(pose.m20()).m31(pose.m21()));
    }
    public static GuiPose stack(GuiGraphics graphics) { return new GuiPose(graphics); }
    @Override public void pushPose() { graphics.pose().pushMatrix(); super.pushPose(); depth++; }
    @Override public void popPose() { graphics.pose().popMatrix(); if(depth>1) { super.popPose(); depth--; } }
    @Override public void translate(double x,double y,double z) { graphics.pose().translate((float)x,(float)y); super.translate(x,y,z); }
    @Override public void translate(float x,float y,float z) { graphics.pose().translate(x,y); super.translate(x,y,z); }
    @Override public void scale(float x,float y,float z) { graphics.pose().scale(x,y); super.scale(x,y,z); }
    @Override public void mulPose(org.joml.Quaternionfc rotation) { graphics.pose().rotate(new Quaternionf(rotation).getEulerAnglesXYZ(new org.joml.Vector3f()).z); super.mulPose(rotation); }
    public void push() { pushPose(); }
    public void pop() { popPose(); }
    public void multiply(Quaternionf rotation) { mulPose(rotation); }
}
