package dev.dynamicnature.simulation;

import dev.dynamicnature.configuration.NatureSettings;
import dev.dynamicnature.environment.SnowAndIce;
import dev.dynamicnature.environment.StormDamage;
import dev.dynamicnature.environment.WindForces;
import dev.dynamicnature.networking.Network;
import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.seasons.SeasonRules;
import dev.dynamicnature.storms.LightningDirector;
import dev.dynamicnature.storms.StormManager;
import dev.dynamicnature.temperature.LocalClimate;
import dev.dynamicnature.temperature.TemperatureModel;
import dev.dynamicnature.tornado.TornadoSpawner;
import dev.dynamicnature.weather.ClimateZone;
import dev.dynamicnature.weather.WeatherProfile;
import dev.dynamicnature.weather.WeatherState;
import dev.dynamicnature.weather.WeatherTuning;
import dev.dynamicnature.weather.WeatherType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The bridge between the simulation and one real dimension on the server.
 *
 * <p>Every tick it asks: is it time for the next step? If so, it collects the players, runs the
 * {@link NatureSimulation}, saves the result, tells the clients, and lets lightning, snow, wind and tornadoes act on
 * the world.</p>
 */
public final class ServerNature implements NatureView {
    private static final Map<ServerLevel, ServerNature> ACTIVE = new ConcurrentHashMap<>();
    private static final int TICKS_PER_SECOND = 20;
    /** Vanilla's own weather timer is kept this far away from zero, so that it never changes the weather itself. */
    private static final int VANILLA_TIMER = 12000;

    private final ServerLevel level;
    private final NatureSavedData saved;
    private final NatureSimulation simulation;
    private final Random random = new Random();
    private final SnowAndIce snowAndIce = new SnowAndIce();
    private final SyncPlanner planner = new SyncPlanner();

    private NatureSnapshot snapshot;
    private ClimateZone region = ClimateZone.TEMPERATE;
    private int ticksSinceStep;
    private long lastDayTime;
    private boolean vanillaKnown;
    private boolean vanillaRain;
    private boolean vanillaThunder;

    private ServerNature(ServerLevel level) {
        this.level = level;
        this.saved = NatureSavedData.of(level);
        NatureSnapshot start = saved.isFresh() ? firstDay(NatureSettings.get().seasons()) : saved.snapshot();
        this.simulation = new NatureSimulation(level.getSeed(), random, start);
        this.simulation.tune(tuning(NatureSettings.get()));
        this.snapshot = simulation.snapshot();
    }

    private static NatureSnapshot firstDay(SeasonRules rules) {
        NatureSnapshot standard = NatureSnapshot.DEFAULT;
        return new NatureSnapshot(rules.calendar().tickInYear(rules.start(), 0.0), rules.calendar(), standard.weather(),
                standard.air(), 0.0, List.of(), standard.tuning());
    }

    /** The nature of a dimension, or {@code null} if the mod is not active there. */
    public static @Nullable ServerNature get(ServerLevel level) {
        return ACTIVE.get(level);
    }

    static void open(ServerLevel level) {
        String name = level.dimension().identifier().toString();
        if (NatureSettings.get().dimensions().contains(name)) ACTIVE.put(level, new ServerNature(level));
    }

    static void close(ServerLevel level) {
        ACTIVE.remove(level);
    }

    static void closeAll() {
        ACTIVE.clear();
        LocalClimate.forgetZones();
    }

    void tick() {
        NatureSettings settings = NatureSettings.get();
        ticksSinceStep++;
        adoptForeignWeather(settings);
        if (ticksSinceStep >= settings.performance().simulationInterval()) step(settings);
        if (level.players().isEmpty()) return;

        snowAndIce.tick(level, snapshot, settings);
        WindForces.tick(level, snapshot, settings);
    }

