package dev.darkvisuals.client.util.models;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Random, world-anchored sampling. Moving the camera never rerolls an existing pumpkin. */
public final class PumpkinScatter {
    private static final int CELL_SIZE = 7;

    private PumpkinScatter() {}

    public record Candidate(int x, int z, float yaw, float scale, boolean lantern) {}

    public static List<Candidate> sample(int centerX, int centerZ, int radius, float density, long seed) {
        List<Candidate> result = new ArrayList<>();
        if (radius <= 0 || density <= 0 || !Float.isFinite(density)) return result;
        int minX = Math.floorDiv(centerX - radius, CELL_SIZE);
        int maxX = Math.floorDiv(centerX + radius, CELL_SIZE);
        int minZ = Math.floorDiv(centerZ - radius, CELL_SIZE);
        int maxZ = Math.floorDiv(centerZ + radius, CELL_SIZE);
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                long salt = seed ^ (cx * 341873128712L) ^ (cz * 132897987541L);
                salt = (salt ^ (salt >>> 30)) * 0xBF58476D1CE4E5B9L;
                salt = (salt ^ (salt >>> 27)) * 0x94D049BB133111EBL;
                Random random = new Random(salt ^ (salt >>> 31));
                if (random.nextFloat() >= Math.min(1f, density)) continue;
                // Padding leaves room between neighbours without a visible regular lattice.
                int x = cx * CELL_SIZE + 1 + random.nextInt(CELL_SIZE - 2);
                int z = cz * CELL_SIZE + 1 + random.nextInt(CELL_SIZE - 2);
                double dx = x + 0.5 - centerX, dz = z + 0.5 - centerZ;
                if (dx * dx + dz * dz > (double) radius * radius) continue;
                result.add(new Candidate(x, z, random.nextFloat() * 360f,
                        0.55f + random.nextFloat() * 0.34f, random.nextFloat() < 0.38f));
            }
        }
        return result;
    }
}
