package dev.dynamicnature.test;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/** A place from which a picture of the landscape looks good: water in front, trees and hills behind it. */
record Viewpoint(int x, int y, int z, int yaw, double score) {
    private static final int STEP = 4;
    private static final int SIZE = 96;

    String command(int pitch) {
        return "tp @a " + (x + 0.5) + " " + y + " " + (z + 0.5) + " " + yaw + " " + pitch;
    }

    /** A place on the ground straight ahead, for commands. */
    String ahead(double distance) {
        double angle = Math.toRadians(yaw);
        return (x - Math.sin(angle) * distance) + " " + y + " " + (z + Math.cos(angle) * distance);
    }

    /** Stays here and turns to another place. */
    String lookingAt(double otherX, double otherZ, int pitch) {
        double angle = Math.toDegrees(Math.atan2(x + 0.5 - otherX, otherZ - z - 0.5));
        return "tp @a " + (x + 0.5) + " " + y + " " + (z + 0.5) + " " + angle + " " + pitch;
    }

    /** What is known about the land around the start, one number for every square of 4 x 4 blocks. */
    static final class Map {
        private final int startX;
        private final int startZ;
        private final int[][] ground = new int[SIZE][SIZE];
        private final boolean[][] water = new boolean[SIZE][SIZE];
        private final boolean[][] trees = new boolean[SIZE][SIZE];

        Map(int middleX, int middleZ) {
            startX = middleX - SIZE * STEP / 2;
            startZ = middleZ - SIZE * STEP / 2;
        }

        int rows() {
            return SIZE;
        }

        /** Looks at one row of the map. The land is created if it does not exist yet. */
        void survey(ServerLevel level, int row) {
            for (int column = 0; column < SIZE; column++) {
                int x = startX + column * STEP;
                int z = startZ + row * STEP;
                level.getChunk(x >> 4, z >> 4);
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                int withoutLeaves = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                ground[row][column] = withoutLeaves;
                trees[row][column] = top - withoutLeaves > 2;
                water[row][column] = !level.getFluidState(new BlockPos(x, withoutLeaves - 1, z)).isEmpty();
            }
        }

        private Viewpoint judge(int row, int column, int yaw) {
            double looksX = -Math.sin(Math.toRadians(yaw));
            double looksZ = Math.cos(Math.toRadians(yaw));
            int here = ground[row][column];
            int seen = 0;
            int wet = 0;
            int near = 0;
            int nearWet = 0;
            int green = 0;
            int highest = here;
            boolean blocked = false;
            for (int r = 0; r < SIZE; r++) {
                for (int c = 0; c < SIZE; c++) {
                    double dx = (c - column) * STEP;
                    double dz = (r - row) * STEP;
                    double distance = Math.hypot(dx, dz);
                    if (distance < 3.0 || distance > 95.0) continue;
                    double straight = (dx * looksX + dz * looksZ) / distance;
                    if (distance < 9.0 && (trees[r][c] || straight > 0.6 && ground[r][c] > here + 1)) blocked = true;
                    if (straight < 0.72) continue;
                    seen++;
                    if (water[r][c]) wet++;
                    if (trees[r][c]) green++;
                    if (distance < 34.0) {
                        near++;
                        if (water[r][c]) nearWet++;
                    }
                    if (distance > 25.0) highest = Math.max(highest, ground[r][c]);
                }
            }
            if (blocked || seen == 0 || near == 0 || water[row][column]) return new Viewpoint(0, 0, 0, yaw, -1.0);
            double score = Math.min(0.55, nearWet / (double) near) * 3.0 + Math.min(0.30, green / (double) seen) * 4.0
                    + Math.min(30, highest - here) / 30.0 - Math.max(0.0, wet / (double) seen - 0.6) * 3.0;
            return new Viewpoint(startX + column * STEP, here, startZ + row * STEP, yaw, score);
        }

        /** The best places that look into about this direction, far away from each other. */
        List<Viewpoint> best(int yaw, int tolerance, int count) {
            List<Viewpoint> all = new ArrayList<>();
            for (int row = 26; row < SIZE - 26; row++) {
                for (int column = 26; column < SIZE - 26; column++) {
                    for (int turn = -tolerance; turn <= tolerance; turn += 15) all.add(judge(row, column, yaw + turn));
                }
            }
            all.removeIf(one -> one.score < 0.0);
            all.sort((a, b) -> Double.compare(b.score, a.score));
            List<Viewpoint> chosen = new ArrayList<>();
            for (Viewpoint one : all) {
                if (chosen.size() == count) break;
                if (chosen.stream().allMatch(other -> Math.hypot(one.x - other.x, one.z - other.z) > 30.0)) chosen.add(one);
            }
            return chosen;
        }
    }
}
