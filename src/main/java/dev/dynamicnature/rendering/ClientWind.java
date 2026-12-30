package dev.dynamicnature.rendering;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.environment.WindPush;
import dev.dynamicnature.rendering.LocalWeather.Value;
import dev.dynamicnature.tornado.TornadoForces;
import dev.dynamicnature.weather.WindGusts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;

/** What the wind does to the own player: a push in storms, and a shaking view close to a tornado. */
public final class ClientWind {
    private static final double SNEAKING = 0.35;
    private static final float MOST_DEGREES = 2.2F;

    private ClientWind() {}

    static void tick(LocalPlayer player) {
        ClientNature nature = ClientNature.get();
        if (!nature.isActive() || !nature.snapshot().tuning().windMovesPlayers() || !mayMove(player)) return;
        LocalWeather weather = nature.weather();
        double outdoors = weather.get(Value.OUTDOORS);
        if (outdoors < 0.5) return;

        double speed = weather.windSpeed() * WindGusts.factor(player.level().getGameTime() / 20.0);
        double push = WindPush.acceleration(speed, WindPush.weight(player.getBbWidth(), player.getBbHeight())) * outdoors;
        if (push <= 0.0) return;
        // Whoever crouches offers less surface to the wind.
        if (player.isShiftKeyDown()) push *= SNEAKING;
        double angle = Math.atan2(weather.get(Value.WIND_Z), weather.get(Value.WIND_X));
        player.push(Math.cos(angle) * push, 0.0, Math.sin(angle) * push);
    }

    /** Spectators, passengers and people who fly in creative mode are not moved. */
    static boolean mayMove(LocalPlayer player) {
        return TornadoForces.canBeMoved(player) && !player.isPassenger();
    }

    /** Degrees by which the view is turned. */
    public record Shake(float yaw, float pitch, float roll) {}

    /** Called by a mixin after Minecraft has placed the camera. Returns {@code null} if the view stays calm. */
    public static @Nullable Shake shake(float partialTick) {
        Hook.CAMERA.use();
        double shake = ClientNature.get().weather().get(Value.TORNADO, partialTick) * ClientSettings.get().cameraShake();
        if (shake < 0.02) return null;
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        float time = (level.getGameTime() & 0xFFFF) + partialTick;
        float strength = (float) (shake * shake) * MOST_DEGREES;
        return new Shake((float) (Math.sin(time * 1.7) + Math.sin(time * 2.9 + 1.0)) * 0.35F * strength,
                (float) (Math.sin(time * 2.1 + 2.0) + Math.sin(time * 3.3)) * 0.30F * strength,
                (float) Math.sin(time * 1.3 + 0.5) * 0.50F * strength);
    }
}
