package dev.mechanicalrevolution.registry;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import dev.mechanicalrevolution.MechanicalRevolution;

/**
 * Achievements for something a player does. All others only ask what he owns, so the data files alone decide about them.
 */
public enum Deed {
	/** Stays in the air for a while. */
	FLIGHT("first_flight"),
	/** Comes down in one piece after a longer flight. */
	LANDING("soft_landing"),
	/** Drives fast on wheels for a while. */
	DRIVE("road_trip"),
	/** Sits in a train that finds its station alone. */
	TRAIN("train_arrives"),
	/** Orders goods from a warehouse. */
	ORDER("first_order"),
	/** Gets thrown by a catapult. */
	CATAPULT("human_cannonball");

	/** Name of the only criterion in the files of these achievements. */
	private static final String CRITERION = "done";

	private final String achievement;

	Deed(String achievement) {
		this.achievement = achievement;
	}

	/** Does nothing if the player already has it, or if a data pack has removed it. */
	public void award(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		AdvancementHolder holder = server == null ? null : server.getAdvancements().get(MechanicalRevolution.id(achievement));

		if (holder != null) {
			player.getAdvancements().award(holder, CRITERION);
		}
	}
}
