package dev.mechanicalrevolution.mechanics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.mechanicalrevolution.power.GovernedSource;

class MechanicalGraphTest {
	private static final double DT = RotationUnits.TICK_SECONDS;
	private static final MechanicalSpec SHAFT = new MechanicalSpec(0.05, 0.05, 0.0, 512, 5000);
	private static final double SMALL = 0.5;
	private static final double LARGE = 1.5;

	private final MechanicalGraph graph = new MechanicalGraph();

	private static GovernedSource motor(double rpm, double torque) {
		GovernedSource source = new GovernedSource();
		source.set(rpm, torque, 1);
		return source;
	}

	private MechanicalNode shaft(long id, long... neighbours) {
		List<MechanicalPort> ports = new ArrayList<>();

		for (long neighbour : neighbours) {
			ports.add(MechanicalPort.shaft(neighbour));
		}

		return graph.put(id, SHAFT, ports, null, null);
	}

	private MechanicalNode part(long id, TorqueSource source, MechanicalLoad load, MechanicalPort... ports) {
		return graph.put(id, SHAFT, List.of(ports), source, load);
	}

	private List<NetworkEvent> run(double seconds) {
		List<NetworkEvent> events = new ArrayList<>();

		for (int tick = 0; tick < Math.round(seconds / DT); tick++) {
			events.addAll(graph.tick(DT));
		}

		return events;
	}

	private double rpm(long id) {
		return graph.node(id).rpm();
	}

	private NetworkSnapshot network(long id) {
		return graph.node(id).network().snapshot();
	}

	@Test
	void motorBringsConnectedShaftsToItsRatedSpeed() {
		part(1, motor(60, 50), null, MechanicalPort.shaft(2));
		shaft(2, 1, 3);
		shaft(3, 2);
		run(5);

		assertEquals(60, rpm(3), 60 * 0.05);
		assertEquals(rpm(1), rpm(3), 1.0e-9);
		assertEquals(NetworkStatus.RUNNING, network(3).status());
	}

	@Test
	void meshingGearsReverseDirectionAndFollowTheirRadii() {
		part(1, motor(90, 50), null, MechanicalPort.mesh(2, SMALL));
		part(2, null, null, MechanicalPort.mesh(1, LARGE), MechanicalPort.mesh(3, LARGE));
		part(3, null, null, MechanicalPort.mesh(2, SMALL));
		run(5);

		assertEquals(-rpm(1) / 3.0, rpm(2), 1.0e-9, "a gear three times as large turns three times slower, backwards");
		assertEquals(rpm(1), rpm(3), 1.0e-9, "the second mesh restores speed and direction");
	}

	@Test
	void connectionNeedsBothSides() {
		part(1, motor(60, 50), null, MechanicalPort.shaft(2));
		part(2, null, null);
		part(3, motor(60, 50), null, MechanicalPort.shaft(4));
		part(4, null, null, MechanicalPort.mesh(3, SMALL));
		run(3);

		assertEquals(0, rpm(2), "a part without a socket on that side does not connect");
		assertEquals(0, rpm(4), "an axle does not connect to gear teeth");
		assertNotSame(graph.node(1).network(), graph.node(2).network());
	}

	@Test
	void gearsOfTheWrongSizeDoNotMesh() {
		// Both are small wheels, but each of them stands where it would need a large one.
		part(1, motor(60, 50), null, new MechanicalPort(2, Coupling.MESH, SMALL, 1, 3));
		part(2, null, null, new MechanicalPort(1, Coupling.MESH, SMALL, 1, 3));
		run(3);
		assertEquals(0, rpm(2));

		part(2, null, null, new MechanicalPort(1, Coupling.MESH, LARGE, 3, 1));
		run(3);
		assertEquals(60 * SMALL / LARGE, -rpm(2), 3);
	}

