package dev.mechanicalrevolution.entity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.entity.BlockEntity;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.aviation.AircraftPlan;
import dev.mechanicalrevolution.aviation.Blueprint;
import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.aviation.PilotKeys;
import dev.mechanicalrevolution.blockentity.aviation.AircraftPartBlockEntity;
import dev.mechanicalrevolution.blockentity.fluid.TankBlockEntity;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.fluid.ModFluids;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.motion.StructureAssembler;
import dev.mechanicalrevolution.network.AircraftPayloads;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.physics.FlightTelemetry;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModSounds;

/**
 * Something that players build and drive themselves. The server moves it, the players see a smoothed copy that arrives a
 * moment later. This class looks after the crew, the fuel and the picture; how the vehicle moves is up to its subclasses.
 */
public abstract class VehicleEntity extends FrameEntity {
	protected static final double TICK = RotationUnits.TICK_SECONDS;

	private static final String MESSAGE = "message." + MechanicalRevolution.MOD_ID + ".aircraft.";

	protected @Nullable AircraftPlan plan;
	protected PilotKeys keys = PilotKeys.NONE;

	// Players
	private AircraftPayloads.@Nullable State state;
	private int stateAge;

	protected VehicleEntity(EntityType<? extends VehicleEntity> type, Level level) {
		super(type, level);
	}

	// Building

	static StructureAssembler.Outcome collect(ServerLevel level, BlockPos start) {
		int limit = (int) ServerConfig.get().get(ServerConfig.Option.MAX_AIRCRAFT_BLOCKS);
		return StructureAssembler.collect(level, start, start, limit);
	}

	static void tell(Player player, String key, Object... values) {
		player.displayClientMessage(Component.translatable(MESSAGE + key, values), true);
	}

	/** Looks over the blocks around a cockpit and shows the player what the vehicle would be able to do. */
	public static void examine(ServerPlayer player, BlockPos cockpit) {
		StructureAssembler.Outcome outcome = collect(player.level(), cockpit);
		AircraftPlan plan = outcome.structure() == null ? null : AircraftPlan.of(outcome.structure());

		if (plan == null) {
			tell(player, outcome.problem() == null ? "nothing" : outcome.problem());
		} else if (plan.blueprint().count(PartKind.RAIL_BOGIE) > 0) {
			TrainEntity.examineTrain(player, cockpit);
		} else {
			AircraftEntity.examine(player, cockpit, plan, fuelInWorld(player.level(), outcome.structure(), cockpit));
		}
	}

	/** Turns the blocks into a vehicle and puts the player into the driver's seat. */
	public static @Nullable VehicleEntity board(ServerPlayer player, BlockPos cockpit) {
		MovingStructure structure = collect(player.level(), cockpit).structure();
		AircraftPlan plan = structure == null ? null : AircraftPlan.of(structure);
		VehicleEntity vehicle = null;

		if (plan == null) {
			tell(player, "nothing");
		} else if (plan.blueprint().count(PartKind.RAIL_BOGIE) > 0) {
			vehicle = TrainEntity.assemble(player.level(), cockpit, player);
		} else {
			vehicle = AircraftEntity.assemble(player.level(), cockpit);
		}

		SeatEntity seat = vehicle == null ? null : vehicle.seat(BlockPos.ZERO);

		if (seat != null) {
			player.startRiding(seat);
		}

		return vehicle;
	}

