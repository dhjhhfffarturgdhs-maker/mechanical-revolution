package dev.mechanicalrevolution.camera;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Simple figures for everything that lives. They only have to be told apart on a small picture. */
public final class Creatures {
	/** How a creature is built. */
	private enum Build {
		UPRIGHT, NO_ARMS, FOUR_LEGS, MANY_LEGS, LUMP, FLYING, SWIMMING, THING
	}

	/** Colours of head, body and legs. */
	private record Look(Build build, int head, int body, int legs) {
	}

	private static final int EYES = 0xFF1C1C20;
	private static final int HEAD_DOTS = 8;
	private static final Map<String, Look> LOOKS = new HashMap<>();

	static {
		look(Build.UPRIGHT, 0xC99A7C, 0x3F6FA8, 0x39435C, "player", "mannequin");
		look(Build.UPRIGHT, 0xC08D72, 0x6B4A36, 0x5A3E2E, "villager");
		look(Build.UPRIGHT, 0xC08D72, 0x3A5C8C, 0x7A3030, "wandering_trader");
		look(Build.UPRIGHT, 0xA9A79F, 0x3C4148, 0x2C3036, "pillager", "vindicator", "evoker", "illusioner");
		look(Build.UPRIGHT, 0xB4A08C, 0x3A2A48, 0x2E2238, "witch");
		look(Build.UPRIGHT, 0x6D9A58, 0x3C7378, 0x3F3F70, "zombie", "drowned", "zombie_villager", "giant");
		look(Build.UPRIGHT, 0xA88F63, 0x8A7450, 0x7B6748, "husk");
		look(Build.UPRIGHT, 0xD39A88, 0x7C5A3A, 0x5E4630, "piglin", "piglin_brute", "zombified_piglin");
		look(Build.UPRIGHT, 0xCFCFCB, 0xB5B5B0, 0xA4A49F, "skeleton", "stray", "bogged", "parched");
		look(Build.UPRIGHT, 0x3A3A3C, 0x2E2E30, 0x28282A, "wither_skeleton", "wither");
		look(Build.UPRIGHT, 0x1E1E24, 0x17171C, 0x17171C, "enderman");
		look(Build.UPRIGHT, 0xD4CFC6, 0xC6C0B6, 0xB4AEA4, "iron_golem", "snow_golem");
		look(Build.UPRIGHT, 0xC47C50, 0xB56E44, 0xA9643E, "copper_golem");
		look(Build.UPRIGHT, 0x17424A, 0x123840, 0x0F3037, "warden");
		look(Build.UPRIGHT, 0xE2B93A, 0xC98E22, 0x8A5A18, "blaze", "breeze");
		look(Build.UPRIGHT, 0xD8B06A, 0xA8693C, 0x8E5733, "armor_stand");
		look(Build.NO_ARMS, 0x74B565, 0x67A659, 0x5A944E, "creeper");
		look(Build.FOUR_LEGS, 0xE9A3A0, 0xE79A97, 0xDB8D8B, "pig");
		look(Build.FOUR_LEGS, 0x5A4030, 0x4B3527, 0x43302A, "cow", "mooshroom");
		look(Build.FOUR_LEGS, 0xC9A992, 0xE8E6E1, 0xBFA48E, "sheep");
		look(Build.FOUR_LEGS, 0xD9D5CC, 0xCFCABF, 0xB8B2A6, "goat", "wolf", "polar_bear", "llama", "trader_llama");
		look(Build.FOUR_LEGS, 0x7B5434, 0x7B5434, 0x4A3322, "horse", "donkey", "mule", "camel", "zombie_horse", "skeleton_horse", "camel_husk");
		look(Build.FOUR_LEGS, 0xD07A35, 0xD07A35, 0x4B3A32, "fox", "cat", "ocelot");
		look(Build.FOUR_LEGS, 0xE6E4DE, 0xD9D6CE, 0x2B2B2D, "panda");
		look(Build.FOUR_LEGS, 0xA98A64, 0xA08260, 0x8D7254, "rabbit", "armadillo", "sniffer");
		look(Build.FOUR_LEGS, 0x9C5B48, 0x8E5040, 0x7A4538, "hoglin", "zoglin", "ravager", "strider");
		look(Build.MANY_LEGS, 0x3A332E, 0x2F2A27, 0x262220, "spider", "cave_spider", "silverfish", "endermite");
		look(Build.LUMP, 0x6FB45E, 0x6FB45E, 0x6FB45E, "slime");
		look(Build.LUMP, 0x5A2A16, 0x5A2A16, 0x5A2A16, "magma_cube");
		look(Build.LUMP, 0x9A6F9A, 0x8E638E, 0x8E638E, "shulker");
		look(Build.LUMP, 0xE9E9E9, 0xE4E4E4, 0xE4E4E4, "ghast", "happy_ghast");
		look(Build.FLYING, 0xEDEDEA, 0xE6E6E2, 0xE0A93A, "chicken");
		look(Build.FLYING, 0xD84030, 0xD84030, 0x3C6CD0, "parrot");
		look(Build.FLYING, 0xE9B93C, 0xE0AC34, 0xD8E6EE, "bee");
		look(Build.FLYING, 0x3F342E, 0x352C27, 0x2C2521, "bat");
		look(Build.FLYING, 0x8FB4D8, 0x88ABCE, 0xB9CFE4, "vex", "allay");
		look(Build.FLYING, 0x4A5A8C, 0x44527E, 0x3C486E, "phantom", "ender_dragon");
		look(Build.SWIMMING, 0xB49A78, 0xA98F6E, 0xA98F6E, "cod", "pufferfish", "turtle");
		look(Build.SWIMMING, 0xB5503C, 0xA94A38, 0xA94A38, "salmon", "tropical_fish");
		look(Build.SWIMMING, 0x8FA0B2, 0x8797A8, 0x8797A8, "dolphin", "nautilus", "zombie_nautilus");
		look(Build.SWIMMING, 0x47617A, 0x3E566C, 0x3E566C, "squid", "glow_squid", "tadpole");
		look(Build.SWIMMING, 0xE7A8C0, 0xE39DB8, 0xE39DB8, "axolotl", "frog");
		look(Build.SWIMMING, 0x6D9A88, 0x628C7B, 0x628C7B, "guardian", "elder_guardian");
	}

