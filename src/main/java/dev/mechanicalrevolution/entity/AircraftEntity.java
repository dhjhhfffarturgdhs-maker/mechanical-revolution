package dev.mechanicalrevolution.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.aviation.AircraftPlan;
import dev.mechanicalrevolution.aviation.Blueprint;
import dev.mechanicalrevolution.aviation.LevelTerrain;
import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.aviation.PilotKeys;
import dev.mechanicalrevolution.aviation.PilotLevers;
import dev.mechanicalrevolution.aviation.PreflightCheck;
import dev.mechanicalrevolution.blockentity.aviation.AircraftPartBlockEntity;
import dev.mechanicalrevolution.blockentity.fluid.TankBlockEntity;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.fluid.ModFluids;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.motion.StructureAssembler;
import dev.mechanicalrevolution.motion.StructureRotation;
import dev.mechanicalrevolution.network.AircraftPayloads;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.physics.Aircraft;
import dev.mechanicalrevolution.physics.AircraftDesign;
import dev.mechanicalrevolution.physics.FlightControls;
import dev.mechanicalrevolution.physics.FlightTelemetry;
import dev.mechanicalrevolution.physics.PowerPlant;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.power.CombustionEngine;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModEntities;
import dev.mechanicalrevolution.registry.ModSounds;

/**
 * A vehicle built by a player: an aircraft, a boat or something on wheels. The server moves it with the full simulation, the
 * players see a smoothed copy that arrives a moment later.
 */
public class AircraftEntity extends FrameEntity {
	private static final String MESSAGE = "message." + MechanicalRevolution.MOD_ID + ".aircraft.";
	private static final double TICK = RotationUnits.TICK_SECONDS;
	/** A parked aircraft without a pilot stops calculating after this time. */
	private static final int REST_AFTER = 40;
	private static final double SAFE_SPEED = 4.0;
	/** Faster blades would seem to stand still or to run backwards on the screen. */
	private static final double FASTEST_BLADES = 28.0;
	private static final double WHEEL_RADIUS = 3.5 / 16;
	private static final double DRIVE_WHEEL_RADIUS = 0.5;

	private final PilotLevers levers = new PilotLevers();
	private @Nullable AircraftPlan plan;
	private boolean assist = true;

	// Server
	private @Nullable Aircraft aircraft;
	private PilotKeys keys = PilotKeys.NONE;
	private int restTicks;
	/** A pilot who has left the game in mid-air finds the aircraft where it was. */
	private @Nullable UUID awaitedPilot;

	// Players
	private AircraftPayloads.@Nullable State state;
	private int stateAge;

	public AircraftEntity(EntityType<? extends AircraftEntity> type, Level level) {
		super(type, level);
	}

	// Building and parking

	private static StructureAssembler.Outcome collect(ServerLevel level, BlockPos cockpit) {
		int limit = (int) ServerConfig.get().get(ServerConfig.Option.MAX_AIRCRAFT_BLOCKS);
		return StructureAssembler.collect(level, cockpit, cockpit, limit);
	}

	private static void tell(Player player, String key, Object... values) {
		player.displayClientMessage(Component.translatable(MESSAGE + key, values), true);
	}

	/** Looks over the blocks around a cockpit and shows the player what the aircraft would be able to do. */
	public static void examine(ServerPlayer player, BlockPos cockpit) {
		StructureAssembler.Outcome outcome = collect(player.level(), cockpit);
		AircraftPlan plan = outcome.structure() == null ? null : AircraftPlan.of(outcome.structure());

		if (plan == null) {
			tell(player, outcome.problem() == null ? "nothing" : outcome.problem());
			return;
		}

		ServerPlayNetworking.send(player, new AircraftPayloads.Report(cockpit, -1, PreflightCheck.of(plan.blueprint(),
				fuelInWorld(player.level(), outcome.structure(), cockpit))));
	}

