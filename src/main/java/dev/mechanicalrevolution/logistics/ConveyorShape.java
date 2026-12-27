package dev.mechanicalrevolution.logistics;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;

/** The ways a conveyor can lead through its block. All coordinates are for a belt that runs south (towards positive z). */
public enum ConveyorShape implements StringRepresentable {
	STRAIGHT(1.0),
	/** Items come from the left and leave to the front. */
	LEFT(Math.PI / 4),
	RIGHT(Math.PI / 4),
	/** Leaves one block higher. */
	RISING(Math.sqrt(2)),
	/** Enters one block higher. */
	FALLING(Math.sqrt(2)),
	/** Straight up inside a shaft. */
	LIFT(1.0),
	/** Straight down inside a shaft. */
	DROP(1.0);

	/** Height of the belt above the floor. */
	public static final double SURFACE = 0.5;

	/** A place inside the block with the direction of travel: turn around the vertical axis and slope, both in radians. */
	public record Point(double x, double y, double z, double turn, double slope) {
	}

	private final double length;

	ConveyorShape(double length) {
		this.length = length;
	}

	/** Length of the way through the block in blocks. */
	public double length() {
		return length;
	}

	public boolean isVertical() {
		return this == LIFT || this == DROP;
	}

	public boolean isCurve() {
		return this == LEFT || this == RIGHT;
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** The next shape when a player turns the wrench. Curves are chosen automatically and count as straight. */
	public ConveyorShape next() {
		return switch (this) {
			case STRAIGHT, LEFT, RIGHT -> RISING;
			case RISING -> FALLING;
			case FALLING -> LIFT;
			case LIFT -> DROP;
			case DROP -> STRAIGHT;
		};
	}

	/**
	 * Where something on the belt is.
	 *
	 * @param position from 0 at the entry to 1 at the exit
	 * @param side     distance from the middle of the belt, positive to the left
	 */
	public Point at(double position, double side) {
		return switch (this) {
			// Looking south, left is east, which is the positive x direction.
			case STRAIGHT -> new Point(0.5 + side, SURFACE, position, 0, 0);
			case LEFT -> curve(position, side, 1);
			case RIGHT -> curve(position, side, -1);
			case RISING -> new Point(0.5 + side, SURFACE + position, position, 0, Math.PI / 4);
			case FALLING -> new Point(0.5 + side, SURFACE + 1 - position, position, 0, -Math.PI / 4);
			case LIFT -> new Point(0.5 + side, position, 0.5, 0, 0);
			case DROP -> new Point(0.5 + side, 1 - position, 0.5, 0, 0);
		};
	}

	/** A quarter circle around the corner between entry and exit. {@code hand} is 1 when items come from the left. */
	private static Point curve(double position, double side, int hand) {
		double angle = position * Math.PI / 2;
		// The left edge of the belt is closer to the corner when items come from the left.
		double radius = 0.5 - side * hand;
		double x = 0.5 + hand * (0.5 - radius * Math.sin(angle));
		return new Point(x, SURFACE, 1 - radius * Math.cos(angle), -hand * (Math.PI / 2 - angle), 0);
	}
}
