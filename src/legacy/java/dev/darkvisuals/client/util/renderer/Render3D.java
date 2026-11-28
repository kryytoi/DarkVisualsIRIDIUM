package dev.darkvisuals.client.util.renderer;
import com.mojang.blaze3d.vertex.VertexFormat;

import dev.darkvisuals.client.util.Wrapper;
import lombok.experimental.UtilityClass;
import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;

@UtilityClass
public class Render3D implements Wrapper {

	public enum VividMode {
		SOFT
	}

	public boolean rendering = false;

	public List<VertexCollection> QUADS = new ArrayList<>();
	public List<VertexCollection> DEBUG_LINES = new ArrayList<>();
	public List<VertexCollection> SHINE_QUADS = new ArrayList<>();
	public List<VertexCollection> SHINE_DEBUG_LINES = new ArrayList<>();
	public List<VertexCollection> OVERLAY_QUADS = new ArrayList<>();
	public List<VertexCollection> OVERLAY_DEBUG_LINES = new ArrayList<>();
	public List<VertexCollection> BLOCK_OVERLAY_LINES = new ArrayList<>();
	public List<VertexCollection> HITBOX_LINES = new ArrayList<>();

	public List<VertexCollection> CUSTOM_HITBOX_QUADS = new ArrayList<>();
	public List<VertexCollection> CUSTOM_HITBOX_LINES = new ArrayList<>();

	public static float TICK_DELTA = 0.0f;
	public static void setTickDelta(float tickDelta) { TICK_DELTA = tickDelta; }
	public static float getTickDelta() { return TICK_DELTA; }

	public static float BLOCK_OVERLAY_LINE_WIDTH = 1.0f;
	public static float HITBOX_LINE_WIDTH = 1.0f;

	public static void setBlockOverlayLineWidth(float width) { BLOCK_OVERLAY_LINE_WIDTH = width; }
	public static void setHitboxLineWidth(float width) { HITBOX_LINE_WIDTH = width; }