	private static double fuelInWorld(ServerLevel level, MovingStructure structure, BlockPos origin) {
		double sum = 0;
		int tanks = 0;

		for (MovingStructure.Part part : structure.parts()) {
			if (part.state().is(ModBlocks.AIRCRAFT_TANK) && level.getBlockEntity(origin.offset(part.pos())) instanceof TankBlockEntity tank) {
				sum += tank.fillLevel();
				tanks++;
			}
		}

		return tanks == 0 ? 0 : sum / tanks;
	}

	/** Turns the blocks into an aircraft and puts the player into the pilot's seat. */
	public static @Nullable AircraftEntity board(ServerPlayer player, BlockPos cockpit) {
		AircraftEntity aircraft = assemble(player.level(), cockpit);

		if (aircraft == null) {
			tell(player, "nothing");
			return null;
		}

		SeatEntity seat = aircraft.seat(BlockPos.ZERO);

		if (seat != null) {
			player.startRiding(seat);
		}

		return aircraft;
	}

	/** Takes the blocks out of the world. Returns null if there is no cockpit or something holds them back. */
	public static @Nullable AircraftEntity assemble(ServerLevel level, BlockPos cockpit) {
		MovingStructure structure = collect(level, cockpit).structure();

		if (structure == null || AircraftPlan.of(structure) == null) {
			return null;
		}

		double fuel = fuelInWorld(level, structure, cockpit);
		AircraftEntity entity = new AircraftEntity(ModEntities.AIRCRAFT, level);
		entity.setStructure(structure);

		if (entity.aircraft == null || entity.plan == null) {
			return null;
		}

		StructureAssembler.lift(level, structure, cockpit);
		entity.aircraft.setFuel(fuel);
		entity.aircraft.place(new Vector3(cockpit.getX() + 0.5, cockpit.getY() + 0.5, cockpit.getZ() + 0.5), entity.plan.toStructure());
		entity.aircraft.setGasLevel(0);
		entity.place(entity.simulatedFrame());
		level.addFreshEntity(entity);
		entity.takeOverSeats(level, cockpit);
		return entity;
	}

	/** Turns the aircraft back into blocks if it stands still on free ground. */
	public boolean park(@Nullable Player player) {
		if (!(level() instanceof ServerLevel level) || aircraft == null) {
			return false;
		}

		FlightTelemetry now = aircraft.telemetry();

		if (!now.onGround() || aircraft.body().velocity().length() > 0.6 || Math.abs(now.pitch()) > 20 || Math.abs(now.roll()) > 20) {
			if (player != null) {
				tell(player, "still_moving");
			}

			return false;
		}

		Vector3 south = frame().rotation().toWorld(Vector3.FORWARD);
		int quarters = Math.floorMod((int) Math.round(Math.atan2(south.x(), south.z()) / (Math.PI / 2)), 4);
		Vector3 corner = frame().toWorld(new Vector3(0.5, 0.5, 0.5));
		BlockPos origin = new BlockPos((int) Math.floor(corner.x()), (int) Math.round(corner.y() - 0.5), (int) Math.floor(corner.z()));
		BlockPos place = freePlace(level, origin, quarters);

		if (place == null) {
			if (player != null) {
				tell(player, "no_space");
			}

			return false;
		}

		fillTanks(aircraft.fuel());
		StructureAssembler.put(level, withCurrentData(), place, Direction.Axis.Y, quarters);
		seatEveryone(level, place, Direction.Axis.Y, quarters);
		discard();
		return true;
	}

	private @Nullable BlockPos freePlace(ServerLevel level, BlockPos origin, int quarters) {
		for (BlockPos candidate : List.of(origin, origin.above(), origin.north(), origin.south(), origin.east(), origin.west())) {
			if (structure().parts().stream().allMatch(part -> StructureAssembler.isFree(level,
					candidate.offset(StructureRotation.turn(part.pos(), Direction.Axis.Y, quarters))))) {
				return candidate;
			}
		}

		return null;
	}

