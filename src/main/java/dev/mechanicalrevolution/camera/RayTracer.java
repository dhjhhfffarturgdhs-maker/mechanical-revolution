package dev.mechanicalrevolution.camera;

import java.util.List;

/**
 * Finds out what can be seen in a direction by following a ray from block to block. One object is good for one picture; it
 * must not be used by two threads at once.
 */
public final class RayTracer {
	/** How far a camera can see, in blocks. */
	public static final double RANGE = 72;
	/** From here on everything fades into the colour of the horizon. */
	private static final double HAZE = 48;
	private static final int DOWN = 0;
	private static final int UP = 1;
	private static final int NORTH = 2;
	private static final int SOUTH = 3;
	private static final int WEST = 4;
	private static final int EAST = 5;
	private static final int OPAQUE = 0xF0;
	/** How much of the light is left after one block of water. */
	private static final double CLEARNESS = 0.72;
	/** Reach of the lamp with which cameras see at night. */
	private static final double LAMP_RANGE = 28;
	/** Colour of white things in the light of lamps and torches. */
	private static final float[] LAMPLIGHT = {1, 0.88F, 0.7F};
	private static final float LEAST_LIGHT = 0.035F;
	/** How bright living things are for a camera with night vision. */
	private static final float WARMTH = 0.75F;
	/** How bright red, green and blue seem to be. */
	private static final float[] BRIGHTNESS = {0.3F, 0.59F, 0.11F};
	/** Place in the result that says how bright everything would be without the lamp of the camera. */
	static final int NATURAL = 3;

	private final Scenery world;
	private final Ambience ambience;
	private final List<Guest> guests;
	private final boolean nightVision;
	private final Guest.Meeting meeting = new Guest.Meeting();
	private final Guest.Meeting nearest = new Guest.Meeting();
	private final float[] color = new float[NATURAL + 1];
	/** Share of the light that still comes from things further away. */
	private double left;

	/**
	 * @param guests      everything that moves
	 * @param nightVision whether an invisible lamp lights everything that is near
	 */
	public RayTracer(Scenery world, Ambience ambience, List<? extends Guest> guests, boolean nightVision) {
		this.world = world;
		this.ambience = ambience;
		this.guests = List.copyOf(guests);
		this.nightVision = nightVision;
	}

	/**
	 * Follows a ray. The block in which it starts is left out, because that is the camera itself.
	 *
	 * @param dx direction with a length of one block
	 * @return red, green and blue, usually from 0 to 1, and the brightness without night vision. The same field is used for the next ray
	 */
	public float[] trace(double ox, double oy, double oz, double dx, double dy, double dz) {
		color[0] = 0;
		color[1] = 0;
		color[2] = 0;
		color[NATURAL] = 0;
		left = 1;
		double limit = RANGE;
		Guest met = null;

		for (Guest guest : guests) {
			if (guest.meet(ox, oy, oz, dx, dy, dz, limit, meeting)) {
				met = guest;
				limit = meeting.distance;
				nearest.distance = meeting.distance;
				nearest.color = meeting.color;
				nearest.shade = meeting.shade;
				nearest.glow = meeting.glow;
			}
		}

		walk(ox, oy, oz, dx, dy, dz, limit);

		if (left > 0.01) {
			if (met != null) {
				boolean shines = nightVision && met.isWarm();
				add(shines ? warm(nearest.color) : nearest.color | 0xFF000000, nearest.shade, shines ? Math.max(WARMTH * nearest.shade, nearest.glow) : nearest.glow,
						met.light(), nearest.distance, dx, dy, dz);
			} else {
				ambience.addSky(dx, dy, dz, true, left, color);
			}
		}

		return color;
	}

	/** Living things look pale through a camera with night vision. Their eyes stay dark. */
	private static int warm(int color) {
		int result = 0xFF;

		for (int shift = 16; shift >= 0; shift -= 8) {
			int channel = color >> shift & 0xFF;
			result = result << 8 | (channel < 0x24 ? channel : (channel + 2 * 0xFF) / 3);
		}

		return result;
	}

	/** Goes through the grid of the world until nothing behind can be seen any more. */
	private void walk(double ox, double oy, double oz, double dx, double dy, double dz, double limit) {
		int x = (int) Math.floor(ox);
		int y = (int) Math.floor(oy);
		int z = (int) Math.floor(oz);
		int stepX = dx < 0 ? -1 : 1;
		int stepY = dy < 0 ? -1 : 1;
		int stepZ = dz < 0 ? -1 : 1;
		double perX = dx == 0 ? Double.MAX_VALUE : Math.abs(1 / dx);
		double perY = dy == 0 ? Double.MAX_VALUE : Math.abs(1 / dy);
		double perZ = dz == 0 ? Double.MAX_VALUE : Math.abs(1 / dz);
		double nextX = dx == 0 ? Double.MAX_VALUE : (dx < 0 ? ox - x : x + 1 - ox) * perX;
		double nextY = dy == 0 ? Double.MAX_VALUE : (dy < 0 ? oy - y : y + 1 - oy) * perY;
		double nextZ = dz == 0 ? Double.MAX_VALUE : (dz < 0 ? oz - z : z + 1 - oz) * perZ;
		int sectionX = Integer.MIN_VALUE;
		int sectionY = 0;
		int sectionZ = 0;
		boolean empty = false;
		boolean inLiquid = false;

		while (true) {
			int side;
			double entered;

			if (nextX < nextY && nextX < nextZ) {
				entered = nextX;
				nextX += perX;
				x += stepX;
				side = stepX > 0 ? WEST : EAST;
			} else if (nextY < nextZ) {
				entered = nextY;
				nextY += perY;
				y += stepY;
				side = stepY > 0 ? DOWN : UP;
			} else {
				entered = nextZ;
				nextZ += perZ;
				z += stepZ;
				side = stepZ > 0 ? NORTH : SOUTH;
			}

			if (entered >= limit) {
				return;
			}

			if (x >> 4 != sectionX || y >> 4 != sectionY || z >> 4 != sectionZ) {
				sectionX = x >> 4;
				sectionY = y >> 4;
				sectionZ = z >> 4;
				empty = world.isEmpty(sectionX, sectionY, sectionZ);
			}

			Body body = empty ? null : world.body(x, y, z);

			if (body == null) {
				inLiquid = false;
				continue;
			}

			double leaves = Math.min(limit, Math.min(nextX, Math.min(nextY, nextZ)));

			if (body.isLiquid()) {
				dive(body, inLiquid, side, x, y, z, entered, leaves, dx, dy, dz);
				inLiquid = true;
			} else if (body.isCube()) {
				inLiquid = false;
				meetCube(body.side(side), side, x, y, z, ox, oy, oz, dx, dy, dz, entered);
			} else {
				inLiquid = false;
				meetFaces(body.faces(), x, y, z, ox, oy, oz, dx, dy, dz, entered, leaves);
			}

			if (left <= 0.01) {
				return;
			}
		}
	}

