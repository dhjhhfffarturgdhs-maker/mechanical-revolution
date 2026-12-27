package dev.mechanicalrevolution.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;

import dev.mechanicalrevolution.aviation.AircraftPlan;
import dev.mechanicalrevolution.aviation.Blueprint;
import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.aviation.PilotKeys;
import dev.mechanicalrevolution.aviation.PreflightCheck;
import dev.mechanicalrevolution.block.aviation.DirectedPartBlock;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.aviation.AircraftPartBlockEntity;
import dev.mechanicalrevolution.blockentity.rail.StationBlockEntity;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.item.TimetableItem;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.motion.StructureAssembler;
import dev.mechanicalrevolution.motion.StructureRotation;
import dev.mechanicalrevolution.network.AircraftPayloads;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.physics.FlightTelemetry;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.TrainMotion;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.power.CombustionEngine;
import dev.mechanicalrevolution.rail.Autopilot;
import dev.mechanicalrevolution.rail.LevelTrack;
import dev.mechanicalrevolution.rail.Navigator;
import dev.mechanicalrevolution.rail.Rail;
import dev.mechanicalrevolution.rail.RailRoute;
import dev.mechanicalrevolution.rail.SwitchYard;
import dev.mechanicalrevolution.rail.Timetable;
import dev.mechanicalrevolution.registry.Deed;
import dev.mechanicalrevolution.registry.ModEntities;
import dev.mechanicalrevolution.registry.ModItems;
import dev.mechanicalrevolution.registry.ModSounds;

/**
 * A car on rails. The locomotive, which is the car with the cockpit, moves the whole train and is the only one that is
 * saved. It makes its wagons anew when the world is loaded, just like seats.
 */
public class TrainEntity extends VehicleEntity {
	private static final int MAX_CARS = 12;
	/** Longest search for the rails below a train in metres, in each direction. */
	private static final double LONGEST = 256;
	/** Speed in m/s in the tight curves of ordinary rails. */
	private static final double CURVE_SPEED = 8;
	private static final double WHEEL_RADIUS = 5.0 / 16;
	private static final int HORN_PAUSE = 30;
	/** Ticks between two attempts to find the next station. */
	private static final int PLAN_PAUSE = 60;
	private static final int MOST_RAILS = 6000;
	/** Room in metres a waiting train leaves before a switch. */
	private static final double NOSE = 3;

	/** Cars of a train that is about to be put together. */
	private record Consist(RailRoute route, List<TrainCar> cars, List<BlockPos> origins, List<CombustionEngine.Design> engines, int tanks, double fuel,
			@Nullable String problem) {
		private static Consist failed(String problem) {
			return new Consist(null, List.of(), List.of(), List.of(), 0, 0, problem);
		}

		private double mass() {
			return cars.stream().mapToDouble(TrainCar::mass).sum();
		}
	}

	/** The entity that moves this one, or null for the locomotive itself. */
	private @Nullable TrainEntity locomotive;

	// Only on the server and only in the locomotive
	private final List<TrainCar> cars = new ArrayList<>();
	private final Autopilot autopilot = new Autopilot();
	private @Nullable RailRoute route;
	private @Nullable TrainMotion motion;
	/** Place of the first bogie of the locomotive on the route. */
	private double reference;
	private boolean automatic;
	private int hornPause;
	private final Timetable timetable = new Timetable();
	/** How the autopilot gets to the next station of its timetable, or null while it does not know. */
	private Navigator.@Nullable Way way;
	/** Place on the route from which the way is counted, and its direction. */
	private double wayStart;
	private boolean wayForward;
	private int planPause;

	// Players
	private double untilClack;

	public TrainEntity(EntityType<? extends TrainEntity> type, Level level) {
		super(type, level);
	}

	// Building

	private static Consist consist(ServerLevel level, BlockPos cockpit) {
		List<MovingStructure> structures = new ArrayList<>();
		List<BlockPos> origins = new ArrayList<>();
		Set<BlockPos> taken = new HashSet<>();
		Deque<BlockPos> open = new ArrayDeque<>(List.of(cockpit));

		while (!open.isEmpty() && structures.size() < MAX_CARS) {
			BlockPos origin = open.removeFirst();

			if (taken.contains(origin)) {
				continue;
			}

			StructureAssembler.Outcome outcome = collect(level, origin);

			if (outcome.structure() == null) {
				return Consist.failed(outcome.problem());
			}

			structures.add(outcome.structure());
			origins.add(origin);
			outcome.structure().parts().forEach(part -> taken.add(origin.offset(part.pos())));

			TrainCar.neighbours(level, outcome.structure(), origin).stream().filter(next -> !taken.contains(next)).forEach(open::addLast);
		}

		return onRails(level, structures, origins);
	}

