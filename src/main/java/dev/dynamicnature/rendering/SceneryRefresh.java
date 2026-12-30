package dev.dynamicnature.rendering;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.environment.PlantBend;
import dev.dynamicnature.weather.WeatherSample;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Has the landscape drawn again when leaves change their colour or plants lean differently.
 *
 * <p>Minecraft stores colours and shapes in the finished chunks. If all chunks were redrawn at once, the game would
 * stutter. So a {@link Walk} goes around the player in growing squares and marks only a few chunk sections per tick.</p>
 */
final class SceneryRefresh {
    private static final int COLOR_INTERVAL = 40;
    /** Shortest time in ticks between two changes of leaning plants. */
    private static final int BEND_INTERVAL = 200;
    /** Farther away nobody can see how a plant leans. In chunks. */
    private static final int BEND_RADIUS = 6;

    private final Walk colors = new Walk();
    private final Walk plants = new Walk();
    private int ticks;

    void tick(Minecraft minecraft, ClientLevel level) {
        if (ticks % COLOR_INTERVAL == 0) checkColors(minecraft, level);
        if (ticks % BEND_INTERVAL == 0) checkWind(minecraft);
        ticks++;

        int budget = ClientSettings.get().recolorPerTick();
        while (budget > 0 && plants.isUnfinished()) budget -= plants.nextChunk(minecraft, level);
        while (budget > 0 && colors.isUnfinished()) budget -= colors.nextChunk(minecraft, level);
    }

    /** Forgets the old world. The chunks of a new world are built in the right way anyway. */
    void reset() {
        ticks = 0;
        colors.stop();
        plants.stop();
        SeasonalFoliage.setPaint(SeasonalFoliage.Paint.NONE);
        LeaningPlant.setBend(PlantBend.UPRIGHT);
    }

    private void checkColors(Minecraft minecraft, ClientLevel level) {
        SeasonalFoliage.Paint wanted = SeasonalFoliage.wanted();
        if (wanted.equals(SeasonalFoliage.paint())) return;
        SeasonalFoliage.setPaint(wanted);
        level.clearTintCaches();
        colors.start(minecraft, minecraft.options.getEffectiveRenderDistance() + 1);
    }

    private void checkWind(Minecraft minecraft) {
        PlantBend wanted = PlantBend.UPRIGHT;
        if (ClientNature.get().isActive() && ClientSettings.get().leaningPlants()) {
            WeatherSample sample = ClientNature.get().sample();
            wanted = PlantBend.of(sample.windSpeed(), sample.windAngle());
        }
        if (wanted.equals(LeaningPlant.bend())) return;
        LeaningPlant.setBend(wanted);
        plants.start(minecraft, BEND_RADIUS);
    }

    /** Visits the chunks around the place where the player was at the start, the nearest ones first. */
    private static final class Walk {
        /** Sections are 16 blocks high. Trees rarely reach further than this from the ground. */
        private static final int BLOCKS_BELOW = 20;
        private static final int BLOCKS_ABOVE = 6;

        private int centerX;
        private int centerZ;
        private int ring;
        private int step;
        private int lastRing = -1;

        void start(Minecraft minecraft, int radius) {
            centerX = minecraft.player.getBlockX() >> 4;
            centerZ = minecraft.player.getBlockZ() >> 4;
            lastRing = radius;
            ring = 0;
            step = 0;
        }

        void stop() {
            ring = 0;
            lastRing = -1;
        }

        boolean isUnfinished() {
            return ring <= lastRing;
        }

        /** @return how many sections were marked */
        int nextChunk(Minecraft minecraft, ClientLevel level) {
            int side = ring * 2;
            int offsetX;
            int offsetZ;
            if (ring == 0) {
                offsetX = 0;
                offsetZ = 0;
            } else {
                // The ring is a square; "step" walks along its four sides.
                int along = step % side - ring;
                switch (step / side) {
                    case 0 -> { offsetX = along; offsetZ = -ring; }
                    case 1 -> { offsetX = ring; offsetZ = along; }
                    case 2 -> { offsetX = -along; offsetZ = ring; }
                    default -> { offsetX = -ring; offsetZ = -along; }
                }
            }
            if (++step >= Math.max(1, side * 4)) {
                step = 0;
                ring++;
            }
            return mark(minecraft, level, centerX + offsetX, centerZ + offsetZ);
        }

        private static int mark(Minecraft minecraft, ClientLevel level, int chunkX, int chunkZ) {
            if (!level.hasChunk(chunkX, chunkZ)) return 0;
            int lowest = Integer.MAX_VALUE;
            int highest = Integer.MIN_VALUE;
            // Nine samples are enough to know the height of the ground and the trees of a chunk.
            for (int x = 1; x < 16; x += 7) {
                for (int z = 1; z < 16; z += 7) {
                    int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (chunkX << 4) + x, (chunkZ << 4) + z);
                    lowest = Math.min(lowest, height);
                    highest = Math.max(highest, height);
                }
            }
            int from = Math.max(level.getMinY(), lowest - BLOCKS_BELOW) >> 4;
            int to = (highest + BLOCKS_ABOVE) >> 4;
            for (int section = from; section <= to; section++) minecraft.levelRenderer.setSectionDirty(chunkX, section, chunkZ);
            return Math.max(1, to - from + 1);
        }
    }
}
