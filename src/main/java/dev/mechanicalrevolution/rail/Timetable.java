package dev.mechanicalrevolution.rail;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

/** The stations a train has to serve, again and again in the same order. Without any it stops everywhere. */
public final class Timetable {
	public static final int MOST_STOPS = 10;
	public static final int LONGEST_NAME = 32;

	private List<String> stops = List.of();
	private int next;

	/** Leaves out everything that cannot be the name of a station. */
	public static List<String> clean(List<String> names) {
		List<String> result = new ArrayList<>();

		for (String name : names) {
			String clean = cleanName(name);

			if (!clean.isEmpty() && result.size() < MOST_STOPS) {
				result.add(clean);
			}
		}

		return List.copyOf(result);
	}

	/** Removes signs that cannot be seen and shortens the rest. */
	public static String cleanName(String name) {
		StringBuilder result = new StringBuilder();
		name.codePoints().filter(sign -> !Character.isISOControl(sign) && sign != '§').limit(LONGEST_NAME).forEach(result::appendCodePoint);
		return result.toString().strip();
	}

	public List<String> stops() {
		return stops;
	}

	/** Starts a new timetable with its first station. */
	public void setStops(List<String> wanted) {
		restore(wanted, 0);
	}

	public void restore(List<String> wanted, int savedNext) {
		stops = clean(wanted);
		next = savedNext >= 0 && savedNext < stops.size() ? savedNext : 0;
	}

	public boolean isEmpty() {
		return stops.isEmpty();
	}

	/** Number of the station the train is heading for. */
	public int next() {
		return next;
	}

	/** Name of the station the train is heading for, or null when it stops everywhere. */
	public @Nullable String goal() {
		return stops.isEmpty() ? null : stops.get(next);
	}

	/** Whether the train has to stop at a station it is passing. */
	public boolean stopsAt(String station) {
		return stops.isEmpty() || stops.get(next).equals(station);
	}

	/** Call when the train leaves the station it was heading for. */
	public void depart() {
		next = stops.isEmpty() ? 0 : (next + 1) % stops.size();
	}
}
