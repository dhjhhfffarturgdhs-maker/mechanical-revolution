package dev.dynamicnature.environment;

/**
 * The settings for everything that changes blocks or moves things in the world.
 *
 * @param snowAccumulation  whether falling snow piles up
 * @param maxSnowLayers     highest pile, 1 to 8 (8 is a full block)
 * @param snowMelting       whether warm weather removes snow again
 * @param waterFreezing     whether open water freezes in hard frost
 * @param iceMelting        whether warm weather melts that ice again
 * @param windMovesEntities whether strong wind pushes players, animals and items
 * @param stormsBreakPlants whether the strongest storms tear leaves, grass and flowers away
 */
public record EnvironmentRules(
        boolean snowAccumulation, int maxSnowLayers, boolean snowMelting, boolean waterFreezing, boolean iceMelting,
        boolean windMovesEntities, boolean stormsBreakPlants) {
    public static final EnvironmentRules DEFAULT = new EnvironmentRules(true, 5, true, true, true, true, true);
}