	/** Shares out the fuel that is left between the tanks. */
	private void fillTanks(double share) {
		for (BlockEntity blockEntity : blockEntities()) {
			if (blockEntity instanceof TankBlockEntity tank && blockEntity.getBlockState().is(ModBlocks.AIRCRAFT_TANK)) {
				tank.fill(FluidVariant.of(ModFluids.BIOFUEL.source()), share);
			}
		}
	}

	@Override
	protected void structureChanged() {
		super.structureChanged();
		plan = AircraftPlan.of(structure());

		if (level().isClientSide() || plan == null) {
			return;
		}

		Aircraft before = aircraft;
		aircraft = new Aircraft(plan.blueprint().design(), ServerConfig.get().flightSettings(), 0);

		if (before != null) {
			aircraft.resume(before);
		}
	}

	// Pilot

	public boolean isPilotSeat(SeatEntity seat) {
		return plan != null && seat.place().equals(plan.cockpit());
	}

	private @Nullable Entity pilot() {
		SeatEntity seat = plan == null ? null : seat(plan.cockpit());
		return seat == null ? null : seat.getFirstPassenger();
	}

	public void setKeys(PilotKeys keys) {
		this.keys = keys;
	}

	/** Does what a button or a key in the cockpit asks for. */
	public void command(AircraftPayloads.Action action, ServerPlayer player) {
		if (aircraft == null || plan == null) {
			return;
		}

		switch (action) {
			case ENGINES -> switchEngines(player);
			case ASSIST -> {
				assist = !assist;
				tell(player, assist ? "assist_on" : "assist_off");
			}
			case CHECK -> ServerPlayNetworking.send(player, new AircraftPayloads.Report(blockPosition(), getId(),
					PreflightCheck.of(plan.blueprint(), aircraft.fuel())));
			case PARK -> park(player);
			case BOARD -> {
			}
		}
	}

	private boolean isRunning() {
		return aircraft != null && aircraft.engines().stream().anyMatch(engine -> engine.engine().state() == CombustionEngine.State.RUNNING
				|| engine.engine().state() == CombustionEngine.State.STARTING);
	}

	private void switchEngines(Player player) {
		if (isRunning()) {
			aircraft.stopEngines();
			tell(player, "engines_off");
		} else if (aircraft.engines().isEmpty()) {
			tell(player, "no_engines");
		} else if (aircraft.fuel() <= 0) {
			tell(player, "no_fuel");
		} else {
			aircraft.startEngines();
			tell(player, "engines_on");
		}
	}