	@Test
	void weakMotorCannotRunSeveralMachines() {
		MechanicalLoad machine = speed -> 40;
		part(1, motor(60, 50), null, MechanicalPort.shaft(2));
		part(2, null, machine, MechanicalPort.shaft(1), MechanicalPort.shaft(3));
		shaft(3, 2);
		run(5);
		assertEquals(60, rpm(2), 3, "one machine is fine");
		assertEquals(0.8, network(2).stress(), 0.02);

		part(3, null, machine, MechanicalPort.shaft(2));
		List<NetworkEvent> events = run(4);
		assertEquals(0, rpm(2), 1.0e-9, "two machines stop the motor");
		assertTrue(events.stream().anyMatch(NetworkEvent.Tripped.class::isInstance), "the protection trips");
	}

	@Test
	void strongerMotorRunsTheSameMachines() {
		part(1, motor(60, 200), null, MechanicalPort.shaft(2));
		part(2, null, speed -> 40, MechanicalPort.shaft(1), MechanicalPort.shaft(3));
		part(3, null, speed -> 40, MechanicalPort.shaft(2));
		run(5);

		assertEquals(60, rpm(3), 3);
		assertFalse(network(3).status().isFault());
	}

	@Test
	void gearingDownTradesSpeedForTorque() {
		// The load needs more torque than the motor has, so a direct drive could never move it.
		part(1, motor(90, 50), null, MechanicalPort.mesh(2, SMALL));
		part(2, null, speed -> 120, MechanicalPort.mesh(1, LARGE));
		run(8);

		assertEquals(30, Math.abs(rpm(2)), 1.5);
		assertEquals(0.8, network(1).stress(), 0.03);
		assertEquals(120 / 3.0, graph.node(1).transmittedTorque(), 1.0);
		assertEquals(120, graph.node(2).transmittedTorque(), 1.0);
	}

	@Test
	void powerInEqualsPowerOutAtSteadySpeed() {
		part(1, motor(90, 50), null, MechanicalPort.mesh(2, SMALL));
		part(2, null, speed -> 60 + 2 * speed, MechanicalPort.mesh(1, LARGE));
		run(20);

		double machineSpeed = Math.abs(graph.node(2).omega());
		double useful = (60 + 2 * machineSpeed) * machineSpeed;
		double friction = 0.05 * (Math.abs(graph.node(1).omega()) + machineSpeed);
		assertEquals(useful + friction, network(1).power(), 0.001 * useful);
	}

	@Test
	void flywheelKeepsMachinesTurningAfterTheDriveStops() {
		GovernedSource motor = motor(120, 100);
		MechanicalSpec flywheel = new MechanicalSpec(40, 0.2, 0, 512, 5000);
		part(1, motor, null, MechanicalPort.shaft(2));
		graph.put(2, flywheel, List.of(MechanicalPort.shaft(1)), null, speed -> 10);
		run(30);
		double stored = network(1).storedEnergy();
		assertEquals(120, rpm(2), 6);

		motor.switchOff();
		run(1);
		assertEquals(NetworkStatus.COASTING, network(1).status());
		// Constant braking torque: speed falls linearly by torque / inertia.
		double omegaBefore = Math.sqrt(2 * stored / network(1).inertia());
		double expected = omegaBefore - (10 + 0.25) / network(1).inertia();
		assertEquals(expected, graph.node(2).omega(), 0.02);

		run(120);
		assertEquals(0, rpm(2));
		assertEquals(NetworkStatus.IDLE, network(1).status());
	}