	private static Consist onRails(ServerLevel level, List<MovingStructure> structures, List<BlockPos> origins) {
		LevelTrack track = new LevelTrack(level);
		RailRoute route = begin(track, structures.getFirst(), origins.getFirst());

		if (route == null) {
			return Consist.failed("no_rails");
		}

		List<TrainCar> cars = new ArrayList<>();

		for (double reach = 4; cars.size() < structures.size(); reach += 4) {
			route.cover(track, route.start(), reach);
			route.cover(track, -reach, route.end());
			cars.clear();

			for (int index = 0; index < structures.size(); index++) {
				TrainCar car = TrainCar.find(structures.get(index), origins.get(index), route);

				if (car != null) {
					cars.add(car);
				}
			}

			boolean finished = route.end() < reach && route.start() > -reach;

			if (cars.size() < structures.size() && (finished || reach > LONGEST)) {
				return Consist.failed("off_line");
			}
		}

		List<CombustionEngine.Design> engines = new ArrayList<>();
		double fuel = 0;
		int tanks = 0;

		for (int index = 0; index < structures.size(); index++) {
			int own = 0;

			for (MovingStructure.Part part : structures.get(index).parts()) {
				PartKind kind = AircraftPlan.kind(part.state());

				if (kind.isEngine()) {
					engines.add(Blueprint.engine(kind));
				} else if (kind == PartKind.FUEL_TANK) {
					own++;
				}
			}

			tanks += own;
			fuel += own * fuelInWorld(level, structures.get(index), origins.get(index));
		}

		return new Consist(route, cars, origins, engines, tanks, tanks == 0 ? 0 : fuel / tanks, null);
	}

	/** Begins a route below the foremost bogie of the locomotive, in the direction in which the driver looks. */
	private static @Nullable RailRoute begin(LevelTrack track, MovingStructure structure, BlockPos origin) {
		AircraftPlan plan = AircraftPlan.of(structure);

		if (plan == null) {
			return null;
		}

		Direction front = structure.part(plan.cockpit()).state().getValue(DirectedPartBlock.FACING);
		BlockPos foremost = null;

		for (BlockPos bogie : TrainCar.bogies(structure)) {
			if (foremost == null || along(front, bogie) > along(front, foremost)) {
				foremost = bogie;
			}
		}

		Rail rail = foremost == null ? null : track.rail(LevelTrack.cell(origin.offset(foremost).below()));

		if (rail == null) {
			return null;
		}

		Vector3 ahead = new Vector3(front.getStepX(), 0, front.getStepZ());
		Vector3 way = rail.place(rail.first()).minus(rail.place(rail.second()));
		return new RailRoute(rail, way.dot(ahead) > 0 ? rail.first() : rail.second());
	}

	private static int along(Direction front, BlockPos pos) {
		return pos.getX() * front.getStepX() + pos.getZ() * front.getStepZ();
	}

	private static PreflightCheck check(Consist consist) {
		return PreflightCheck.ofTrain(consist.mass(), consist.engines(), consist.cars().size() - 1, consist.tanks(), consist.fuel());
	}

	static void examineTrain(ServerPlayer player, BlockPos cockpit) {
		Consist consist = consist(player.level(), cockpit);

		if (consist.problem() != null) {
			tell(player, consist.problem());
		} else {
			ServerPlayNetworking.send(player, new AircraftPayloads.Report(cockpit, -1, check(consist)));
		}
	}

	/** Takes the blocks of all cars out of the world. Returns null if they do not stand on rails. */
	public static @Nullable TrainEntity assemble(ServerLevel level, BlockPos cockpit, @Nullable Player player) {
		Consist consist = consist(level, cockpit);

		if (consist.problem() != null) {
			if (player != null) {
				tell(player, consist.problem());
			}

			return null;
		}

		for (int index = 0; index < consist.cars().size(); index++) {
			StructureAssembler.lift(level, consist.cars().get(index).structure(), consist.origins().get(index));
		}

		TrainEntity train = new TrainEntity(ModEntities.TRAIN, level);
		train.cars.addAll(consist.cars());
		train.route = consist.route();
		train.begin(consist.engines(), consist.tanks());
		train.setFuel(consist.fuel());
		train.setStructure(consist.cars().getFirst().structure());
		consist.cars().getFirst().show(train);
		train.place(train.frameOf(consist.cars().getFirst(), 0));
		level.addFreshEntity(train);
		train.takeOverSeats(level, cockpit);
		train.addMissingWagons(level);

		for (int index = 1; index < consist.cars().size(); index++) {
			TrainEntity wagon = consist.cars().get(index).entity();

			if (wagon != null) {
				wagon.takeOverSeats(level, consist.origins().get(index));
			}
		}

		return train;
	}

