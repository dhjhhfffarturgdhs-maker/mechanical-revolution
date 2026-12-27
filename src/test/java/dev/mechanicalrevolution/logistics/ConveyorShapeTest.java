package dev.mechanicalrevolution.logistics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ConveyorShapeTest {
	private static void assertPoint(ConveyorShape.Point point, double x, double y, double z) {
		assertEquals(x, point.x(), 1.0e-9);
		assertEquals(y, point.y(), 1.0e-9);
		assertEquals(z, point.z(), 1.0e-9);
	}

	@Test
	void waysStartAndEndAtTheRightSides() {
		assertPoint(ConveyorShape.STRAIGHT.at(0, 0), 0.5, 0.5, 0);
		assertPoint(ConveyorShape.LEFT.at(0, 0), 1, 0.5, 0.5);
		assertPoint(ConveyorShape.RIGHT.at(0, 0), 0, 0.5, 0.5);
		assertPoint(ConveyorShape.RISING.at(0, 0), 0.5, 0.5, 0);
		assertPoint(ConveyorShape.RISING.at(1, 0), 0.5, 1.5, 1);
		assertPoint(ConveyorShape.FALLING.at(0, 0), 0.5, 1.5, 0);

		for (ConveyorShape shape : new ConveyorShape[] {ConveyorShape.STRAIGHT, ConveyorShape.LEFT, ConveyorShape.RIGHT,
				ConveyorShape.FALLING}) {
			assertPoint(shape.at(1, 0), 0.5, 0.5, 1);
		}
	}

	/** The given direction has to match the way the item really takes, and equal steps have to be equally long. */
	@ParameterizedTest
	@EnumSource(ConveyorShape.class)
	void directionFollowsTheWay(ConveyorShape shape) {
		double step = 1.0e-4;

		for (double position = 0.05; position < 1; position += 0.1) {
			ConveyorShape.Point from = shape.at(position - step, 0);
			ConveyorShape.Point to = shape.at(position + step, 0);
			ConveyorShape.Point here = shape.at(position, 0);
			double dx = (to.x() - from.x()) / (2 * step);
			double dy = (to.y() - from.y()) / (2 * step);
			double dz = (to.z() - from.z()) / (2 * step);
			assertEquals(shape.length(), Math.sqrt(dx * dx + dy * dy + dz * dz), 1.0e-3);

			if (!shape.isVertical()) {
				assertEquals(Math.sin(here.turn()) * Math.cos(here.slope()), dx / shape.length(), 1.0e-3);
				assertEquals(Math.sin(here.slope()), dy / shape.length(), 1.0e-3);
				assertEquals(Math.cos(here.turn()) * Math.cos(here.slope()), dz / shape.length(), 1.0e-3);
			}
		}
	}

	/** An item on the left side of the belt stays there. */
	@Test
	void sidesKeepTheirMeaningInCurves() {
		assertPoint(ConveyorShape.LEFT.at(1, 0.2), 0.7, 0.5, 1);
		assertPoint(ConveyorShape.RIGHT.at(1, 0.2), 0.7, 0.5, 1);
		// Coming from the east and moving west, left is south.
		assertPoint(ConveyorShape.LEFT.at(0, 0.2), 1, 0.5, 0.7);
		assertPoint(ConveyorShape.RIGHT.at(0, 0.2), 0, 0.5, 0.3);
	}
}