	@Test
	void engagingAClutchConservesAngularMomentum() {
		MechanicalSpec heavy = new MechanicalSpec(30, 0.0, 0, 512, 5000);
		MechanicalSpec light = new MechanicalSpec(10, 0.0, 0, 512, 5000);
		graph.put(1, heavy, List.of(), null, null);
		graph.put(2, light, List.of(MechanicalPort.shaft(1)), null, null);
		graph.restoreSpeed(1, 8);
		run(0.05);
		assertEquals(8, graph.node(1).omega(), 1.0e-9);
		assertEquals(0, graph.node(2).omega());

		graph.setPorts(1, List.of(MechanicalPort.shaft(2)));
		run(0.05);
		assertEquals(30 * 8 / 40.0, graph.node(1).omega(), 1.0e-9);
		assertSame(graph.node(1).network(), graph.node(2).network());

		graph.setPorts(1, List.of());
		run(0.05);
		assertEquals(6, graph.node(1).omega(), 1.0e-9, "both halves keep turning after the clutch opens");
		assertEquals(6, graph.node(2).omega(), 1.0e-9);
		assertNotSame(graph.node(1).network(), graph.node(2).network());
	}

	@Test
	void momentumIsConservedThroughGearsAsWell() {
		MechanicalSpec disc = new MechanicalSpec(10, 0.0, 0, 512, 5000);
		graph.put(1, disc, List.of(MechanicalPort.mesh(2, SMALL)), null, null);
		graph.put(2, disc, List.of(MechanicalPort.mesh(1, LARGE)), null, null);
		graph.restoreSpeed(1, 9);
		run(0.05);
		// Generalised momentum 10·9 spread over 10 + 10/9.
		assertEquals(90 / (10 + 10 / 9.0), graph.node(1).omega(), 1.0e-9);
		assertEquals(-graph.node(1).omega() / 3, graph.node(2).omega(), 1.0e-9);
	}

	@Test
	void conflictingGearPathsJam() {
		// Equal gears in a triangle cannot turn.
		part(1, motor(60, 50), null, MechanicalPort.mesh(2, SMALL), MechanicalPort.mesh(3, SMALL));
		part(2, null, null, MechanicalPort.mesh(1, SMALL), MechanicalPort.mesh(3, SMALL));
		part(3, null, null, MechanicalPort.mesh(1, SMALL), MechanicalPort.mesh(2, SMALL));
		List<NetworkEvent> events = run(1);

		assertEquals(1, events.stream().filter(NetworkEvent.Jammed.class::isInstance).count());
		assertEquals(NetworkStatus.JAMMED, network(1).status());
		assertEquals(0, rpm(1));

		graph.remove(3);
		run(3);
		assertEquals(60, rpm(1), 3, "removing the extra gear frees the train");
	}

	@Test
	void consistentLoopsAreFine() {
		// Four equal gears in a square: neighbours turn in opposite directions all the way round.
		for (long id = 0; id < 4; id++) {
			part(id, id == 0 ? motor(60, 50) : null, null,
					MechanicalPort.mesh((id + 1) % 4, SMALL), MechanicalPort.mesh((id + 3) % 4, SMALL));
		}

		run(3);
		assertEquals(60, rpm(0), 3);
		assertEquals(-rpm(0), rpm(1), 1.0e-9);
		assertEquals(rpm(0), rpm(2), 1.0e-9);
	}

	@Test
	void protectionRearmsAndRecoversOnceTheLoadIsGone() {
		boolean[] blocked = {true};
		part(1, motor(60, 50), null, MechanicalPort.shaft(2));
		part(2, null, speed -> blocked[0] ? 500 : 5, MechanicalPort.shaft(1));
		List<NetworkEvent> events = run(4);
		assertEquals(NetworkStatus.TRIPPED, network(1).status());
		assertTrue(events.getFirst() instanceof NetworkEvent.Tripped tripped && tripped.stress() > 9);

		blocked[0] = false;
		events = run(10);
		assertTrue(events.stream().anyMatch(NetworkEvent.Rearmed.class::isInstance));
		assertEquals(60, rpm(2), 3);
	}

	@Test
	void withoutProtectionTheNetworkJustStalls() {
		graph.setSettings(new NetworkSettings(1.0, 60, 100, false, true, 20));
		part(1, motor(60, 50), null, MechanicalPort.shaft(2));
		part(2, null, speed -> 500, MechanicalPort.shaft(1));
		assertTrue(run(30).isEmpty());
		assertEquals(NetworkStatus.STALLED, network(1).status());
	}