	private void begin(List<CombustionEngine.Design> engines, int tanks) {
		double mass = cars.stream().mapToDouble(TrainCar::mass).sum();
		motion = new TrainMotion(mass, engines, tanks * Blueprint.BUCKETS_PER_TANK * Blueprint.ENERGY_PER_BUCKET);
	}

	private MovingFrame frameOf(TrainCar car, double shift) {
		return car.frame(route, reference + shift, new Vector3(0.5, 0.5, 0.5));
	}

	@Override
	protected Vector3 pivot() {
		return new Vector3(0.5, 0.5, 0.5);
	}

	/** Shows every wagon whose place is loaded. */
	private void addMissingWagons(ServerLevel level) {
		for (TrainCar car : cars) {
			TrainEntity shown = car.entity();

			if (shown != null && !shown.isRemoved()) {
				continue;
			}

			car.hide();
			MovingFrame frame = frameOf(car, 0);

			if (level.isPositionEntityTicking(BlockPos.containing(frame.position().x(), frame.position().y(), frame.position().z()))) {
				TrainEntity wagon = new TrainEntity(ModEntities.WAGON, level);
				wagon.locomotive = this;
				wagon.setStructure(car.structure());
				wagon.place(frame);
				car.show(wagon);
				level.addFreshEntity(wagon);
			}
		}
	}

	private double frontmost() {
		return cars.stream().mapToDouble(TrainCar::front).max().orElse(0);
	}

	private double rearmost() {
		return cars.stream().mapToDouble(TrainCar::rear).min().orElse(0);
	}

	/** Turns the train back into blocks if it stands on straight, level track. */
	public boolean park(@Nullable Player player) {
		if (!(level() instanceof ServerLevel level) || route == null || motion == null) {
			return false;
		}

		if (Math.abs(motion.speed()) > 0.1) {
			return refuse(player, "still_moving");
		}

		double rail = route.nearestMiddle(reference);
		List<BlockPos> origins = new ArrayList<>();
		List<Integer> quarters = new ArrayList<>();

		for (TrainCar car : cars) {
			MovingFrame frame = frameOf(car, rail - reference);
			double turns = Math.atan2(frame.rotation().toWorld(Vector3.FORWARD).x(), frame.rotation().toWorld(Vector3.FORWARD).z()) / (Math.PI / 2);
			Vector3 corner = frame.position();
			int quarter = Math.floorMod((int) Math.round(turns), 4);
			BlockPos origin = new BlockPos((int) Math.floor(corner.x()), (int) Math.round(corner.y() - 0.5), (int) Math.floor(corner.z()));

			if (Math.abs(turns - Math.round(turns)) > 0.05 || Math.abs(frame.rotation().toWorld(Vector3.UP).y() - 1) > 0.002) {
				return refuse(player, "not_straight");
			}

			if (!car.structure().parts().stream().allMatch(part -> StructureAssembler.isFree(level,
					origin.offset(StructureRotation.turn(part.pos(), Direction.Axis.Y, quarter))))) {
				return refuse(player, "no_space");
			}

			origins.add(origin);
			quarters.add(quarter);
		}

		double fuel = motion.fuel();

		for (int index = 0; index < cars.size(); index++) {
			TrainCar car = cars.get(index);
			TrainEntity shown = car.entity();

			if (shown != null) {
				shown.fillTanks(fuel);
			}

			StructureAssembler.put(level, car.structure(), origins.get(index), Direction.Axis.Y, quarters.get(index));

			if (shown != null) {
				shown.seatEveryone(level, origins.get(index), Direction.Axis.Y, quarters.get(index));
				shown.setDown();
			}
		}

		// Takes the wagons along.
		discard();
		return true;
	}

	private static boolean refuse(@Nullable Player player, String reason) {
		if (player != null) {
			tell(player, reason);
		}

		return false;
	}

	// Driving

	@Override
	public void command(AircraftPayloads.Action action, ServerPlayer player) {
		if (locomotive != null) {
			locomotive.command(action, player);
			return;
		}

		if (motion == null) {
			return;
		}

		switch (action) {
			case ENGINES -> {
				if (motion.isRunning()) {
					motion.stopEngines();
					automatic = false;
					tell(player, "engines_off");
				} else if (!motion.hasEngines()) {
					tell(player, "no_engines");
				} else if (motion.fuel() <= 0) {
					tell(player, "no_fuel");
				} else {
					motion.startEngines();
					tell(player, "engines_on");
				}
			}
			case ASSIST -> {
				for (InteractionHand hand : InteractionHand.values()) {
					takeTimetable(player.getItemInHand(hand));
				}

				setAutomatic(!automatic);

				if (automatic && !timetable.isEmpty()) {
					tell(player, "autopilot_to", timetable.goal());
				} else {
					tell(player, automatic ? "autopilot_on" : "autopilot_off");
				}
			}
			case CHECK -> ServerPlayNetworking.send(player, new AircraftPayloads.Report(blockPosition(), getId(), PreflightCheck.ofTrain(motion.mass(),
					engines(), cars.size() - 1, tanks(), motion.fuel())));
			case PARK -> park(player);
			case BOARD -> {
			}
		}
	}