	/** Right click on a seat: refuels with a bucket. */
	InteractionResult useOnSeat(Player player, InteractionHand hand, SeatEntity seat) {
		ItemStack stack = player.getItemInHand(hand);

		if (plan == null || !stack.is(ModFluids.BIOFUEL.bucket())) {
			return InteractionResult.PASS;
		}

		if (level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		double buckets = plan.blueprint().count(PartKind.FUEL_TANK) * (double) Blueprint.BUCKETS_PER_TANK;

		if (aircraft == null || buckets <= 0 || aircraft.fuel() * buckets > buckets - 1) {
			tell(player, "tank_full");
			return InteractionResult.CONSUME;
		}

		aircraft.setFuel(aircraft.fuel() + 1 / buckets);
		restTicks = 0;

		if (!player.hasInfiniteMaterials()) {
			player.setItemInHand(hand, new ItemStack(Items.BUCKET));
		}

		tell(player, "refuelled", Math.round(aircraft.fuel() * 100));
		return InteractionResult.SUCCESS;
	}

	private static AttributeModifier distantCamera(double radius) {
		return new AttributeModifier(MechanicalRevolution.id("aircraft_camera"), Math.clamp(radius, 0.0, 20.0), AttributeModifier.Operation.ADD_VALUE);
	}

	/** Whoever looks at the aircraft from outside wants to see all of it. */
	void boarded(SeatEntity seat, Entity passenger) {
		restTicks = 0;

		if (!level().isClientSide() && passenger instanceof LivingEntity living) {
			AttributeInstance distance = living.getAttribute(Attributes.CAMERA_DISTANCE);

			if (distance != null) {
				distance.addOrUpdateTransientModifier(distantCamera(structure().radiusAround(frame().pivot())));
			}
		}
	}

	void left(SeatEntity seat, Entity passenger) {
		if (isPilotSeat(seat)) {
			keys = PilotKeys.NONE;

			if (aircraft != null && isGroundVehicle()) {
				aircraft.stopEngines();
			}
		}

		if (!level().isClientSide() && passenger instanceof LivingEntity living) {
			AttributeInstance distance = living.getAttribute(Attributes.CAMERA_DISTANCE);

			if (distance != null) {
				distance.removeModifier(distantCamera(0).id());
			}

			if (isPilotSeat(seat) && passenger instanceof ServerPlayer player && player.hasDisconnected() && aircraft != null && !aircraft.isOnGround()) {
				awaitedPilot = player.getUUID();
			}
		}
	}

	// Flight

	@Override
	public void tick() {
		super.tick();

		if (level() instanceof ServerLevel server) {
			fly(server);
		} else {
			glide();
		}
	}

	private MovingFrame simulatedFrame() {
		return new MovingFrame(plan.pivot(), aircraft.origin(), aircraft.body().rotation().times(plan.toStructure().inverse()));
	}

	/** Holds the aircraft in place until its pilot is back. */
	private boolean waitForPilot(ServerLevel level) {
		if (awaitedPilot == null) {
			return false;
		}

		if (level.getEntity(awaitedPilot) instanceof ServerPlayer player && player.isAlive()) {
			SeatEntity seat = seat(plan.cockpit());

			if (seat != null && !seat.isVehicle() && player.distanceToSqr(this) < 64 * 64) {
				player.startRiding(seat, true, false);
			}

			awaitedPilot = null;
		}

		return awaitedPilot != null;
	}

	private void fly(ServerLevel level) {
		if (plan == null || aircraft == null) {
			discard();
			return;
		}

		if (waitForPilot(level)) {
			return;
		}

		boolean manned = pilot() != null;
		PilotKeys pressed = manned ? keys : PilotKeys.NONE;
		boolean still = aircraft.isOnGround() && aircraft.body().velocity().length() < 0.05 && !isRunning();
		restTicks = manned || !still ? 0 : restTicks + 1;

		if (restTicks > REST_AFTER) {
			if (tickCount % 20 == 0) {
				broadcast();
			}

			return;
		}

		FlightControls controls = aircraft.design().isGroundVehicle() ? drive(pressed, manned) : fly(pressed);
		aircraft.setSettings(ServerConfig.get().flightSettings());
		aircraft.step(TICK, controls, Vector3.ZERO, new LevelTerrain(level));
		advance(simulatedFrame());

		if (isRunning()) {
			tools.work(level);
		}

		broadcast();

		for (Aircraft.Impact impact : aircraft.impacts()) {
			crash(level, impact);

			if (isRemoved()) {
				return;
			}
		}
	}

	private FlightControls fly(PilotKeys pressed) {
		if (pressed.isDown(PilotKeys.Key.POWER)) {
			wakeEngines();
		}

		AircraftDesign design = aircraft.design();
		double lever = levers.update(pressed.isDown(PilotKeys.Key.POWER), pressed.isDown(PilotKeys.Key.LESS_POWER),
				design.isRotorcraft() && assist, aircraft.telemetry());
		return pressed.controls(lever, design.isAirship() || aircraft.isOnGround(), assist);
	}

	/** Vehicles on wheels are driven like a car. Without a driver the brake is on. */
	private FlightControls drive(PilotKeys pressed, boolean manned) {
		if (!manned) {
			return FlightControls.driving(0, 0, 1);
		}

		FlightControls controls = pressed.driving(aircraft.body().rotation().toBody(aircraft.body().velocity()).z());

		if (controls.drive() != 0) {
			wakeEngines();
		}

		return controls;
	}

	private void wakeEngines() {
		if (!isRunning() && aircraft.fuel() > 0) {
			aircraft.startEngines();
		}
	}

	private AircraftPayloads.State describe() {
		List<Float> rpm = aircraft.engines().stream().map(PowerPlant::rpm).map(Double::floatValue).toList();
		return new AircraftPayloads.State(getId(), frame().position(), frame().rotation(), aircraft.body().velocity(),
				plan.toStructure().toWorld(aircraft.body().angularVelocity()), rpm, aircraft.deflections(), aircraft.telemetry(), assist, isRunning());
	}

	private void broadcast() {
		AircraftPayloads.State message = describe();

		for (ServerPlayer player : PlayerLookup.tracking(this)) {
			ServerPlayNetworking.send(player, message);
		}
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);

		if (plan != null && aircraft != null) {
			ServerPlayNetworking.send(player, describe());
		}
	}

