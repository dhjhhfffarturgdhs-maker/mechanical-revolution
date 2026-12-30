package dev.dynamicnature.storms;

import dev.dynamicnature.util.Maths;
import java.util.random.RandomGenerator;

/** Answers when and where lightning strikes. The game part that creates the bolt is {@link LightningDirector}. */
public final class LightningModel {
    private static final double MOST_STRIKES_PER_MINUTE = 16.0;
    private static final double NEAREST = 18.0;
    private static final double FARTHEST = 150.0;

    private LightningModel() {}

    /**
     * @param thunder    lightning activity at this place, 0 to 1
     * @param multiplier the setting from the config
     */
    public static double strikesPerMinute(double thunder, double multiplier) {
        if (thunder <= 0.05) return 0.0;
        return MOST_STRIKES_PER_MINUTE * Math.pow(thunder, 1.6) * Math.max(0.0, multiplier);
    }

    /** Whether a bolt strikes within the next seconds. Call it regularly with the time since the last call. */
    public static boolean strikes(double thunder, double multiplier, double seconds, RandomGenerator random) {
        return random.nextDouble() < strikesPerMinute(thunder, multiplier) * seconds / 60.0;
    }

    /**
     * Distance of a strike from the player. Most bolts strike far away: you see the flash first and hear the thunder
     * later. Close hits are rare, so they stay frightening.
     */
    public static double distance(RandomGenerator random) {
        return Maths.lerp(Math.sqrt(random.nextDouble()), NEAREST, FARTHEST);
    }
}
