package dev.dynamicnature.rendering;

import dev.dynamicnature.networking.ClimatePacket;
import dev.dynamicnature.networking.NaturePacket;
import dev.dynamicnature.rendering.LocalWeather.Value;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.simulation.NatureView;
import dev.dynamicnature.simulation.ServerClock;
import dev.dynamicnature.temperature.ClimateReading;
import dev.dynamicnature.temperature.LocalClimate;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.WeatherSample;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Everything the client knows about nature.
 *
 * <p>The server sends a {@link NatureSnapshot} when something changes. Until the next one arrives, this class lets the
 * snapshot run on by itself and computes the weather at the camera. All effects read from here.</p>
 */
public final class ClientNature implements NatureView {
    private static final ClientNature INSTANCE = new ClientNature();
    /** The exact weather at the camera is computed every fourth tick; the smoothing hides the steps. */
    private static final int SAMPLE_INTERVAL = 4;

    private final LocalWeather weather = new LocalWeather();
    private final ServerClock clock = new ServerClock();
    /** Read by the threads that build chunk meshes, therefore volatile. */
    private volatile @Nullable NatureSnapshot snapshot;
    private ClimateReading climate = ClimateReading.NONE;
    private WeatherSample sample = WeatherSample.CALM;
    private long lastDayTime;
    private int ticks;
    private boolean settled;
    /** Whether the snapshot has just come from the server. */
    private boolean arrived;

    private ClientNature() {}

    public static ClientNature get() {
        return INSTANCE;
    }

    /** For {@link NatureView}: the client knows only the dimension the player is in. */
    public static @Nullable NatureView view(Level level) {
        return INSTANCE.isActive() ? INSTANCE : null;
    }

    /** Asks Fabric for the packets of the server. They arrive on the main thread, like everything else in this class. */
    public void listen() {
        ClientPlayNetworking.registerGlobalReceiver(NaturePacket.TYPE, (packet, context) -> {
            snapshot = packet.snapshot();
            arrived = true;
        });
        ClientPlayNetworking.registerGlobalReceiver(ClimatePacket.TYPE, (packet, context) -> climate = packet.reading());
    }

    /** Called when a world is left. The next one may be on another server without the mod being active there. */
    public void forget() {
        snapshot = null;
        climate = ClimateReading.NONE;
        sample = WeatherSample.CALM;
        settled = false;
        weather.clear();
    }

    /** Whether the server has told us about seasons and weather in this dimension. */
    public boolean isActive() {
        return snapshot != null;
    }

    /** Never {@code null}. Without the mod being active it is a calm spring day. */
    @Override
    public NatureSnapshot snapshot() {
        NatureSnapshot current = snapshot;
        return current == null ? NatureSnapshot.DEFAULT : current;
    }

    void tick(ClientLevel level, Vec3 camera) {
        NatureSnapshot current = snapshot;
        if (current == null) return;

        if (arrived) {
            arrived = false;
            clock.reset(level.getGameTime() - 1L);
        }
        // The calendar stands still while the day-night cycle does.
        long dayTime = level.getDayTime();
        int passed = clock.advance(level.getGameTime());
        if (passed > 0) snapshot = current.advance(passed, dayTime != lastDayTime);
        lastDayTime = dayTime;

        if (!settled || ticks % SAMPLE_INTERVAL == 0) look(level, BlockPos.containing(camera));
        ticks++;
        if (!settled) {
            settled = true;
            weather.settle();
        }
        weather.tick();

        // Minecraft hides sun, moon and stars after these two values, and shader packs read them too.
        level.setRainLevel((float) weather.gloom());
        level.setThunderLevel((float) weather.get(Value.THUNDER));
    }

    private void look(ClientLevel level, BlockPos pos) {
        sample = weatherAt(level, pos);
        // A tornado hangs below the part of the storm where hardly any rain falls. That is why it can be seen from far away.
        double dry = 1.0 - 0.65 * weather.get(Value.TORNADO);
        weather.aim(Value.RAIN, sample.rain() * dry);
        weather.aim(Value.SNOW, sample.snow());
        weather.aim(Value.THUNDER, sample.thunder());
        weather.aim(Value.FOG, sample.fog() * dry);
        weather.aim(Value.DARKNESS, sample.darkness());
        weather.aim(Value.DUST, sample.dust());
        weather.aim(Value.STORM, sample.storm());
        weather.aim(Value.WIND_X, sample.windX());
        weather.aim(Value.WIND_Z, sample.windZ());
        weather.aim(Value.HEAT, Maths.smooth(4.0, 12.0, sample.temperature()));
        weather.aim(Value.DROUGHT, snapshot().air().drought());
        weather.aim(Value.OUTDOORS, LocalClimate.isSheltered(level, pos) ? 0.0 : 1.0);
        weather.aim(Value.SURFACE, 1.0 - LocalClimate.cover(level, pos));
    }

    void aimTornado(double closeness) {
        weather.aim(Value.TORNADO, closeness);
    }

    /** The smoothed weather for pictures and sounds. */
    public LocalWeather weather() {
        return weather;
    }

    /** The exact weather at the camera, for texts. */
    public WeatherSample sample() {
        return sample;
    }

    public ClimateReading climate() {
        return climate;
    }
}