	private Creatures() {
	}

	private static void look(Build build, int head, int body, int legs, String... names) {
		for (String name : names) {
			LOOKS.put(name, new Look(build, head | 0xFF000000, body | 0xFF000000, legs | 0xFF000000));
		}
	}

	/**
	 * Builds a figure.
	 *
	 * @param name   name of the kind of creature without its namespace. Unknown ones get a shape that fits their size
	 * @param living whether it is a creature and not a boat or something that lies around
	 * @param stride angle of its legs in radians, 0 while it stands still
	 */
	public static Figure figure(String name, boolean living, double width, double height, double x, double y, double z, double yaw, double stride, int light) {
		Look look = LOOKS.get(name);

		if (look == null) {
			int color = 0xFF000000 | Math.floorMod(name.hashCode() * 0x9E3779B9, 0x9F9F9F) + 0x303030;
			Build build = !living ? Build.THING : height > 1.25 * width ? Build.UPRIGHT : Build.FOUR_LEGS;
			look = new Look(build, color, color, color);
		}

		List<Face> faces = new ArrayList<>();
		double reach = width;

		switch (look.build) {
			case UPRIGHT -> upright(faces, look, height, stride, true);
			case NO_ARMS -> upright(faces, look, height, stride, false);
			case FOUR_LEGS -> reach = animal(faces, look, width, height, stride);
			case MANY_LEGS -> crawler(faces, look, width, height, stride);
			case FLYING -> bird(faces, look, width, height, stride);
			case SWIMMING -> {
				box(faces, -0.25 * width, 0.1 * height, -0.5 * width, 0.25 * width, 0.9 * height, 0.6 * width, look.body);
				head(faces, 0, 0.5 * height, 0.7 * width, 0.4 * width, look.head);
			}
			case LUMP -> head(faces, 0, 0.5 * height, 0, height, look.head);
			case THING -> box(faces, -0.5 * width, 0, -0.5 * width, 0.5 * width, height, 0.5 * width, look.body);
		}

		return new Figure(faces, height, Math.max(reach, 0.3 * height), x, y, z, yaw, light, living);
	}

	private static void box(List<Face> faces, double x0, double y0, double z0, double x1, double y1, double z1, int color) {
		limb(faces, x0, y0, z0, x1, y1, z1, color, 0, 0, 0);
	}

	/** A box that is turned around an axle from left to right. */
	private static void limb(List<Face> faces, double x0, double y0, double z0, double x1, double y1, double z1, int color, double axleY, double axleZ, double angle) {
		double[] box = {x0, y0, z0, x1, y1, z1};
		Raster raster = Raster.of(color);

		for (int side = 0; side < 6; side++) {
			faces.add(angle == 0 ? Face.side(side, box, raster, -1, 0) : Face.turnedSide(side, box, raster, axleY, axleZ, angle));
		}
	}