	/** Hands the train over to its autopilot or takes it back. */
	public void setAutomatic(boolean wanted) {
		automatic = wanted && motion != null && motion.hasEngines();
		forgetWay();
	}

	/** Gives the autopilot the stations it has to serve. Without any it stops at every station it finds. */
	public void setTimetable(List<String> stops) {
		timetable.setStops(stops);
		forgetWay();
	}

	private boolean takeTimetable(ItemStack stack) {
		if (!stack.is(ModItems.TIMETABLE)) {
			return false;
		}

		setTimetable(TimetableItem.stops(stack));
		return true;
	}

	/** A click with a timetable on any seat gives it to the driver. */
	@Override
	InteractionResult useOnSeat(Player player, InteractionHand hand, SeatEntity seat) {
		ItemStack stack = player.getItemInHand(hand);

		if (!stack.is(ModItems.TIMETABLE)) {
			return super.useOnSeat(player, hand, seat);
		}

		if (!level().isClientSide()) {
			leader().takeTimetable(stack);
			tell(player, leader().timetable.isEmpty() ? "timetable_removed" : "timetable_taken", leader().timetable.stops().size());
		}

		return InteractionResult.SUCCESS;
	}

	private List<CombustionEngine.Design> engines() {
		return cars.stream().flatMap(car -> car.structure().parts().stream()).map(part -> AircraftPlan.kind(part.state())).filter(PartKind::isEngine)
				.map(Blueprint::engine).toList();
	}

	private int tanks() {
		return (int) cars.stream().flatMap(car -> car.structure().parts().stream()).filter(part -> AircraftPlan.kind(part.state()) == PartKind.FUEL_TANK)
				.count();
	}

	private TrainEntity leader() {
		return locomotive == null ? this : locomotive;
	}

	@Override
	FrameEntity lead() {
		return leader();
	}

	@Override
	int carNumber() {
		List<TrainCar> all = leader().cars;
		int number = 0;

		while (number < all.size() && all.get(number).entity() != this) {
			number++;
		}

		return number;
	}

	@Override
	@Nullable FrameEntity car(int number) {
		return number < cars.size() ? cars.get(number).entity() : null;
	}

	@Override
	protected double fuel() {
		TrainEntity leader = leader();
		return leader.motion == null ? 1 : leader.motion.fuel();
	}

	@Override
	protected void setFuel(double share) {
		TrainEntity leader = leader();

		if (leader.motion != null) {
			leader.motion.setFuel(share);
		}
	}

	@Override
	protected double tankBuckets() {
		return leader().tanks() * (double) Blueprint.BUCKETS_PER_TANK;
	}

	@Override
	void left(SeatEntity seat, Entity passenger) {
		super.left(seat, passenger);

		TrainEntity leader = leader();

		if (!level().isClientSide() && leader.motion != null && isPilotSeat(seat) && !leader.automatic) {
			leader.motion.stopEngines();
		}
	}

	/** The car in whose cockpit somebody sits. Trains can be driven from every car that has one. */
	private @Nullable TrainCar driven() {
		for (TrainCar car : cars) {
			if (car.entity() != null && !car.entity().isRemoved() && car.entity().pilot() != null) {
				return car;
			}
		}

		return null;
	}

	/** Whether the driver of a car looks forward along the route. */
	private static boolean looksForward(TrainCar car) {
		return car.entity().attitude().toWorld(Vector3.FORWARD).dot(car.entity().frame().rotation().toWorld(car.axis())) > 0;
	}

	/** Storages of all crates and containers on the train. */
	public List<Storage<ItemVariant>> cargo() {
		List<Storage<ItemVariant>> result = new ArrayList<>();

		for (TrainCar car : cars) {
			TrainEntity shown = car.entity();

			if (shown == null) {
				continue;
			}

			for (BlockEntity blockEntity : shown.blockEntities()) {
				if (blockEntity instanceof KineticBlockEntity) {
					continue; // Machines on board are not cargo space.
				}

				Storage<ItemVariant> storage = blockEntity instanceof Container container ? InventoryStorage.of(container, null)
						: ItemStorage.SIDED.find(level(), blockEntity.getBlockPos(), blockEntity.getBlockState(), blockEntity, Direction.UP);

				if (storage != null) {
					result.add(storage);
				}
			}
		}

		return result;
	}

