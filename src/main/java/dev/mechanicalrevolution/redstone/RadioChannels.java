package dev.mechanicalrevolution.redstone;

import java.util.HashMap;
import java.util.Map;

/**
 * Everything that is on the air in one world. Transmitters repeat their signal all the time, so nothing has to be cleaned up
 * when one of them disappears: whoever falls silent is forgotten after a moment.
 *
 * @param <P> kind of position
 */
public final class RadioChannels<P> {
	/** After this many ticks without news a transmitter counts as switched off. */
	static final int SILENCE = 5;

	/** Tells how far two places are apart. */
	@FunctionalInterface
	public interface Distance<P> {
		double squared(P first, P second);
	}

	private record Message(int strength, long time) {
	}

	private final Map<Integer, Map<P, Message>> channels = new HashMap<>();
	private final Distance<P> distance;
	private final double range;

	/**
	 * @param range how far a signal reaches
	 */
	public RadioChannels(Distance<P> distance, double range) {
		this.distance = distance;
		this.range = range;
	}

	/** Sends a signal from 0 to 15. Has to be repeated every few ticks. */
	public void send(int channel, P from, int strength, long time) {
		Map<P, Message> messages = channels.computeIfAbsent(channel, key -> new HashMap<>());

		if (strength > 0) {
			messages.put(from, new Message(strength, time));
		} else {
			messages.remove(from);
		}
	}

	/** The strongest signal that arrives at a place. */
	public int receive(int channel, P at, long time) {
		Map<P, Message> messages = channels.get(channel);

		if (messages == null) {
			return 0;
		}

		messages.values().removeIf(message -> time - message.time > SILENCE || message.time > time);

		if (messages.isEmpty()) {
			channels.remove(channel);
			return 0;
		}

		return messages.entrySet().stream().filter(entry -> distance.squared(entry.getKey(), at) <= range * range)
				.mapToInt(entry -> entry.getValue().strength).max().orElse(0);
	}
}