	public static void drawBlockOverlayLine(Vec3 start, Vec3 end, int color) {
		if (!rendering) return;
		PoseStack matrices = new PoseStack();
		Matrix4f matrix = matrices.last().pose();
		Vec3 cam = mc.gameRenderer.getMainCamera().position();
		Vec3 s = start.subtract(cam);
		Vec3 e = end.subtract(cam);
		BLOCK_OVERLAY_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) s.x, (float) s.y, (float) s.z, color),
				new Vertex(matrix, (float) e.x, (float) e.y, (float) e.z, color)
		));
	}

	public static void drawHitboxLine(Vec3 start, Vec3 end, int color) {
		if (!rendering) return;
		PoseStack matrices = new PoseStack();
		Matrix4f matrix = matrices.last().pose();
		Vec3 cam = mc.gameRenderer.getMainCamera().position();
		Vec3 s = start.subtract(cam);
		Vec3 e = end.subtract(cam);
		HITBOX_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) s.x, (float) s.y, (float) s.z, color),
				new Vertex(matrix, (float) e.x, (float) e.y, (float) e.z, color)
		));
	}

	public static void drawCustomHitboxLine(Vec3 start, Vec3 end, int color) {
		if (!rendering) return;
		PoseStack matrices = new PoseStack();
		Matrix4f matrix = matrices.last().pose();
		Vec3 cam = mc.gameRenderer.getMainCamera().position();
		Vec3 s = start.subtract(cam);
		Vec3 e = end.subtract(cam);
		CUSTOM_HITBOX_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) s.x, (float) s.y, (float) s.z, color),
				new Vertex(matrix, (float) e.x, (float) e.y, (float) e.z, color)
		));
	}

	public static void drawLines(List<VertexCollection> debugLines, float width) {
		if (debugLines.isEmpty()) return;
		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
		for (VertexCollection collection : debugLines) collection.vertex(buffer);
		RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
		GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
		GL11.glEnable(GL11.GL_LINE_SMOOTH);
		GL11.glLineWidth(width);

		RenderSystem.disableDepthTest();
		BufferRenderer.drawWithGlobalProgram(buffer.build());
		RenderSystem.enableDepthTest();

		GL11.glDisable(GL11.GL_LINE_SMOOTH);
	}

	public static void drawLinesWithDepth(List<VertexCollection> debugLines, float width) {
		if (debugLines.isEmpty()) return;
		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
		for (VertexCollection collection : debugLines) collection.vertex(buffer);
		RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
		GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
		GL11.glEnable(GL11.GL_LINE_SMOOTH);
		GL11.glLineWidth(width);

		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(true);
		BufferRenderer.drawWithGlobalProgram(buffer.build());

		GL11.glDisable(GL11.GL_LINE_SMOOTH);
	}

	public static void drawQuadsWithDepth(List<VertexCollection> quads, boolean shine) {
		if (quads.isEmpty()) return;

		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(true);

		RenderSystem.enableBlend();
		if (shine) RenderSystem.blendFunc(770, 32772);
		else RenderSystem.blendFuncSeparate(
				GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
				GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO
		);

		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		for (VertexCollection collection : quads) collection.vertex(buffer);
		RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
		RenderSystem.disableCull();
		BufferRenderer.drawWithGlobalProgram(buffer.build());
		RenderSystem.enableCull();
	}

 	public static void renderCustomHitBox() {

		if (!CUSTOM_HITBOX_QUADS.isEmpty()) {
			drawQuadsWithDepth(CUSTOM_HITBOX_QUADS, false);
		}

		if (!CUSTOM_HITBOX_LINES.isEmpty()) {
			drawLinesWithDepth(CUSTOM_HITBOX_LINES, HITBOX_LINE_WIDTH);
		}
	}

 	public static void renderBlockOverlay() {

		if (!OVERLAY_QUADS.isEmpty()) {
			drawIgnoringDepth(OVERLAY_QUADS, OVERLAY_DEBUG_LINES, false);
		}

		if (!BLOCK_OVERLAY_LINES.isEmpty()) {
			drawLines(BLOCK_OVERLAY_LINES, BLOCK_OVERLAY_LINE_WIDTH);
		}
	}

 	public static void clearCustomHitBoxQueues() {
		CUSTOM_HITBOX_QUADS.clear();
		CUSTOM_HITBOX_LINES.clear();
	}

 	public static void clearBlockOverlayQueues() {
		OVERLAY_QUADS.clear();
		OVERLAY_DEBUG_LINES.clear();
		BLOCK_OVERLAY_LINES.clear();
	}

 	public static void drawRibbonSegment(Vec3 a, Vec3 b, float halfWidth, Color color) {
		if (!rendering) return;

		Vec3 cam = mc.gameRenderer.getMainCamera().position();
		Vec3 pa = a.subtract(cam);
		Vec3 pb = b.subtract(cam);
		Vec3 dir = pb.subtract(pa);
		if (dir.lengthSqr() == 0) return;

		Vec3 mid = pa.add(pb).scale(0.5);
		Vec3 viewDir = mid.normalize();

		Vec3 normal = dir.cross(viewDir);
		if (normal.lengthSqr() == 0) return;
		normal = normal.normalize().scale(halfWidth);

		Vec3 aL = pa.subtract(normal);
		Vec3 aR = pa.add(normal);
		Vec3 bL = pb.subtract(normal);
		Vec3 bR = pb.add(normal);

		PoseStack matrices = new PoseStack();
		Matrix4f matrix = matrices.last().pose();
		int rgba = color.getRGB();
		QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) aL.x, (float) aL.y, (float) aL.z, rgba),
				new Vertex(matrix, (float) aR.x, (float) aR.y, (float) aR.z, rgba),
				new Vertex(matrix, (float) bR.x, (float) bR.y, (float) bR.z, rgba),
				new Vertex(matrix, (float) bL.x, (float) bL.y, (float) bL.z, rgba)
		));
	}

	public static void drawTexture(PoseStack matrices, float x0, float y0, float z0,
								   float x1, float y1, float z1, Identifier texture, Color color) {

		RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(
				GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
				GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO
		);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(false);

		Matrix4f matrix = matrices.last().pose();
		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

		float r = color.getRed()   / 255.0f;
		float g = color.getGreen() / 255.0f;
		float b = color.getBlue()  / 255.0f;
		float a = color.getAlpha() / 255.0f;

		buffer.addVertex(matrix, x0, y0, z0).setUv(0.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, x1, y0, z0).setUv(1.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, x1, y0, z1).setUv(1.0f, 0.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, x0, y0, z1).setUv(0.0f, 0.0f).setColor(r, g, b, a);

		BufferRenderer.drawWithGlobalProgram(buffer.build());

		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

	private static boolean spriteBatchActive = false;
	private static BufferBuilder spriteBuffer = null;
	private static boolean spriteHasVertices = false;

	public static void beginBillboardBatch(Identifier texture) {
		if (spriteBatchActive) return;
		RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(
				GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
				GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO
		);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(false);
		Tesselator tess = Tesselator.getInstance();
		spriteBuffer = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		spriteHasVertices = false;
		spriteBatchActive = true;
	}

	public static void batchBillboard(PoseStack matrices, Vec3 worldPos, float size, int rgba) {
		if (!spriteBatchActive) return;

		Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();
		Vec3 toCamera = cameraPos.subtract(worldPos).normalize();
		Vec3 worldUp = new Vec3(0, 1, 0);
		Vec3 right = worldUp.cross(toCamera).normalize().scale(size);
		Vec3 up = toCamera.cross(right).normalize().scale(size);

		Vec3 topLeft = worldPos.add(up).subtract(right);
		Vec3 topRight = worldPos.add(up).add(right);
		Vec3 bottomLeft = worldPos.subtract(up).subtract(right);
		Vec3 bottomRight = worldPos.subtract(up).add(right);

		Vec3 cameraPosVec = mc.getEntityRenderDispatcher().camera.position();
		topLeft = topLeft.subtract(cameraPosVec);
		topRight = topRight.subtract(cameraPosVec);
		bottomLeft = bottomLeft.subtract(cameraPosVec);
		bottomRight = bottomRight.subtract(cameraPosVec);

		Matrix4f matrix = matrices.last().pose();
		float r = ((rgba >> 16) & 0xFF) / 255.0f;
		float g = ((rgba >> 8) & 0xFF) / 255.0f;
		float b = (rgba & 0xFF) / 255.0f;
		float a = ((rgba >>> 24) & 0xFF) / 255.0f;

		spriteBuffer.addVertex(matrix, (float) bottomLeft.x, (float) bottomLeft.y, (float) bottomLeft.z)
				.setUv(0.0f, 1.0f).setColor(r, g, b, a);
		spriteBuffer.addVertex(matrix, (float) bottomRight.x, (float) bottomRight.y, (float) bottomRight.z)
				.setUv(1.0f, 1.0f).setColor(r, g, b, a);
		spriteBuffer.addVertex(matrix, (float) topRight.x, (float) topRight.y, (float) topRight.z)
				.setUv(1.0f, 0.0f).setColor(r, g, b, a);
		spriteBuffer.addVertex(matrix, (float) topLeft.x, (float) topLeft.y, (float) topLeft.z)
				.setUv(0.0f, 0.0f).setColor(r, g, b, a);
		spriteHasVertices = true;
	}

	public static void endBillboardBatch() {
		if (!spriteBatchActive) return;
		if (spriteHasVertices) {
			BufferRenderer.drawWithGlobalProgram(spriteBuffer.build());
		}
		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
		spriteBatchActive = false;
		spriteBuffer = null;
		spriteHasVertices = false;
	}

 	public static void drawBillboardTexture(PoseStack matrices, Vec3 worldPos, float size, Identifier texture, Color color) {
		RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(
				GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
				GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO
		);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(false);

		Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();

		Vec3 toCamera = cameraPos.subtract(worldPos).normalize();

		Vec3 worldUp = new Vec3(0, 1, 0);
		Vec3 right = worldUp.cross(toCamera).normalize();
		Vec3 up = toCamera.cross(right).normalize();

		right = right.scale(size);
		up = up.scale(size);

		Vec3 topLeft = worldPos.add(up).subtract(right);
		Vec3 topRight = worldPos.add(up).add(right);
		Vec3 bottomLeft = worldPos.subtract(up).subtract(right);
		Vec3 bottomRight = worldPos.subtract(up).add(right);

		Vec3 cameraPosVec = mc.getEntityRenderDispatcher().camera.position();
		topLeft = topLeft.subtract(cameraPosVec);
		topRight = topRight.subtract(cameraPosVec);
		bottomLeft = bottomLeft.subtract(cameraPosVec);
		bottomRight = bottomRight.subtract(cameraPosVec);

		Matrix4f matrix = matrices.last().pose();
		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

		float r = color.getRed() / 255.0f;
		float g = color.getGreen() / 255.0f;
		float b = color.getBlue() / 255.0f;
		float a = color.getAlpha() / 255.0f;

		buffer.addVertex(matrix, (float) bottomLeft.x, (float) bottomLeft.y, (float) bottomLeft.z)
				.setUv(0.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, (float) bottomRight.x, (float) bottomRight.y, (float) bottomRight.z)
				.setUv(1.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, (float) topRight.x, (float) topRight.y, (float) topRight.z)
				.setUv(1.0f, 0.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, (float) topLeft.x, (float) topLeft.y, (float) topLeft.z)
				.setUv(0.0f, 0.0f).setColor(r, g, b, a);

		BufferRenderer.drawWithGlobalProgram(buffer.build());

		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

 	public static void drawFixedBillboardTexture(PoseStack matrices, Vec3 worldPos, float size, Identifier texture, Color color, float fixedRotation) {
		RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(
				GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
				GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO
		);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(false);

		Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();

		Vec3 toCamera = cameraPos.subtract(worldPos).normalize();

		Vec3 worldUp = new Vec3(0, 1, 0);
		Vec3 right = worldUp.cross(toCamera).normalize();
		Vec3 up = toCamera.cross(right).normalize();

		double radians = Math.toRadians(fixedRotation);
		double cos = Math.cos(radians);
		double sin = Math.sin(radians);

		Vec3 rotatedRight = new Vec3(
			right.x * cos - right.z * sin,
			right.y,
			right.x * sin + right.z * cos
		);
		Vec3 rotatedUp = new Vec3(
			up.x * cos - up.z * sin,
			up.y,
			up.x * sin + up.z * cos
		);

		rotatedRight = rotatedRight.scale(size);
		rotatedUp = rotatedUp.scale(size);

		Vec3 topLeft = worldPos.add(rotatedUp).subtract(rotatedRight);
		Vec3 topRight = worldPos.add(rotatedUp).add(rotatedRight);
		Vec3 bottomLeft = worldPos.subtract(rotatedUp).subtract(rotatedRight);
		Vec3 bottomRight = worldPos.subtract(rotatedUp).add(rotatedRight);

		Vec3 cameraPosVec = mc.getEntityRenderDispatcher().camera.position();
		topLeft = topLeft.subtract(cameraPosVec);
		topRight = topRight.subtract(cameraPosVec);
		bottomLeft = bottomLeft.subtract(cameraPosVec);
		bottomRight = bottomRight.subtract(cameraPosVec);

		Matrix4f matrix = matrices.last().pose();
		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

		float r = color.getRed() / 255.0f;
		float g = color.getGreen() / 255.0f;
		float b = color.getBlue() / 255.0f;
		float a = color.getAlpha() / 255.0f;

		buffer.addVertex(matrix, (float) bottomLeft.x, (float) bottomLeft.y, (float) bottomLeft.z)
				.setUv(0.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, (float) bottomRight.x, (float) bottomRight.y, (float) bottomRight.z)
				.setUv(1.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, (float) topRight.x, (float) topRight.y, (float) topRight.z)
				.setUv(1.0f, 0.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, (float) topLeft.x, (float) topLeft.y, (float) topLeft.z)
				.setUv(0.0f, 0.0f).setColor(r, g, b, a);

		BufferRenderer.drawWithGlobalProgram(buffer.build());

	 RenderSystem.enableCull();
	 RenderSystem.depthMask(true);
	 RenderSystem.disableBlend();
	}

	public static void drawDecalTexture(PoseStack matrices, Vec3 worldPos, Direction side, float size, Identifier texture, Color color) {
		RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(
				GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
				GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO
		);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(false);

		Vec3 normal = Vec3.atLowerCornerOf(side.getUnitVec3i());
		Vec3 worldUp = new Vec3(0, 1, 0);

		Vec3 right;
		Vec3 up;
		if (side.getAxis() == Direction.Axis.Y) {

			right = new Vec3(1, 0, 0);
			up = normal.cross(right).normalize();
		} else {
			right = worldUp.cross(normal).normalize();
			if (right.lengthSqr() < 1.0E-6) right = new Vec3(1, 0, 0);
			up = normal.cross(right).normalize();
		}

		right = right.scale(size);
		up = up.scale(size);

		Vec3 topLeft = worldPos.add(up).subtract(right);
		Vec3 topRight = worldPos.add(up).add(right);
		Vec3 bottomLeft = worldPos.subtract(up).subtract(right);
		Vec3 bottomRight = worldPos.subtract(up).add(right);

		Vec3 cameraPosVec = mc.getEntityRenderDispatcher().camera.position();
		topLeft = topLeft.subtract(cameraPosVec);
		topRight = topRight.subtract(cameraPosVec);
		bottomLeft = bottomLeft.subtract(cameraPosVec);
		bottomRight = bottomRight.subtract(cameraPosVec);

		Matrix4f matrix = matrices.last().pose();
		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

		float r = color.getRed() / 255.0f;
		float g = color.getGreen() / 255.0f;
		float b = color.getBlue() / 255.0f;
		float a = color.getAlpha() / 255.0f;

		buffer.addVertex(matrix, (float) bottomLeft.x, (float) bottomLeft.y, (float) bottomLeft.z)
				.setUv(0.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, (float) bottomRight.x, (float) bottomRight.y, (float) bottomRight.z)
				.setUv(1.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, (float) topRight.x, (float) topRight.y, (float) topRight.z)
				.setUv(1.0f, 0.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, (float) topLeft.x, (float) topLeft.y, (float) topLeft.z)
				.setUv(0.0f, 0.0f).setColor(r, g, b, a);

		BufferRenderer.drawWithGlobalProgram(buffer.build());

		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

 	public static void drawSimpleBillboardTexture(PoseStack matrices, float size, Identifier texture, Color color) {
		RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(
				GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
				GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO
		);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(false);

		Matrix4f matrix = matrices.last().pose();
		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

		float r = color.getRed() / 255.0f;
		float g = color.getGreen() / 255.0f;
		float b = color.getBlue() / 255.0f;
		float a = color.getAlpha() / 255.0f;

		float half = size / 2.0f;

		buffer.addVertex(matrix, -half, -half, 0).setUv(0.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, half, -half, 0).setUv(1.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, half, half, 0).setUv(1.0f, 0.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, -half, half, 0).setUv(0.0f, 0.0f).setColor(r, g, b, a);

		BufferRenderer.drawWithGlobalProgram(buffer.build());

		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

	public static void renderCube(PoseStack matrices, Vec3 vec3d, double size,
								  boolean fill, Color fillColor, boolean outline, Color outlineColor) {
		AABB box = new AABB(
				vec3d.add(-0.5 * size, -0.5 * size, -0.5 * size),
				vec3d.add(0.5 * size, 0.5 * size, 0.5 * size)
		);
		if (outline) renderBoxOutline(matrices, box, outlineColor);
		if (fill) renderBox(matrices, box, fillColor);
	}

	public static void renderCube(PoseStack matrices, AABB box,
								  boolean fill, Color fillColor, boolean outline, Color outlineColor) {
		if (outline) renderBoxOutline(matrices, box, outlineColor);
		if (fill) renderBox(matrices, box, fillColor);
	}

	public enum FillMode {
		OUTLINE,
		FILL,
		BOTH
	}

	public static void renderBox(PoseStack matrices, AABB box, Color color) {
		renderGradientBox(matrices, box, color, color);
	}

	public static void renderCustomHitboxBox(PoseStack matrices, AABB box, Color color) {
		renderGradientCustomHitboxBox(matrices, box, color, color);
	}

	public static void renderBoxOutline(PoseStack matrices, AABB box, Color color) {
		renderGradientBoxOutline(matrices, box, color, color);
	}

	public static void renderBoxOverlay(PoseStack matrices, AABB box, Color color) {
		renderGradientBoxOverlay(matrices, box, color, color);
	}

	public static void renderBoxOutlineOverlay(PoseStack matrices, AABB box, Color color) {
		renderGradientBoxOutlineOverlay(matrices, box, color, color);
	}

 	public static void CustomHixBox(PoseStack matrices, AABB box,
									Color fillColor, Color outlineColor,
									boolean fill, boolean outline) {
		if (outline) renderBoxOutline(matrices, box, outlineColor);
		if (fill) renderBox(matrices, box, fillColor);
	}

 	public static void CustomHixBox(PoseStack matrices, AABB box, Color color) {
		CustomHixBox(matrices, box, color, color, true, true);
	}

 	public static void CustomHixBox(PoseStack matrices, AABB box, Color color, FillMode mode) {
		switch (mode) {
			case OUTLINE -> renderBoxOutline(matrices, box, color);
			case FILL -> renderBox(matrices, box, color);
			case BOTH -> {
				renderBoxOutline(matrices, box, color);
				renderBox(matrices, box, color);
			}
		}
	}

 	public static void EnableCustomHixBox(PoseStack matrices, AABB box, Color color, FillMode mode) {
		prepare();
		CustomHixBox(matrices, box, color, mode);
		render();
	}

 	public static void EnableCustomHixBox(PoseStack matrices, AABB box,
										  Color fillColor, Color outlineColor,
										  boolean fill, boolean outline) {
		prepare();
		CustomHixBox(matrices, box, fillColor, outlineColor, fill, outline);
		render();
	}

	public static void renderGradientBox(PoseStack matrices, AABB box, Color startColor, Color endColor) {
		if (!rendering || !isVisible(box)) return;

		Matrix4f matrix = matrices.last().pose();
		box = cameraTransform(box);

		QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));

		QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));

		QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB())
		));
	}

	public static void renderGradientCustomHitboxBox(PoseStack matrices, AABB box, Color startColor, Color endColor) {
		if (!rendering || !isVisible(box)) return;

		Matrix4f matrix = matrices.last().pose();
		box = cameraTransform(box);

		CUSTOM_HITBOX_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		CUSTOM_HITBOX_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));

		CUSTOM_HITBOX_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		CUSTOM_HITBOX_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		CUSTOM_HITBOX_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));

		CUSTOM_HITBOX_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB())
		));
	}

	public static void renderGradientBoxOutline(PoseStack matrices, AABB box, Color startColor, Color endColor) {
		if (!rendering || !isVisible(box)) return;

		Matrix4f matrix = matrices.last().pose();
		box = cameraTransform(box);

		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB())
		));
		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB())
		));
		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB())
		));
		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB())
		));

		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));
		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));
		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));
		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));
		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));
		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));
		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));
	}

	public static void renderGradientBoxOverlay(PoseStack matrices, AABB box, Color startColor, Color endColor) {
		if (!rendering || !isVisible(box)) return;

		Matrix4f matrix = matrices.last().pose();
		box = cameraTransform(box);

		OVERLAY_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		OVERLAY_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));

		OVERLAY_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		OVERLAY_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		OVERLAY_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));

		OVERLAY_QUADS.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB())
		));
	}

	public static void renderGradientBoxOutlineOverlay(PoseStack matrices, AABB box, Color startColor, Color endColor) {
		if (!rendering || !isVisible(box)) return;

		Matrix4f matrix = matrices.last().pose();
		box = cameraTransform(box);

		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB())
		));
		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB())
		));
		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB())
		));
		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB())
		));

		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));
		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));
		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));
		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));

		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));
		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.minX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.minX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));
		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.maxZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.maxZ, startColor.getRGB())
		));
		OVERLAY_DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) box.maxX, (float) box.minY, (float) box.minZ, endColor.getRGB()),
				new Vertex(matrix, (float) box.maxX, (float) box.maxY, (float) box.minZ, startColor.getRGB())
		));
	}

	public static void prepare() {
		QUADS.clear();
		DEBUG_LINES.clear();
		SHINE_QUADS.clear();
		SHINE_DEBUG_LINES.clear();
		OVERLAY_QUADS.clear();
		OVERLAY_DEBUG_LINES.clear();
		BLOCK_OVERLAY_LINES.clear();
		HITBOX_LINES.clear();
		rendering = true;
	}

	public static void render() {
		draw(QUADS, DEBUG_LINES, false);
		draw(SHINE_QUADS, SHINE_DEBUG_LINES, true);
		rendering = false;
	}

	public static void draw(List<VertexCollection> quads, List<VertexCollection> debugLines, boolean shine) {
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(false);

		RenderSystem.enableBlend();
		if (shine) RenderSystem.blendFunc(770, 32772);
		else RenderSystem.blendFuncSeparate(
				GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
				GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO
		);

		Tesselator tessellator = Tesselator.getInstance();

		if (!quads.isEmpty()) {
			quads.sort(Comparator.comparingDouble(VertexCollection::averageDepth).reversed());
			BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
			for (VertexCollection collection : quads) collection.vertex(buffer);
			RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
			RenderSystem.disableCull();
			BufferRenderer.drawWithGlobalProgram(buffer.build());
			RenderSystem.enableCull();
		}

		if (!debugLines.isEmpty()) {
			BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
			for (VertexCollection collection : debugLines) collection.vertex(buffer);
			RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
			GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
			GL11.glEnable(GL11.GL_LINE_SMOOTH);
			GL11.glLineWidth(DEBUG_LINE_WIDTH);
			BufferRenderer.drawWithGlobalProgram(buffer.build());
			GL11.glDisable(GL11.GL_LINE_SMOOTH);
		}

		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

	public static void drawIgnoringDepth(List<VertexCollection> quads, List<VertexCollection> debugLines, boolean shine) {
		RenderSystem.disableDepthTest();

		RenderSystem.enableBlend();
		if (shine) RenderSystem.blendFunc(770, 32772);
		else RenderSystem.blendFuncSeparate(
				GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
				GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO
		);

		Tesselator tessellator = Tesselator.getInstance();

		if (!quads.isEmpty()) {
			BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
			for (VertexCollection collection : quads) collection.vertex(buffer);
			RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
			RenderSystem.disableCull();
			BufferRenderer.drawWithGlobalProgram(buffer.build());
			RenderSystem.enableCull();
		}

		if (!debugLines.isEmpty()) {
			BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
			for (VertexCollection collection : debugLines) collection.vertex(buffer);
			RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
			GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
			GL11.glEnable(GL11.GL_LINE_SMOOTH);
			GL11.glLineWidth(DEBUG_LINE_WIDTH);
			BufferRenderer.drawWithGlobalProgram(buffer.build());
			GL11.glDisable(GL11.GL_LINE_SMOOTH);
		}

		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
	}

	public static float DEBUG_LINE_WIDTH = 1.0f;

	private static boolean isVisible(AABB box) {
		return dev.darkvisuals.compat.LegacyWorldHooks.visible(box);
	}

	private static Vec3 cameraTransform(Vec3 vec3d) {
		Vec3 camera = mc.gameRenderer.getMainCamera().position();
		Vector4f vec = new Vector4f(
				(float) (vec3d.x - camera.x),
				(float) (vec3d.y - camera.y),
				(float) (vec3d.z - camera.z),
				1.0f
		);
		vec.mul(new PoseStack().last().pose());
		return new Vec3(vec.x(), vec.y(), vec.z());
	}

	private static AABB cameraTransform(AABB box) {
		Vec3 min = cameraTransform(new Vec3(box.minX, box.minY, box.minZ));
		Vec3 max = cameraTransform(new Vec3(box.maxX, box.maxY, box.maxZ));
		return new AABB(min, max);
	}
	public static void drawLine(Vec3 start, Vec3 end, int color, float width) {
		if (!rendering) return;

		PoseStack matrices = new PoseStack();
		Matrix4f matrix = matrices.last().pose();

		Vec3 cam = mc.gameRenderer.getMainCamera().position();
		Vec3 s = start.subtract(cam);
		Vec3 e = end.subtract(cam);

		DEBUG_LINES.add(new VertexCollection(
				new Vertex(matrix, (float) s.x, (float) s.y, (float) s.z, color),
				new Vertex(matrix, (float) e.x, (float) e.y, (float) e.z, color)
		));

		GL11.glLineWidth(width);
	}

	public static void drawTextureVivid(PoseStack matrices, float x0, float y0, float z0,
									   float x1, float y1, float z1, Identifier texture, Color color, float strength) {
		drawTextureVivid(matrices, x0, y0, z0, x1, y1, z1, texture, color, strength, VividMode.SOFT);
	}

	public static void drawTextureVivid(PoseStack matrices, float x0, float y0, float z0,
                                       float x1, float y1, float z1, Identifier texture, Color color, float strength, VividMode mode) {

		float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
		float satBoost = switch (mode) {
			case SOFT -> 0.4f + 0.3f * strength;
		};
		float briBoost = switch (mode) {
			case SOFT -> 0.7f + 0.3f * strength;
		};
		float h = hsb[0];
		float s = Math.min(1f, hsb[1] * satBoost);
		float v = Math.min(1f, hsb[2] * briBoost);
		int vividRgb = Color.HSBtoRGB(h, s, v);
		Color vivid = new Color((vividRgb >> 16) & 0xFF, (vividRgb >> 8) & 0xFF, vividRgb & 0xFF, color.getAlpha());

		RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
		RenderSystem.setShaderTexture(0, texture);
		RenderSystem.enableBlend();

		RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(false);

		Matrix4f matrix = matrices.last().pose();
		Tesselator tessellator = Tesselator.getInstance();
		BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

		float r = vivid.getRed()   / 255.0f;
		float g = vivid.getGreen() / 255.0f;
		float b = vivid.getBlue()  / 255.0f;
		float a = vivid.getAlpha() / 255.0f;

		buffer.addVertex(matrix, x0, y0, z0).setUv(0.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, x1, y0, z0).setUv(1.0f, 1.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, x1, y0, z1).setUv(1.0f, 0.0f).setColor(r, g, b, a);
		buffer.addVertex(matrix, x0, y0, z1).setUv(0.0f, 0.0f).setColor(r, g, b, a);

		BufferRenderer.drawWithGlobalProgram(buffer.build());

		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

	public record VertexCollection(Vertex... vertices) {
		public void vertex(BufferBuilder buffer) {
			for (Vertex vertex : vertices)
				buffer.addVertex(vertex.matrix, vertex.x, vertex.y, vertex.z).setColor(vertex.color);
		}

		public double averageDepth() {
			double sum = 0.0;
			int count = 0;
			for (Vertex v : vertices) {
				sum += v.z;
				count++;
			}
			return count == 0 ? 0.0 : sum / count;
		}
	}

	public record Vertex(Matrix4f matrix, float x, float y, float z, int color) { }
}