	/** A cube with two eyes on its front. */
	private static void head(List<Face> faces, double x, double y, double z, double size, int color) {
		double half = size / 2;
		double[] box = {x - half, y - half, z - half, x + half, y + half, z + half};
		int[] dots = new int[HEAD_DOTS * HEAD_DOTS];

		for (int i = 0; i < dots.length; i++) {
			int row = i / HEAD_DOTS;
			int column = i % HEAD_DOTS;
			dots[i] = (row == 3 || row == 4) && (column == 1 || column == 2 || column == 5 || column == 6) ? EYES : color;
		}

		Raster front = new Raster(HEAD_DOTS, HEAD_DOTS, dots);
		Raster plain = Raster.of(color);

		for (int side = 0; side < 6; side++) {
			faces.add(Face.side(side, box, side == 3 ? front : plain, -1, 0));
		}
	}

	private static void upright(List<Face> faces, Look look, double height, double stride, boolean arms) {
		double unit = height / 32;
		double hip = 12 * unit;
		double shoulder = 24 * unit;
		limb(faces, 0.2 * unit, 0, -2 * unit, 4 * unit, hip, 2 * unit, look.legs, hip, 0, stride);
		limb(faces, -4 * unit, 0, -2 * unit, -0.2 * unit, hip, 2 * unit, look.legs, hip, 0, -stride);
		box(faces, -4 * unit, hip, -2 * unit, 4 * unit, shoulder, 2 * unit, look.body);

		if (arms) {
			limb(faces, 4.2 * unit, hip, -1.8 * unit, 7.6 * unit, shoulder, 1.8 * unit, look.body, shoulder, 0, -stride);
			limb(faces, -7.6 * unit, hip, -1.8 * unit, -4.2 * unit, shoulder, 1.8 * unit, look.body, shoulder, 0, stride);
		}

		head(faces, 0, shoulder + 4 * unit, 0, 8 * unit, look.head);
	}

	/** Returns how far the animal reaches from its middle. */
	private static double animal(List<Face> faces, Look look, double width, double height, double stride) {
		double leg = 0.42 * height;
		double back = 0.86 * height;
		double half = 0.36 * width;
		double length = 0.62 * width;
		double thick = 0.13 * width;
		box(faces, -half, leg, -length, half, back, length, look.body);

		for (int corner = 0; corner < 4; corner++) {
			double x = (corner & 1) == 0 ? -half + thick : half - thick;
			double z = (corner & 2) == 0 ? -length + thick : length - thick;
			limb(faces, x - thick, 0, z - thick, x + thick, leg, z + thick, look.legs, leg, z, corner == 0 || corner == 3 ? stride : -stride);
		}

		double size = Math.min(0.55 * width, 0.45 * height);
		head(faces, 0, height - size / 2, length + 0.3 * size, size, look.head);
		return length + size;
	}

	private static void crawler(List<Face> faces, Look look, double width, double height, double stride) {
		box(faces, -0.28 * width, 0.3 * height, -0.5 * width, 0.28 * width, height, 0.1 * width, look.body);
		head(faces, 0, 0.55 * height, 0.28 * width, 0.36 * width, look.head);

		for (int pair = 0; pair < 4; pair++) {
			double z = (0.2 - 0.14 * pair + (pair % 2 == 0 ? 0.03 : -0.03) * Math.signum(stride)) * width;
			box(faces, -0.7 * width, 0.05 * height, z - 0.03 * width, 0.7 * width, 0.4 * height, z + 0.03 * width, look.legs);
		}
	}

	private static void bird(List<Face> faces, Look look, double width, double height, double stride) {
		box(faces, -0.3 * width, 0.25 * height, -0.45 * width, 0.3 * width, 0.7 * height, 0.35 * width, look.body);
		box(faces, -0.2 * width, 0, -0.05 * width, 0.2 * width, 0.25 * height, 0.05 * width, look.legs);
		double lift = 0.12 * height * Math.signum(stride);
		box(faces, -0.7 * width, 0.5 * height + lift, -0.3 * width, -0.3 * width, 0.56 * height + lift, 0.2 * width, look.legs);
		box(faces, 0.3 * width, 0.5 * height + lift, -0.3 * width, 0.7 * width, 0.56 * height + lift, 0.2 * width, look.legs);
		head(faces, 0, 0.8 * height, 0.35 * width, 0.4 * height, look.head);
	}
}