	// Damage

	/** Breaks what has hit the ground and hurts the people on board. */
	private void crash(ServerLevel level, Aircraft.Impact impact) {
		if (!ServerConfig.get().crashDamage()) {
			return;
		}

		float pain = (float) Math.max(0, 1.2 * (impact.speed() - SAFE_SPEED));

		if (pain >= 1) {
			seats().stream().flatMap(seat -> List.copyOf(seat.getPassengers()).stream())
					.forEach(passenger -> passenger.hurtServer(level, damageSources().flyIntoWall(), pain));
		}

		level.playSound(null, impact.worldPosition().x(), impact.worldPosition().y(), impact.worldPosition().z(), ModSounds.PART_BREAK,
				SoundSource.NEUTRAL, 1.5F, 0.8F);

		if (impact.damage() < 0.03) {
			return;
		}

		Vector3 hit = frame().toLocal(impact.worldPosition());
		double reach = 1.3 + 2.7 * impact.damage();
		Set<BlockPos> lost = new HashSet<>();

		for (MovingStructure.Part part : structure().parts()) {
			double distance = new Vector3(part.pos().getX() + 0.5, part.pos().getY() + 0.5, part.pos().getZ() + 0.5).minus(hit).length();

			if (distance < reach && random.nextDouble() < 2.0 * impact.damage() * (1.2 - distance / reach)) {
				lost.add(part.pos());
			}
		}

		if (!lost.isEmpty()) {
			lose(level, lost, impact.damage());
		}
	}

	/** Takes blocks away together with everything that hung on them. */
	private void lose(ServerLevel level, Set<BlockPos> lost, double damage) {
		Set<BlockPos> kept = new HashSet<>();

		if (!lost.contains(plan.cockpit())) {
			Deque<BlockPos> open = new ArrayDeque<>(List.of(plan.cockpit()));
			kept.add(plan.cockpit());

			while (!open.isEmpty()) {
				BlockPos pos = open.removeFirst();

				for (Direction side : Direction.values()) {
					BlockPos next = pos.relative(side);

					if (structure().part(next) != null && !lost.contains(next) && kept.add(next)) {
						open.addLast(next);
					}
				}
			}
		}

		List<MovingStructure.Part> remaining = new ArrayList<>();

		for (MovingStructure.Part part : withCurrentData().parts()) {
			if (kept.contains(part.pos())) {
				remaining.add(part);
			} else {
				shatter(level, part, lost.contains(part.pos()) ? 0.5 : 0.9);
			}
		}

		if (kept.isEmpty()) {
			if (damage > 0.5 && aircraft.fuel() > 0.05) {
				Vector3 place = frame().position();
				level.explode(this, place.x(), place.y(), place.z(), (float) (1.5 + 2 * aircraft.fuel()), Level.ExplosionInteraction.NONE);
			}

			discard();
			return;
		}

		setStructure(new MovingStructure(remaining, structure().welds()));
	}

