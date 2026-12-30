package dev.dynamicnature.tornado;

import java.util.Locale;

/**
 * The tornado settings.
 *
 * @param enabled         whether tornadoes may form by themselves
 * @param maxActive       most tornadoes at the same time in one dimension
 * @param destruction     what a tornado may break
 * @param blocksPerTick   most blocks one tornado checks per tick, the brake for the server load
 * @param flyingBlocks    most torn-out blocks that fly through the air as real entities at the same time
 * @param liftEntities    whether animals, monsters and items are pulled in
 * @param liftPlayers     whether players are pulled in
 * @param damage          multiplies the damage to living things in the core
 * @param safeSpawnRadius blocks around the world spawn that tornadoes never damage
 */
public record TornadoRules(
        boolean enabled, int maxActive, Destruction destruction, int blocksPerTick, int flyingBlocks,
        boolean liftEntities, boolean liftPlayers, double damage, int safeSpawnRadius) {
    public static final TornadoRules DEFAULT = new TornadoRules(true, 1, Destruction.PLANTS, 24, 40, true, true, 1.0, 64);

    /** What a tornado may break. */
    public enum Destruction {
        /** Nothing at all. */
        NONE,
        /** Leaves, grass, flowers, crops, snow. Buildings stay. */
        PLANTS,
        /** Everything the wind is strong enough for, also buildings. */
        EVERYTHING;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