	private void meetCube(Face[] faces, int side, int x, int y, int z, double ox, double oy, double oz, double dx, double dy, double dz, double distance) {
		double px = ox + distance * dx - x;
		double py = oy + distance * dy - y;
		double pz = oz + distance * dz - z;

		for (int index = faces.length - 1; index >= 0; index--) {
			int dot = faces[index].color(px, py, pz);

			// Pictures on top of others have holes. The lowest one closes the cube.
			if (dot >>> 24 > 0x20 || index == 0) {
				int light = world.light(side == WEST ? x - 1 : side == EAST ? x + 1 : x, side == DOWN ? y - 1 : side == UP ? y + 1 : y,
						side == NORTH ? z - 1 : side == SOUTH ? z + 1 : z);
				add(dot | 0xFF000000, faces[index].shade(), faces[index].glow(), light, distance, dx, dy, dz);
				return;
			}
		}
	}

	/** Meets the faces of a block one after the other, as long as they have holes or are made of glass. */
	private void meetFaces(Face[] faces, int x, int y, int z, double ox, double oy, double oz, double dx, double dy, double dz, double entered, double leaves) {
		double from = entered - 1.0e-6;

		for (int turn = 0; turn < 4 && Figure.nearest(faces, ox - x, oy - y, oz - z, dx, dy, dz, from, leaves + 1.0e-6, meeting); turn++) {
			add(meeting.color, meeting.shade, meeting.glow, world.light(x, y, z), meeting.distance, dx, dy, dz);
			from = meeting.distance + 1.0e-5;

			if (left <= 0.01) {
				return;
			}
		}
	}

	/** Goes through one block of water. Its surface mirrors a little of the sky. */
	private void dive(Body body, boolean inLiquid, int side, int x, int y, int z, double entered, double leaves, double dx, double dy, double dz) {
		if (!inLiquid && side == UP) {
			double mirror = left * (0.12 + 0.5 * Math.pow(1 + dy, 4));
			ambience.addSky(dx, -dy, dz, true, mirror, color);
			left -= mirror;
		}

		int opacity = (int) Math.round(255 * (1 - Math.pow(CLEARNESS, leaves - entered)));
		add(body.liquidColor() & 0xFFFFFF | opacity << 24, 0.8F, 0, world.light(x, y, z), entered, dx, dy, dz);
	}

	/** Brightness of a colour as people see it. */
	static float brightness(float red, float green, float blue) {
		return BRIGHTNESS[0] * red + BRIGHTNESS[1] * green + BRIGHTNESS[2] * blue;
	}

	private static double curve(int level) {
		double share = level / 15.0;
		return share / (4 - 3 * share);
	}

	/** Puts something in front of everything that is found later. */
	private void add(int dot, float shade, float glow, int light, double distance, double dx, double dy, double dz) {
		int alpha = dot >>> 24;
		double share = alpha >= OPAQUE ? left : left * alpha / 255.0;
		double haze = Math.clamp((distance - HAZE) / (RANGE - HAZE), 0.0, 1.0);
		haze *= haze;

		if (haze > 0) {
			ambience.addSky(dx, Math.clamp(dy, 0.0, 0.1), dz, false, share * haze, color);
		}

		double sky = curve(light >> 4);
		double lamps = curve(light & 0xF);
		double own = nightVision ? 0.55 * Math.pow(Math.max(0, 1 - distance / LAMP_RANGE), 1.5) : 0;
		float[] daylight = ambience.skyLight();

		for (int channel = 0; channel < 3; channel++) {
			double bright = sky * daylight[channel];
			bright += (1 - 0.6 * bright) * lamps * LAMPLIGHT[channel];
			double part = share * (1 - haze) * (dot >> 16 - 8 * channel & 0xFF) / 255.0;
			color[channel] += (float) (part * Math.max(glow, Math.min(1, LEAST_LIGHT + bright + own) * shade));
			color[NATURAL] += (float) (part * Math.max(glow, Math.min(1, LEAST_LIGHT + bright) * shade)) * BRIGHTNESS[channel];
		}

		left -= share;
	}
}