	@Override
	public void tick() {
		super.tick();

		if (!(level() instanceof ServerLevel server)) {
			glide();
		} else if (locomotive != null) {
			if (locomotive.isRemoved()) {
				discard();
			}
		} else if (route == null || motion == null || cars.isEmpty()) {
			discard();
		} else {
			run(server);
		}
	}

	/** What the train has found ahead of its first wheels. */
	private record Outlook(double limit, double station, @Nullable StationBlockEntity stop, double trackEnd) {
	}

	private void run(ServerLevel level) {
		LevelTrack track = new LevelTrack(level);

		if (tickCount % 20 == 1) {
			addMissingWagons(level);
		}

		if (!route.isIntact(track)) {
			motion.halt();
			broadcastAll();
			return;
		}

		TrainCar driven = driven();

		if (driven == null && !automatic && motion.speed() == 0 && !motion.isRunning()) {
			serveStations(level);
			rest();
			return;
		}

		PilotKeys pressed = driven == null ? PilotKeys.NONE : driven.entity().keys;
		int wish = (pressed.isDown(PilotKeys.Key.FORWARD) ? 1 : 0) - (pressed.isDown(PilotKeys.Key.BACK) ? 1 : 0);
		wish = driven != null && !looksForward(driven) ? -wish : wish;
		// The train rolls on when nobody accelerates, but it never rolls away.
		double brake = driven == null || pressed.isDown(PilotKeys.Key.BRAKE) || wish == 0 && Math.abs(motion.speed()) < 1 ? 1 : 0;
		double top = ServerConfig.get().get(ServerConfig.Option.TRAIN_SPEED);

		if (automatic && !timetable.isEmpty() && !autopilot.isWaiting()) {
			top = Math.min(top, navigate(level, track));
		}

		boolean forward = motion.speed() != 0 ? motion.speed() > 0 : automatic ? autopilot.direction() > 0 : wish >= 0;
		Outlook outlook = look(level, track, forward);

		if (automatic) {
			boolean waited = autopilot.isWaiting();
			Autopilot.Order order = autopilot.decide(new Autopilot.View(outlook.station, outlook.stop == null ? 0 : outlook.stop.waitTicks(),
					outlook.stop != null && outlook.stop.isHolding(), outlook.trackEnd), motion.speed());
			wish = order.wish();
			brake = wish == 0 ? 1 : 0;
			top = Math.min(top, order.limit());

			if (waited && !autopilot.isWaiting()) {
				depart(outlook);
				horn(level);
				wish = 0; // The next look decides where to go.
				brake = 1;
			} else if (!waited && autopilot.isWaiting()) {
				forgetWay();

				if (outlook.stop != null) {
					forEveryone(Deed.TRAIN::award);
				}
			}
		}

		if (pressed.isDown(PilotKeys.Key.POWER)) {
			horn(level);
		}

		hornPause = Math.max(0, hornPause - 1);

		if (wish != 0 && !motion.isRunning() && motion.fuel() > 0) {
			motion.startEngines();
		}

		boolean blocked = motion.isRunning() && work(level);
		double limit = blocked ? 0 : Math.min(top, outlook.limit);
		double way = motion.step(TICK, wish, brake, downhill(), limit, ServerConfig.get().get(ServerConfig.Option.FUEL_CONSUMPTION));
		move(track, way);

		if (Math.abs(motion.speed()) < 0.02) {
			serveStations(level);
		}

		for (TrainCar car : cars) {
			TrainEntity shown = car.entity();

			if (shown != null && !shown.isRemoved()) {
				shown.advance(frameOf(car, 0));
			}
		}

		broadcastAll();
	}

	/** A parked train only tells newcomers from time to time where it is. */
	private void rest() {
		for (TrainCar car : cars) {
			TrainEntity shown = car.entity();

			if (shown != null && !shown.isRemoved() && !shown.frame().equals(shown.previousFrame())) {
				shown.advance(shown.frame());
			}
		}

		if (tickCount % 20 == 0) {
			broadcastAll();
		}
	}

	// Finding the way

	private void forgetWay() {
		way = null;
		planPause = 0;
	}

	private void depart(Outlook outlook) {
		if (outlook.stop != null && outlook.station < 1 && !timetable.isEmpty()) {
			timetable.depart();
			tellEveryone("next_stop", timetable.goal());
		}

		forgetWay();
	}

	private void tellEveryone(String message, Object... values) {
		forEveryone(player -> tell(player, message, values));
	}

	/** Does something for every player on board. */
	private void forEveryone(Consumer<ServerPlayer> action) {
		for (TrainCar car : cars) {
			if (car.entity() != null) {
				car.entity().seats().stream().map(SeatEntity::getFirstPassenger).forEach(passenger -> {
					if (passenger instanceof ServerPlayer player) {
						action.accept(player);
					}
				});
			}
		}
	}