    private void step(NatureSettings settings) {
        int passed = ticksSinceStep;
        ticksSinceStep = 0;

        List<ServerPlayer> players = activePlayers();
        List<StormManager.Spot> spots = new ArrayList<>(players.size());
        List<ClimateZone> zones = new ArrayList<>(players.size());
        for (ServerPlayer player : players) {
            spots.add(new StormManager.Spot(player.getX(), player.getZ()));
            zones.add(LocalClimate.zone(level, player.blockPosition()));
        }
        // Without players the climate of the last region is kept.
        if (!zones.isEmpty()) region = ClimateZone.average(zones);

        simulation.tune(tuning(settings));
        boolean newWeather = simulation.tick(passed, level.getDayTime(), region, spots, settings.seasons(), settings.weather());
        publish();
        applyVanillaWeather();
        if (newWeather) onNewWeather(settings);

        TornadoSpawner.removeLeftBehind(level);
        double seconds = passed / (double) TICKS_PER_SECOND;
        if (!players.isEmpty()) {
            LightningDirector.step(level, this, players, settings.weather().lightning(), seconds, random);
            StormDamage.step(level, this, players, settings.environment(), random);
            TornadoSpawner.step(level, snapshot, settings, seconds, random);
        }
        long dayTime = level.getDayTime();
        boolean daysPass = dayTime != lastDayTime;
        lastDayTime = dayTime;
        if (planner.isDue(snapshot, passed, daysPass, settings.performance().syncSeconds() * TICKS_PER_SECOND)) synchronize();
    }

    private static WeatherTuning tuning(NatureSettings settings) {
        return new WeatherTuning(settings.weather().stormIntensity(), settings.weather().wind(),
                settings.environment().windMovesEntities(), settings.tornado().liftPlayers());
    }

    private List<ServerPlayer> activePlayers() {
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.isAlive()) players.add(player);
        }
        return players;
    }

    private void onNewWeather(NatureSettings settings) {
        if (snapshot.weather().type() == WeatherType.TORNADO && settings.tornado().enabled()) {
            TornadoSpawner.spawnSomewhere(level, snapshot, settings.tornado(), null, random);
        } else if (!snapshot.weather().type().hasStormCells()) {
            TornadoSpawner.dissipateAll(level);
        }
    }

    /** Copies the state of the simulation to the place where everybody can read it, and into the save file. */
    private void publish() {
        snapshot = simulation.snapshot();
        saved.update(snapshot);
    }

    public void synchronize() {
        planner.sent(snapshot);
        Network.sendNature(level, snapshot);
    }

    /**
     * Keeps Minecraft's own rain and thunder switches in step with the simulation. Crops, fire, fishing, sleeping,
     * monsters and other mods all read these switches.
     */
    private void applyVanillaWeather() {
        WeatherState weather = snapshot.weather();
        vanillaRain = weather.mixWithIntensity(WeatherProfile::precipitation) > 0.12;
        vanillaThunder = vanillaRain && weather.mixWithIntensity(WeatherProfile::thunder) > 0.3;
        vanillaKnown = true;
        // Other dimensions only mirror the switches of the overworld.
        if (level.dimension() == Level.OVERWORLD) {
            level.setWeatherParameters(vanillaRain ? 0 : VANILLA_TIMER, vanillaRain ? VANILLA_TIMER : 0, vanillaRain, vanillaThunder);
        }
    }

    /**
     * Notices when something else has changed the weather: the vanilla command {@code /weather}, players who slept
     * through a storm, or another mod. The simulation then takes over that wish instead of fighting against it.
     */
    private void adoptForeignWeather(NatureSettings settings) {
        if (!vanillaKnown || level.dimension() != Level.OVERWORLD) return;
        boolean rain = level.getLevelData().isRaining();
        boolean thunder = level.getLevelData().isThundering();
        if (rain == vanillaRain && thunder == vanillaThunder) return;

        double celsius = TemperatureModel.dailyMean(region, snapshot.date().blend());
        WeatherType type = WeatherType.CLEAR;
        if (thunder && rain) {
            type = WeatherType.THUNDERSTORM;
        } else if (rain) {
            type = celsius < 0.0 ? WeatherType.SNOWFALL : WeatherType.HEAVY_RAIN;
        }
        forceWeather(type, 0.6, 0.0, settings);
    }

    /** Starts a weather at once and tells everybody. {@code minutes = 0} means a typical duration. */
    public void forceWeather(WeatherType type, double intensity, double minutes, NatureSettings settings) {
        simulation.forceWeather(type, intensity, minutes, settings.weather());
        publish();
        applyVanillaWeather();
        if (type != WeatherType.TORNADO) onNewWeather(settings);
        synchronize();
    }

    /** Moves the calendar. {@code progress} is the position inside the season from 0 to 1. */
    public void moveTo(Season season, double progress) {
        simulation.clock().moveTo(season, progress);
        publish();
        synchronize();
    }

    @Override
    public NatureSnapshot snapshot() {
        return snapshot;
    }

    /** Change of the air pressure in hectopascals per minute; the weather station turns it into a forecast. */
    public double pressureTrend() {
        return simulation.engine().atmosphere().pressureTrend();
    }

    public Random random() {
        return random;
    }
}