	@Test
	void theWeakestShaftFailsFirst() {
		MechanicalSpec wood = new MechanicalSpec(0.05, 0.05, 0, 256, 100);
		part(1, motor(60, 400), null, MechanicalPort.shaft(2));
		graph.put(2, wood, List.of(MechanicalPort.shaft(1), MechanicalPort.shaft(3)), null, null);
		part(3, null, speed -> 200, MechanicalPort.shaft(2));
		List<NetworkEvent> events = run(19);
		assertTrue(events.isEmpty(), "twice the rated torque is survivable for a while");
		assertEquals(2.0, graph.node(2).torqueLoad(), 0.02);
		assertTrue(graph.node(2).wear() > 0.8);

		events = run(3);
		NetworkEvent.PartFailed failure = (NetworkEvent.PartFailed) events.getFirst();
		assertEquals(2, failure.node());
		assertEquals(NetworkEvent.FailureCause.TORQUE, failure.cause());
	}

	@Test
	void turningTooFastWearsPartsToo() {
		MechanicalSpec wood = new MechanicalSpec(0.05, 0.05, 0, 128, 100000);
		part(1, motor(256, 100), null, MechanicalPort.shaft(2));
		graph.put(2, wood, List.of(MechanicalPort.shaft(1)), null, null);
		NetworkEvent.PartFailed failure = (NetworkEvent.PartFailed) run(25).getFirst();
		assertEquals(2, failure.node());
		assertEquals(NetworkEvent.FailureCause.SPEED, failure.cause());
	}

	@Test
	void wearHealsWhenThePartIsNoLongerOverloaded() {
		shaft(1);
		graph.node(1).setWear(0.5);
		part(1, motor(60, 10), null);
		run(20);
		assertEquals(0.3, graph.node(1).wear(), 0.02);
	}

	@Test
	void opposingMotorsWorkAgainstEachOther() {
		part(1, motor(60, 100), null, MechanicalPort.shaft(2));
		GovernedSource backwards = new GovernedSource();
		backwards.set(60, 70, -1);
		part(2, backwards, null, MechanicalPort.shaft(1));
		run(10);
		assertTrue(rpm(1) > 0, "the stronger motor wins");
		assertEquals(0.7, network(1).stress(), 0.02);
	}

	@Test
	void savedSpeedSurvivesReloading() {
		part(1, motor(60, 50), null, MechanicalPort.shaft(2));
		shaft(2, 1);
		run(5);
		double omega = graph.node(2).omega();

		MechanicalGraph reloaded = new MechanicalGraph();
		reloaded.put(1, SHAFT, List.of(MechanicalPort.shaft(2)), motor(60, 50), null);
		reloaded.put(2, SHAFT, List.of(MechanicalPort.shaft(1)), null, null);
		reloaded.restoreSpeed(1, omega);
		reloaded.restoreSpeed(2, omega);
		reloaded.tick(DT);
		assertEquals(omega, reloaded.node(2).omega(), 0.05);
	}

	@Test
	void solverStaysStableForExtremeCombinations() {
		MechanicalSpec needle = new MechanicalSpec(1.0e-6, 0, 0, 1.0e6, 1.0e9);
		graph.put(1, needle, List.of(MechanicalPort.shaft(2, 100.0)), motor(1500, 1.0e6), null);
		graph.put(2, needle, List.of(MechanicalPort.shaft(1)), null, speed -> 3 * speed);

		for (int tick = 0; tick < 400; tick++) {
			graph.tick(DT);
			double omega = graph.node(1).omega();
			assertTrue(Double.isFinite(omega) && omega >= 0);
			assertTrue(rpm(1) <= 1500.0001, "the governor speed is never exceeded, got " + rpm(1));
		}

		assertEquals(100, rpm(2) / rpm(1), 1.0e-6);
		assertNotNull(graph.node(2).network());
	}
}