	/** Average filling of all tanks from 0 to 1. */
	static double fuelInWorld(ServerLevel level, MovingStructure structure, BlockPos origin) {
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

	/** Shares out the fuel that is left between the tanks. */
	protected void fillTanks(double share) {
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
	}

	// Crew

	public boolean isPilotSeat(SeatEntity seat) {
		return plan != null && seat.place().equals(plan.cockpit());
	}

	protected @Nullable Entity pilot() {
		SeatEntity seat = plan == null ? null : seat(plan.cockpit());
		return seat == null ? null : seat.getFirstPassenger();
	}

	public void setKeys(PilotKeys keys) {
		this.keys = keys;
	}

	/** Does what a button or a key in the cockpit asks for. */
	public abstract void command(AircraftPayloads.Action action, ServerPlayer player);

	/** Filling of the tanks from 0 to 1. Only known on the server. */
	protected abstract double fuel();

	protected abstract void setFuel(double share);

	/** Number of buckets all tanks hold together. */
	protected double tankBuckets() {
		return plan == null ? 0 : plan.blueprint().count(PartKind.FUEL_TANK) * (double) Blueprint.BUCKETS_PER_TANK;
	}

	/** Right click on a seat: refuels with a bucket. */
	InteractionResult useOnSeat(Player player, InteractionHand hand, SeatEntity seat) {
		ItemStack stack = player.getItemInHand(hand);

		if (!stack.is(ModFluids.BIOFUEL.bucket())) {
			return InteractionResult.PASS;
		}

		if (level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		double buckets = tankBuckets();

		if (buckets <= 0 || fuel() * buckets > buckets - 1) {
			tell(player, "tank_full");
			return InteractionResult.CONSUME;
		}

		setFuel(fuel() + 1 / buckets);

		if (!player.hasInfiniteMaterials()) {
			player.setItemInHand(hand, new ItemStack(Items.BUCKET));
		}

		tell(player, "refuelled", Math.round(fuel() * 100));
		return InteractionResult.SUCCESS;
	}

	private static AttributeModifier distantCamera(double radius) {
		return new AttributeModifier(MechanicalRevolution.id("aircraft_camera"), Math.clamp(radius, 0.0, 20.0), AttributeModifier.Operation.ADD_VALUE);
	}

	/** Whoever looks at the vehicle from outside wants to see all of it. */
	void boarded(SeatEntity seat, Entity passenger) {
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
		}

		if (!level().isClientSide() && passenger instanceof LivingEntity living) {
			AttributeInstance distance = living.getAttribute(Attributes.CAMERA_DISTANCE);

			if (distance != null) {
				distance.removeModifier(distantCamera(0).id());
			}
		}
	}

	// News for the players

	protected abstract AircraftPayloads.State describe();

	protected void broadcast() {
		AircraftPayloads.State message = describe();

		for (ServerPlayer player : PlayerLookup.tracking(this)) {
			ServerPlayNetworking.send(player, message);
		}
	}

	/** Called when news arrive from the server. */
	public void receive(AircraftPayloads.State news) {
		if (state == null) {
			place(new MovingFrame(pivot(), news.position(), news.rotation()));
		}

		state = news;
		stateAge = 0;
	}

	protected Vector3 pivot() {
		return plan == null ? new Vector3(0.5, 0.5, 0.5) : plan.pivot();
	}

	/** Moves the picture on with the last known speed and pulls it gently towards the true position. */
	protected void glide() {
		if (state == null) {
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

		animate(state);
		double rpm = state.readings().engineRpm();

		if (rpm > 100 && tickCount % 5 == 0) {
			float share = (float) Math.min(1.2, rpm / 2400);
			level().playLocalSound(getX(), getY(), getZ(), ModSounds.ENGINE, SoundSource.NEUTRAL, (0.5F + 0.8F * share) * ClientBridge.effects().volume(),
					0.7F + 0.7F * share, false);
		}
	}

	/** Turns wheels, flaps and everything else that moves on board. */
	protected abstract void animate(AircraftPayloads.State shown);

	protected @Nullable AircraftPartBlockEntity movingPart(@Nullable BlockPos place) {
		return place != null && blockEntity(place) instanceof AircraftPartBlockEntity part ? part : null;
	}

	/** Readings of the instruments, or null as long as nothing is known. */
	public @Nullable FlightTelemetry readings() {
		return state == null ? null : state.readings();
	}

	/** Whether the stabilisation or the autopilot is on. */
	public boolean isAssisted() {
		return state == null || state.assist();
	}

	public boolean areEnginesOn() {
		return state != null && state.running();
	}

	/** Rotation of the vehicle itself, whose nose points along the third axis. */
	public Rotation attitude() {
		return plan == null ? frame().rotation() : frame().rotation().times(plan.toStructure());
	}

	/** Whether it is driven instead of flown. */
	public boolean isGroundVehicle() {
		return false;
	}

	public boolean isBoat() {
		return false;
	}

	public boolean isTrain() {
		return false;
	}

	/** Kind of the aircraft for its instruments. */
	public boolean isRotorcraft() {
		return false;
	}

	public boolean isAirship() {
		return false;
	}
}
