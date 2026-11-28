package dev.darkvisuals.client.util.models;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public class DogBrain {

    private static final Minecraft mc = Minecraft.getInstance();

    private Vec3 prevPos;
    private Vec3 pos;
    private Vec3 motion = Vec3.ZERO;
    private Vec3 smoothVel = Vec3.ZERO;
    private float direction = (float) (Math.random() * 360.0);
    private float smoothBody;
    private float smoothHeadYaw;
    private float smoothHeadPitch;
    private boolean lay;
    private long lastMoveTime = System.currentTimeMillis();
    private AttackPhase attackPhase = AttackPhase.RUNNING_FORWARD;
    private Vec3 attackStrikeTarget = null;
    private boolean didJumpThisPhase = false;
    private double leashVelY = 0.0;
    private int attackTargetId = -1;

    public float prevLimbSwingAmount;
    public float limbSwingAmount;
    public float limbSwing;

    private LocalPlayer entity;
    private LivingEntity attackTarget;
    private boolean isBiting = false;

    public void setEntity(LocalPlayer entity) {
        this.entity = entity;
    }

    public void setAttackTarget(LivingEntity target) {
        if (target == null) {
            this.attackTarget = null;
            this.attackTargetId = -1;
            this.attackStrikeTarget = null;
            this.attackPhase = AttackPhase.RUNNING_FORWARD;
            this.didJumpThisPhase = false;
            this.isBiting = false;
        } else {
            int newId = target.getId();
            if (newId != this.attackTargetId) {
                this.attackTarget = target;
                this.attackTargetId = newId;
                this.attackPhase = AttackPhase.RUNNING_FORWARD;
                this.attackStrikeTarget = null;
                this.didJumpThisPhase = false;
            }
        }
    }

    public LivingEntity getAttackTarget() {
        return attackTarget;
    }

    public void onUpdate() {
        if (entity == null || mc.level == null) return;

        Vec3 playerPos = entity.position();

        if (pos == null) {
            pos = playerPos;
            prevPos = pos;
            motion = Vec3.ZERO;
            smoothVel = Vec3.ZERO;
            return;
        }

        prevPos = pos;
        double distToPlayer = pos.distanceTo(playerPos);

        if (distToPlayer > 20.0) {
            float angle = (float) Math.toRadians(entity.getYRot() + 140.0F);
            pos = new Vec3(playerPos.x + Math.cos(angle) * 1.5, playerPos.y, playerPos.z + Math.sin(angle) * 1.5);
            prevPos = pos;
            motion = Vec3.ZERO;
            smoothVel = Vec3.ZERO;
            return;
        }

        boolean onGround = isSolidBox(pos.x, pos.y - 0.1, pos.z, 0.25);
        boolean playerHighAbove = !entity.onGround() && playerPos.y - pos.y > 1.5;

        if (!onGround && !playerHighAbove) {
            motion = motion.add(0.0, -0.078, 0.0);
        } else if (onGround && motion.y < 0.0) {
            motion = new Vec3(motion.x, 0.0, motion.z);
        }

        if (attackTarget != null) {
            boolean dead = !attackTarget.isAlive() || attackTarget.isRemoved();
            boolean tooFar = playerPos.distanceTo(attackTarget.position()) > 5.0;
            boolean dogFar = pos.distanceTo(attackTarget.position()) > 14.0;
            if (dead || tooFar || dogFar) {
                setAttackTarget(null);
            }
        }

        isBiting = false;
        if (attackTarget != null) {
            handleAttackMode(onGround);
        } else if (playerHighAbove) {
            handleFollowFlying(playerPos);
        } else {
            handleFollowPlayer(playerPos, distToPlayer);
        }

        if (!playerHighAbove) {
            motion = new Vec3(motion.x * 0.88, motion.y, motion.z * 0.88);
            pos = moveWithCollision(pos, motion);
        }

        handleRotation();
        limbTick();

        if (motion.horizontalDistanceSqr() > 4.0E-4 || attackTarget != null) {
            lastMoveTime = System.currentTimeMillis();
        }

        lay = System.currentTimeMillis() - lastMoveTime > 2500L;
    }

    private void handleAttackMode(boolean onGround) {
        Vec3 targetPos = attackTarget.position();

        if (attackStrikeTarget == null) {
            Vec3 dir = targetPos.subtract(pos).normalize();
            attackStrikeTarget = attackPhase == AttackPhase.RUNNING_FORWARD
                    ? targetPos.add(dir.scale(0.5))
                    : targetPos.subtract(dir.scale(0.5));
        }

        if (!didJumpThisPhase && onGround) {
            motion = new Vec3(motion.x, 0.22, motion.z);
            didJumpThisPhase = true;
        }

        Vec3 toStrike = attackStrikeTarget.subtract(pos);
        double dist = toStrike.horizontalDistance();

        if (dist < 0.8 && attackPhase == AttackPhase.RUNNING_FORWARD) {
            isBiting = true;
        }

        if (dist < 0.2) {
            attackPhase = attackPhase == AttackPhase.RUNNING_FORWARD
                    ? AttackPhase.RUNNING_BACK
                    : AttackPhase.RUNNING_FORWARD;
            didJumpThisPhase = false;
            attackStrikeTarget = null;
        } else {
            Vec3 wantedVel = toStrike.normalize().scale(0.46);
            smoothVel = lerpVec(smoothVel, wantedVel, 0.2);
            motion = new Vec3(smoothVel.x, motion.y, smoothVel.z);
        }
    }

    private void handleFollowPlayer(Vec3 playerPos, double distToPlayer) {
        attackPhase = AttackPhase.RUNNING_FORWARD;
        Vec3 wantedVel;

        if (distToPlayer > 2.5) {
            double speed = distToPlayer > 7.0 ? 0.46 : 0.34;
            Vec3 dir = playerPos.subtract(pos).normalize();
            wantedVel = new Vec3(dir.x * speed, 0.0, dir.z * speed);
        } else if (distToPlayer < 0.6) {
            double xM = -Math.sin(Math.toRadians(direction)) * 0.04;
            double zM = Math.cos(Math.toRadians(direction)) * 0.04;
            wantedVel = new Vec3(xM, 0.0, zM);
        } else {
            wantedVel = Vec3.ZERO;
            direction += 0.5F;
        }

        smoothVel = lerpVec(smoothVel, wantedVel, 0.16);
        motion = new Vec3(smoothVel.x, motion.y, smoothVel.z);
    }

    private void handleFollowFlying(Vec3 playerPos) {
        Vec3 playerMotion = entity.getDeltaMovement();
        Vec3 behindOffset = playerMotion.horizontalDistance() > 0.02
                ? playerMotion.normalize().scale(-1.2)
                : Vec3.ZERO;
        Vec3 anchor = new Vec3(playerPos.x + behindOffset.x, playerPos.y - 1.6, playerPos.z + behindOffset.z);
        double dist = pos.distanceTo(anchor);

        if (dist > 6.0) {
            pos = lerpVec(pos, anchor, 0.6);
            leashVelY = 0.0;
            motion = Vec3.ZERO;
            smoothVel = Vec3.ZERO;
        } else {
            double hDist = Math.sqrt(
                    (pos.x - anchor.x) * (pos.x - anchor.x) + (pos.z - anchor.z) * (pos.z - anchor.z)
            );
            double tH = hDist < 1.5 ? 0.06 : Mth.clamp(hDist * 0.045, 0.06, 0.18);
            double nx = pos.x + (anchor.x - pos.x) * tH;
            double nz = pos.z + (anchor.z - pos.z) * tH;
            double dy = anchor.y - pos.y;
            leashVelY -= 0.018;
            leashVelY += dy * 0.055;
            leashVelY *= 0.8;
            double ny = pos.y + leashVelY;
            pos = new Vec3(nx, ny, nz);
            motion = Vec3.ZERO;
            smoothVel = Vec3.ZERO;
        }
    }

    private static Vec3 lerpVec(Vec3 from, Vec3 to, double t) {
        return new Vec3(
                from.x + (to.x - from.x) * t,
                from.y + (to.y - from.y) * t,
                from.z + (to.z - from.z) * t
        );
    }

    private void handleRotation() {
        if (attackTarget != null) {
            Vec3 targetPos = attackTarget.position();
            Vec3 toTarget = targetPos.subtract(pos);
            if (toTarget.horizontalDistance() > 0.01) {
                float targetBody = (float) Math.toDegrees(Math.atan2(-toTarget.x, toTarget.z));
                smoothBody = smoothBody + wrapDegrees(targetBody - smoothBody) * 0.35F;
            }
        } else if (motion.x != 0.0 || motion.z != 0.0) {
            float targetBody = (float) Math.toDegrees(Math.atan2(-motion.x, motion.z));
            smoothBody = smoothBody + wrapDegrees(targetBody - smoothBody) * 0.15F;
        }

        Vec3 lookAt;
        if (mc.options != null && mc.options.getCameraType().isFirstPerson()) {
            lookAt = mc.player != null ? mc.player.getEyePosition() : mc.gameRenderer.getMainCamera().position();
        } else {
            lookAt = mc.gameRenderer.getMainCamera().position();
        }

        Vec3 headPos = pos.add(0.0, 0.55, 0.0);
        double dx = lookAt.x - headPos.x;
        double dy = lookAt.y - headPos.y;
        double dz = lookAt.z - headPos.z;

        float worldYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float targetHeadPitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
        float targetHeadYaw = wrapDegrees(smoothBody - worldYaw);
        float yawLimit = lay ? 90.0F : 70.0F;

        targetHeadYaw = Mth.clamp(targetHeadYaw, -yawLimit, yawLimit);
        targetHeadPitch = Mth.clamp(targetHeadPitch, -30.0F, 30.0F);

        smoothHeadYaw = smoothHeadYaw + (targetHeadYaw - smoothHeadYaw) * 0.18F;
        smoothHeadPitch = smoothHeadPitch + (targetHeadPitch - smoothHeadPitch) * 0.18F;
    }

    private void limbTick() {
        prevLimbSwingAmount = limbSwingAmount;
        float f = (float) motion.horizontalDistance() * 4.0F;
        if (f > 1.0F) f = 1.0F;
        limbSwingAmount = limbSwingAmount + (f - limbSwingAmount) * 0.3F;
        limbSwing = limbSwing + limbSwingAmount;
    }

    private Vec3 moveWithCollision(Vec3 current, Vec3 vel) {
        double nx = current.x;
        double ny = current.y;
        double nz = current.z;

        double newY = ny + vel.y;
        if (vel.y < 0.0) {
            double groundY = findGroundBelow(nx, ny, nz, 0.5);
            if (groundY != -999.0 && newY < groundY) {
                newY = groundY;
                motion = new Vec3(motion.x, 0.0, motion.z);
            }
        }
        ny = newY;

        double newX = nx + vel.x;
        if (isSolidBox(newX, ny + 0.01, nz, 0.3)) {
            double stepY = ny + 1.01;
            if (!isSolidBox(newX, stepY + 0.01, nz, 0.3) && !isSolidBox(newX, stepY + 0.5 - 0.01, nz, 0.3)) {
                motion = new Vec3(motion.x, Math.max(motion.y, 0.18), motion.z);
            } else {
                newX = nx;
                motion = new Vec3(0.0, motion.y, motion.z);
            }
        }
        nx = newX;

        double newZ = nz + vel.z;
        if (isSolidBox(nx, ny + 0.01, newZ, 0.3)) {
            double stepY = ny + 1.01;
            if (!isSolidBox(nx, stepY + 0.01, newZ, 0.3) && !isSolidBox(nx, stepY + 0.5 - 0.01, newZ, 0.3)) {
                motion = new Vec3(motion.x, Math.max(motion.y, 0.18), motion.z);
            } else {
                newZ = nz;
                motion = new Vec3(motion.x, motion.y, 0.0);
            }
        }
        nz = newZ;

        double groundSnap = findGroundBelow(nx, ny + 0.3, nz, 0.5);
        if (groundSnap != -999.0 && ny < groundSnap) {
            ny += Math.min(groundSnap - ny, 0.15);
            if (motion.y < 0.0) {
                motion = new Vec3(motion.x, 0.0, motion.z);
            }
        }

        return new Vec3(nx, ny, nz);
    }

    private double findGroundBelow(double x, double y, double z, double height) {
        if (mc.level == null) return -999.0;
        for (double dy = 0.0; dy <= 4.0; dy += 0.5) {
            double checkY = y - dy;
            BlockPos bp = BlockPos.containing(x, checkY - 0.1, z);
            if (!mc.level.getBlockState(bp).getCollisionShape(mc.level, bp).isEmpty()) {
                return bp.getY() + 1.0;
            }
        }
        return -999.0;
    }

    private boolean isSolidBox(double x, double y, double z, double w) {
        if (mc.level == null) return false;
        double[] offsets = {-w, w};
        for (double dx : offsets) {
            for (double dz : offsets) {
                BlockPos bp = BlockPos.containing(x + dx, y, z + dz);
                if (!mc.level.getBlockState(bp).getCollisionShape(mc.level, bp).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static float wrapDegrees(float deg) {
        deg %= 360.0F;
        if (deg >= 180.0F) deg -= 360.0F;
        if (deg < -180.0F) deg += 360.0F;
        return deg;
    }

    public Vec3 getPos(float tickDelta) {
        if (prevPos != null && pos != null) {
            return new Vec3(
                    Mth.lerp(tickDelta, prevPos.x, pos.x),
                    Mth.lerp(tickDelta, prevPos.y, pos.y),
                    Mth.lerp(tickDelta, prevPos.z, pos.z)
            );
        }
        return pos != null ? pos : Vec3.ZERO;
    }

    public Vec3 getPos() {
        return pos != null ? pos : Vec3.ZERO;
    }

    public float getBody()  { return smoothBody; }
    public float getYaw()   { return smoothHeadYaw; }
    public float getPitch() { return smoothHeadPitch; }
    public boolean isLay()  { return lay; }

    public double getVelocityY() { return motion.y; }
    public boolean isBiting() { return isBiting; }

    @Environment(EnvType.CLIENT)
    enum AttackPhase {
        RUNNING_FORWARD,
        RUNNING_BACK
    }
}