	/**
	 * Keeps the switches ahead in the position the way to the next station needs.
	 *
	 * @return highest speed in m/s that still allows the train to stop before a switch somebody else is using
	 */
	private double navigate(ServerLevel level, LevelTrack track) {
		if (way == null && --planPause <= 0) {
			planPause = PLAN_PAUSE;
			plan(level, track);
		}

		if (way == null) {
			return Double.POSITIVE_INFINITY;
		}

		double wheels = reference + (wayForward ? frontmost() : rearmost());
		double travelled = wayForward ? wheels - wayStart : wayStart - wheels;
		double speed = motion.speed();
		double reach = 24 + 0.8 * speed * speed / Autopilot.BRAKING;

		for (Navigator.Turnout turnout : way.turnouts()) {
			double ahead = turnout.distance() - travelled;
			BlockPos pos = LevelTrack.pos(turnout.rail().cell());

			if (ahead > reach) {
				break;
			}

			if (ahead < 0) {
				continue; // The train is on it or has passed it.
			}

			if (!SwitchYard.of(level).claim(pos, getUUID(), level.getGameTime())) {
				return Autopilot.safeSpeed(ahead - NOSE);
			}

			track.bend(turnout.rail());
		}

		return Double.POSITIVE_INFINITY;
	}

	/** Looks for the next station of the timetable. A standing train may leave in both directions. */
	private void plan(ServerLevel level, LevelTrack track) {
		boolean ahead = autopilot.direction() > 0;
		Navigator.Way first = search(level, track, ahead);
		Navigator.Way second = Math.abs(motion.speed()) < 0.1 ? search(level, track, !ahead) : null;

		if (second != null && (first == null || second.length() < first.length())) {
			autopilot.turn();
			ahead = !ahead;
			first = second;
		}

		way = first;
		wayForward = ahead;
		wayStart = ahead ? route.end() : route.start();
	}

	/** Prefers platforms on which no other train stands. */
	private Navigator.@Nullable Way search(ServerLevel level, LevelTrack track, boolean forward) {
		RailRoute.Piece last = forward ? route.pieces().getLast() : route.pieces().getFirst();
		Rail.End exit = forward ? last.to() : last.from();
		Navigator.Way free = Navigator.find(track, last.rail(), exit, cell -> isGoal(level, cell) && stationAt(level, cell).isFreeFor(this), MOST_RAILS);
		return free != null ? free : Navigator.find(track, last.rail(), exit, cell -> isGoal(level, cell), MOST_RAILS);
	}

	private boolean isGoal(ServerLevel level, Rail.Cell cell) {
		StationBlockEntity station = stationAt(level, cell);
		return station != null && timetable.stopsAt(station.givenName());
	}

	private static @Nullable StationBlockEntity stationAt(ServerLevel level, Rail.Cell cell) {
		return level.getBlockEntity(LevelTrack.pos(cell).below()) instanceof StationBlockEntity station ? station : null;
	}

	private void move(LevelTrack track, double way) {
		double front = frontmost();
		double rear = rearmost();

		if (!route.cover(track, reference + way + rear, reference + way + front)) {
			// The wheels stay on the last piece of rail.
			way = Math.clamp(way, route.start() - reference - rear, route.end() - reference - front);
			motion.halt();
		}

		reference += way;
		route.trim(reference + rear, reference + front);
	}

	/** Share of the weight that pulls the train forward because it stands on slopes. */
	private double downhill() {
		double sum = 0;

		for (TrainCar car : cars) {
			sum -= car.mass() * frameOf(car, 0).rotation().toWorld(car.axis()).y();
		}

		return sum / motion.mass();
	}

	private boolean work(ServerLevel level) {
		boolean waiting = false;

		for (TrainCar car : cars) {
			if (car.entity() != null) {
				waiting |= car.entity().tools.work(level);
			}
		}

		return waiting;
	}

