package dev.dynamicnature.configuration;

/**
 * The settings that limit how much the server works.
 *
 * @param simulationInterval ticks between two steps of the weather simulation; 20 is once per second
 * @param columnsPerTick     block columns checked per tick for snow and ice, in one dimension
 * @param processingRadius   distance in chunks around players in which snow and ice change
 * @param syncSeconds        seconds between two routine packets to every client; changes are always sent at once
 */
public record PerformanceRules(int simulationInterval, int columnsPerTick, int processingRadius, int syncSeconds) {
    public static final PerformanceRules DEFAULT = new PerformanceRules(20, 96, 8, 15);
}
