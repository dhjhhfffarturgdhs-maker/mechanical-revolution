package dev.dynamicnature.simulation;

import dev.dynamicnature.util.Maths;

/**
 * Tells the game of a player how far the state of nature has moved on.
 *
 * <p>Usually that is one tick per tick. An overloaded server needs longer for its ticks. The game of the player runs ahead then,
 * and Minecraft sets its clock back once per second. This class follows that clock softly, so that storms slow down with the
 * server instead of running ahead and jumping back.</p>
 */
public final class ServerClock {
    /** So many ticks ahead of the clock the storms stand still, and so many behind they move twice as fast. */
    private static final double SOFTNESS = 20.0;
    /** A pause of up to one minute is made up for at once. Everything beyond that is a clock that was set anew. */
    private static final long LONGEST_PAUSE = 1200L;

    /** The moment the player sees. */
    private long shown;
    /** The part of a tick that is still to come. */
    private double rest;

    /** A new state has come from the server, and it belongs to this moment. */
    public void reset(long gameTime) {
        shown = gameTime;
        rest = 0.0;
    }

    /**
     * Call this once per tick.
     *
     * @param gameTime the clock of the world, as the game of the player knows it
     * @return the number of ticks by which the state has to move on, never less than 0
     */
    public int advance(long gameTime) {
        long behind = gameTime - shown;
        if (Math.abs(behind) > LONGEST_PAUSE) {
            reset(gameTime);
            return 1;
        }
        if (behind > SOFTNESS) {
            reset(gameTime);
            return (int) behind;
        }
        rest += Maths.clamp(1.0 + (behind - 1) / SOFTNESS, 0.0, 2.0);
        int step = (int) rest;
        rest -= step;
        shown += step;
        return step;
    }
}