	private Outlook look(ServerLevel level, LevelTrack track, boolean forward) {
		double speed = Math.abs(motion.speed());
		double distance = 16 + 0.6 * speed * speed / Autopilot.BRAKING;
		TrainCar leading = cars.stream().max((a, b) -> forward ? Double.compare(a.front(), b.front()) : Double.compare(b.rear(), a.rear())).orElseThrow();
		double nose = leading.overhang(forward);
		double limit = Double.POSITIVE_INFINITY;
		double station = Double.POSITIVE_INFINITY;
		double trackEnd = Double.POSITIVE_INFINITY;
		StationBlockEntity stop = null;
		List<RailRoute.Ahead> view = route.ahead(track, forward, reference + (forward ? frontmost() : rearmost()), distance);
		List<TrainEntity> others = level.getEntitiesOfClass(TrainEntity.class, getBoundingBox().inflate(distance + 32),
				other -> other.locomotive == null && other != this && other.route != null);

		if (route.pieces().stream().anyMatch(piece -> piece.rail().isCurve())) {
			limit = CURVE_SPEED;
		}

		for (RailRoute.Ahead ahead : view) {
			Rail.Cell cell = ahead.piece().rail().cell();
			BlockPos pos = LevelTrack.pos(cell);

			if (ahead.piece().rail().isCurve()) {
				limit = Math.min(limit, Math.hypot(CURVE_SPEED, Autopilot.safeSpeed(ahead.distance())));
			}

			if (ahead.middle() > -0.3 && stop == null && level.getBlockEntity(pos.below()) instanceof StationBlockEntity found
					&& (!automatic || timetable.stopsAt(found.givenName()))) {
				stop = found;
				station = Math.max(0, ahead.middle());
			}

			boolean occupied = others.stream().anyMatch(other -> other.route.pieces().stream().anyMatch(piece -> piece.rail().cell().equals(cell)));

			if (ahead.distance() > nose && (occupied || isBlocked(level, pos.above()))) {
				limit = Math.min(limit, Autopilot.safeSpeed(ahead.distance() - nose - 1));
				break;
			}
		}

		RailRoute.Ahead last = view.isEmpty() ? null : view.getLast();

		if (last != null && last.distance() + last.piece().length() < distance && last.piece().rail().next(track, last.piece().to()) == null) {
			double end = last.distance() + last.piece().length() - 0.5;
			limit = Math.min(limit, Autopilot.safeSpeed(end));

			// Rails that are not loaded yet are not the end of the line.
			if (level.isLoaded(LevelTrack.pos(last.piece().rail().cell()).relative(Direction.getApproximateNearest(last.piece().to().x(), 0,
					last.piece().to().z())))) {
				trackEnd = Math.max(0, end);
			}
		}

		return new Outlook(limit, station, stop, trackEnd);
	}

	private static boolean isBlocked(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return !state.isAir() && !state.getCollisionShape(level, pos).isEmpty();
	}

	/** Lets all stations below the standing train load and unload. */
	private void serveStations(ServerLevel level) {
		for (RailRoute.Piece piece : route.pieces()) {
			if (level.getBlockEntity(LevelTrack.pos(piece.rail().cell()).below()) instanceof StationBlockEntity station) {
				station.serve(level, this);
			}
		}
	}

	private void horn(ServerLevel level) {
		if (hornPause == 0) {
			hornPause = HORN_PAUSE;
			WorldEffects.sound(level, blockPosition(), ModSounds.TRAIN_HORN, 2.0, 1.0);
		}
	}

	private void broadcastAll() {
		for (TrainCar car : cars) {
			if (car.entity() != null && !car.entity().isRemoved()) {
				car.entity().broadcast();
			}
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		super.remove(reason);

		if (!level().isClientSide() && locomotive == null) {
			cars.stream().map(TrainCar::entity).filter(shown -> shown != null && shown != this).forEach(Entity::discard);
		}
	}

	// News for the players

	@Override
	protected AircraftPayloads.State describe() {
		TrainEntity leader = leader();
		TrainMotion shared = leader.motion;
		Vector3 velocity = frame().position().minus(previousFrame().position()).times(1 / TICK);
		Rotation turned = previousFrame().rotation().inverse().times(frame().rotation());
		double sign = turned.w() < 0 ? -1 : 1;
		Vector3 rate = new Vector3(turned.x(), turned.y(), turned.z()).times(2 * sign / TICK);
		List<Float> angles = new ArrayList<>();

		for (BlockPos bogie : TrainCar.bogies(structure())) {
			angles.add(leader.bogieAngle(this, bogie));
		}

		Rotation attitude = attitude();
		boolean own = leader == this;
		FlightTelemetry readings = new FlightTelemetry(shared == null ? 0 : Math.abs(shared.speed()), frame().position().y(), velocity.y(),
				Math.floorMod((int) Math.round(Math.toDegrees(attitude.yaw()) + 180), 360), Math.toDegrees(attitude.pitch()), 0,
				shared == null || !own ? 0 : shared.engineRpm(), shared == null ? 20 : shared.hottest(), shared == null ? 0 : shared.throttle(),
				shared == null ? 0 : shared.fuel(), 1, 1, false, true);
		return new AircraftPayloads.State(getId(), frame().position(), frame().rotation(), velocity, rate, angles, Vector3.ZERO, readings,
				leader.automatic, shared != null && shared.isRunning());
	}

	/** Angle in radians by which a bogie is turned against its car. */
	private float bogieAngle(TrainEntity shown, BlockPos bogie) {
		TrainCar car = cars.stream().filter(candidate -> candidate.entity() == shown).findFirst().orElse(null);

		if (car == null || route == null) {
			return 0;
		}

		double place = reference + car.place(TrainCar.contact(bogie));
		Vector3 way = shown.frame().rotation().toBody(route.at(place + 0.5).minus(route.at(place - 0.5)));
		double angle = Math.atan2(way.x(), way.z()) - Math.atan2(car.axis().x(), car.axis().z());
		return (float) Math.IEEEremainder(angle, 2 * Math.PI);
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);

		if (route != null || locomotive != null) {
			ServerPlayNetworking.send(player, describe());
		}
	}

