package dev.darkvisuals.compat;

public final class GlStateManager {
    public enum SrcFactor { ZERO,ONE,SRC_ALPHA,ONE_MINUS_SRC_ALPHA,DST_COLOR,ONE_MINUS_DST_COLOR,DST_ALPHA,ONE_MINUS_DST_ALPHA }
    public enum DstFactor { ZERO,ONE,SRC_ALPHA,ONE_MINUS_SRC_ALPHA,DST_COLOR,ONE_MINUS_DST_COLOR,DST_ALPHA,ONE_MINUS_DST_ALPHA }
    public enum LogicOp { OR_REVERSE, INVERT }
    private GlStateManager() {}
}
