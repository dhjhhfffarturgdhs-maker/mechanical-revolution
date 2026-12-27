package dev.mechanicalrevolution.redstone;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class RadioChannelsTest {
	private final RadioChannels<Integer> air = new RadioChannels<>((first, second) -> (first - second) * (double) (first - second), 100);

	@Test
	void strongestSignalOfTheChannelWins() {
		air.send(3, 0, 7, 10);
		air.send(3, 50, 12, 10);
		air.send(4, 1, 15, 10);
		assertEquals(12, air.receive(3, 20, 10));
		assertEquals(15, air.receive(4, 20, 10));
		assertEquals(0, air.receive(5, 20, 10));
	}

	@Test
	void distanceMatters() {
		air.send(1, 0, 15, 0);
		assertEquals(15, air.receive(1, 100, 0));
		assertEquals(0, air.receive(1, 101, 0));
	}

	@Test
	void silentTransmittersAreForgotten() {
		air.send(1, 0, 15, 100);
		assertEquals(15, air.receive(1, 5, 100 + RadioChannels.SILENCE));
		assertEquals(0, air.receive(1, 5, 101 + RadioChannels.SILENCE));
		air.send(1, 0, 15, 200);
		air.send(1, 0, 0, 201);
		assertEquals(0, air.receive(1, 5, 201));
	}

	@Test
	void olderWorldsDoNotKeepOldSignals() {
		air.send(1, 0, 15, 5000);
		assertEquals(0, air.receive(1, 5, 10), "the clock of a world can be set back");
	}

	@Test
	void listsWhoIsOnTheAir() {
		air.send(7, 60, 1, 10);
		air.send(7, 10, 1, 10);
		air.send(7, 500, 1, 10);
		air.send(8, 11, 1, 10);
		assertEquals(List.of(10, 60), air.senders(7, 0, 10));
		air.send(7, 60, 1, 14);
		assertEquals(List.of(60), air.senders(7, 0, 11 + RadioChannels.SILENCE));
		assertEquals(List.of(), air.senders(9, 0, 10));
	}
}