	@Override
	protected void animate(AircraftPayloads.State shown) {
		List<BlockPos> bogies = TrainCar.bogies(structure());
		Vector3 local = frame().rotation().toBody(shown.velocity());

		for (int index = 0; index < bogies.size(); index++) {
			AircraftPartBlockEntity part = movingPart(bogies.get(index));

			if (part != null) {
				Direction front = part.getBlockState().getValue(DirectedPartBlock.FACING);
				part.steer(index < shown.rpm().size() ? shown.rpm().get(index) : 0);
				part.turn((float) (local.dot(new Vector3(front.getStepX(), 0, front.getStepZ())) * TICK / WHEEL_RADIUS));
			}
		}

		double speed = shown.velocity().length();
		untilClack -= speed * TICK;

		if (untilClack <= 0 && speed > 0.5) {
			untilClack = 4;
			level().playLocalSound(getX(), getY(), getZ(), ModSounds.RAIL_CLACK, SoundSource.NEUTRAL,
					(float) Math.min(1, 0.3 + speed / 20) * ClientBridge.effects().volume(), 0.9F + 0.2F * random.nextFloat(), false);
		}
	}

	@Override
	public boolean isGroundVehicle() {
		return true;
	}

	@Override
	public boolean isTrain() {
		return true;
	}

	// Storage

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		if (route == null || motion == null || locomotive != null) {
			return;
		}

		ValueOutput.ValueOutputList list = output.childrenList("Cars");
		cars.forEach(car -> car.save(list.addChild()));
		int[] rails = new int[route.pieces().size() * 9];
		int next = 0;

		for (RailRoute.Piece piece : route.pieces()) {
			Rail.Cell cell = piece.rail().cell();

			for (int value : new int[] {cell.x(), cell.y(), cell.z(), piece.from().x(), piece.from().z(), piece.from().raised() ? 1 : 0, piece.to().x(),
					piece.to().z(), piece.to().raised() ? 1 : 0}) {
				rails[next++] = value;
			}
		}

		output.putIntArray("Rails", rails);
		output.putDouble("RouteStart", route.start());
		output.putDouble("Reference", reference);
		output.putDouble("Speed", motion.speed());
		output.putDouble("Fuel", motion.fuel());
		output.putBoolean("Running", motion.isRunning());
		output.putBoolean("Automatic", automatic);
		output.putInt("Direction", autopilot.direction());
		output.putBoolean("Waiting", autopilot.isWaiting());
		output.putInt("WaitingTicks", autopilot.left());
		output.store("Stops", Codec.STRING.listOf(), timetable.stops());
		output.putInt("NextStop", timetable.next());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		cars.clear();

		for (ValueInput child : input.childrenListOrEmpty("Cars")) {
			cars.add(TrainCar.load(child));
		}

		int[] rails = input.getIntArray("Rails").orElse(new int[0]);

		if (cars.isEmpty() || rails.length < 9) {
			return;
		}

		List<RailRoute.Piece> pieces = new ArrayList<>();

		for (int at = 0; at + 8 < rails.length; at += 9) {
			Rail.End from = new Rail.End(rails[at + 3], rails[at + 4], rails[at + 5] != 0);
			Rail.End to = new Rail.End(rails[at + 6], rails[at + 7], rails[at + 8] != 0);
			pieces.add(new RailRoute.Piece(new Rail(new Rail.Cell(rails[at], rails[at + 1], rails[at + 2]), from, to), from, to));
		}

		route = RailRoute.restore(pieces, input.getDoubleOr("RouteStart", 0));
		reference = input.getDoubleOr("Reference", 0);
		begin(engines(), tanks());
		motion.setSpeed(input.getDoubleOr("Speed", 0));
		motion.setFuel(input.getDoubleOr("Fuel", 0));

		if (input.getBooleanOr("Running", false)) {
			motion.resumeRunning();
		}

		automatic = input.getBooleanOr("Automatic", false);
		autopilot.restore(input.getIntOr("Direction", 1), input.getBooleanOr("Waiting", false), input.getIntOr("WaitingTicks", 0));
		timetable.restore(input.read("Stops", Codec.STRING.listOf()).orElse(List.of()), input.getIntOr("NextStop", 0));
		setStructure(cars.getFirst().structure());
		cars.getFirst().show(this);
		place(frameOf(cars.getFirst(), 0));
	}
}