	private void shatter(ServerLevel level, MovingStructure.Part part, double rescued) {
		Vector3 centre = frame().toWorld(new Vector3(part.pos().getX() + 0.5, part.pos().getY() + 0.5, part.pos().getZ() + 0.5));
		BlockPos pos = BlockPos.containing(centre.x(), centre.y(), centre.z());
		BlockState block = part.state();
		level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(block));

		if (random.nextDouble() < rescued) {
			Block.dropResources(block, level, pos, blockEntity(part.pos()));
		}
	}

	// Picture

	/** Called when news arrive from the server. */
	public void receive(AircraftPayloads.State news) {
		if (state == null) {
			place(new MovingFrame(pivot(), news.position(), news.rotation()));
		}

		state = news;
		stateAge = 0;
	}

	private Vector3 pivot() {
		return plan == null ? new Vector3(0.5, 0.5, 0.5) : plan.pivot();
	}

	/** Moves the picture on with the last known speed and pulls it gently towards the true position. */
	private void glide() {
		if (state == null || plan == null) {
			return;
		}

		double ahead = Math.min(++stateAge, 10) * TICK;
		Vector3 target = state.position().plus(state.velocity(), ahead);
		Vector3 guess = frame().position().plus(state.velocity(), stateAge > 10 ? 0 : TICK);
		boolean lost = target.minus(guess).length() > 16;
		Rotation turned = frame().rotation().turned(state.rate(), stateAge > 10 ? 0 : TICK);
		Rotation goal = state.rotation().turned(state.rate(), ahead);

		if (lost) {
			place(new MovingFrame(pivot(), target, goal));
		} else {
			advance(new MovingFrame(pivot(), guess.plus(target.minus(guess), 0.35), turned.blend(goal, 0.35)));
		}

		animate();
	}

	private void turnPart(Blueprint.Component component, float radians, boolean further) {
		BlockPos place = plan.place(component);

		if (place != null && blockEntity(place) instanceof AircraftPartBlockEntity part) {
			if (further) {
				part.turn(radians);
			} else {
				part.setAngle(radians);
			}
		}
	}

	private void rollWheel(Blueprint.Component wheel, double way, double steering) {
		turnPart(wheel, (float) (way / DRIVE_WHEEL_RADIUS), true);

		if (plan.blueprint().isSteered(wheel) && plan.place(wheel) instanceof BlockPos place && blockEntity(place) instanceof AircraftPartBlockEntity part) {
			part.steer((float) steering);
		}
	}

	private void animate() {
		List<Blueprint.Drive> drives = plan.blueprint().drives();

		for (int i = 0; i < drives.size() && i < state.rpm().size(); i++) {
			double omega = Math.min(FASTEST_BLADES, RotationUnits.rpmToRadPerSecond(state.rpm().get(i)));

			for (Blueprint.Component hub : drives.get(i).turned()) {
				if (hub.kind() == PartKind.DRIVE_WHEEL) {
					break;
				}

				double own = hub.kind().isMainRotor() ? 0.6 * omega : omega;
				turnPart(hub, (float) ((hub.cell().x() < 0 ? -own : own) * TICK), true);
			}
		}

		Vector3 flaps = state.deflections();
		double speed = attitude().toBody(state.velocity()).z();
		double way = state.readings().onGround() ? speed * TICK : 0;

		for (Blueprint.Component part : plan.blueprint().parts().values()) {
			switch (part.kind()) {
				// Positive angles move the trailing edge down or to the left.
				case AILERON -> turnPart(part, (float) (0.35 * flaps.z() * Math.signum(part.cell().x())), false);
				case ELEVATOR -> turnPart(part, (float) (0.4 * flaps.x() * (part.cell().z() < 0 ? -1 : 1)), false);
				case RUDDER -> turnPart(part, (float) (0.4 * flaps.y() * (part.cell().z() < 0 ? -1 : 1)), false);
				case LANDING_GEAR -> turnPart(part, (float) (way / WHEEL_RADIUS), true);
				case DRIVE_WHEEL -> rollWheel(part, way, -0.6 * flaps.y() / (1 + Math.abs(speed) / 9));
				default -> {
				}
			}
		}

		if (state.readings().engineRpm() > 100 && tickCount % 5 == 0) {
			float share = (float) Math.min(1.2, state.readings().engineRpm() / 2400);
			level().playLocalSound(getX(), getY(), getZ(), ModSounds.ENGINE, SoundSource.NEUTRAL, (0.5F + 0.8F * share) * ClientBridge.effects().volume(),
					0.7F + 0.7F * share, false);
		}
	}

	/** Readings of the instruments, or null as long as nothing is known. */
	public @Nullable FlightTelemetry readings() {
		return state == null ? null : state.readings();
	}

	public boolean isAssisted() {
		return state == null || state.assist();
	}

	public boolean areEnginesOn() {
		return state != null && state.running();
	}

	/** Rotation of the aircraft itself, whose nose points along the third axis. */
	public Rotation attitude() {
		return plan == null ? frame().rotation() : frame().rotation().times(plan.toStructure());
	}

	/** Kind of the aircraft for its instruments. */
	public boolean isRotorcraft() {
		return plan != null && plan.blueprint().design().isRotorcraft();
	}

	public boolean isAirship() {
		return plan != null && plan.blueprint().design().isAirship();
	}

	/** Whether it drives on its own wheels. */
	public boolean isGroundVehicle() {
		return plan != null && plan.blueprint().design().isGroundVehicle();
	}

	public boolean isBoat() {
		return plan != null && !plan.blueprint().design().floats().isEmpty() && plan.blueprint().count(PartKind.WING) == 0;
	}

	// Storage

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		if (aircraft == null) {
			return;
		}

		fillTanks(aircraft.fuel());
		withCurrentData().save(output);
		Vector3 origin = aircraft.origin();
		Rotation rotation = aircraft.body().rotation();
		Vector3 velocity = aircraft.body().velocity();
		double[] values = {origin.x(), origin.y(), origin.z(), rotation.w(), rotation.x(), rotation.y(), rotation.z(), velocity.x(), velocity.y(),
				velocity.z(), aircraft.fuel(), aircraft.hullHealth(), aircraft.gasLevel(), levers.position()};

		for (int i = 0; i < values.length; i++) {
			output.putDouble("Flight" + i, values[i]);
		}

		output.putBoolean("Assist", assist);
		output.putBoolean("Running", isRunning());
		output.storeNullable("AwaitedPilot", UUIDUtil.CODEC, awaitedPilot);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		setStructure(MovingStructure.load(input));

		if (aircraft == null) {
			return;
		}

		double[] standard = {getX(), getY(), getZ(), 1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0};
		double[] values = new double[standard.length];

		for (int i = 0; i < values.length; i++) {
			values[i] = input.getDoubleOr("Flight" + i, standard[i]);
		}

		aircraft.setFuel(values[10]);
		aircraft.place(new Vector3(values[0], values[1], values[2]), new Rotation(values[3], values[4], values[5], values[6]).normalized());
		aircraft.body().setVelocity(new Vector3(values[7], values[8], values[9]));
		aircraft.setHullHealth(values[11]);
		aircraft.setGasLevel(values[12]);
		levers.setPosition(values[13]);
		assist = input.getBooleanOr("Assist", true);
		awaitedPilot = input.read("AwaitedPilot", UUIDUtil.CODEC).orElse(null);

		if (input.getBooleanOr("Running", false)) {
			aircraft.startEngines();
		}

		place(simulatedFrame());
	}
}
