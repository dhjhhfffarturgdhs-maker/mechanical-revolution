package dev.dynamicnature.rendering;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.rendering.LocalWeather.Value;
import dev.dynamicnature.util.Maths;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.level.material.FogType;

/** Pulls the fog closer in mist, heavy rain, blizzards and sand storms. */
public final class FogController {
    /** How far one can see in the thickest fog, in blocks. */
    private static final double THICKEST = 13.0;

    private FogController() {}

    /** Called by a mixin after Minecraft has computed its own fog, and before the numbers go to the graphics card. */
    public static void change(FogData data, FogType type, float partialTick) {
        Hook.FOG.use();
        // Under water, in lava and in powder snow, Minecraft's own fog is right.
        if (type == FogType.WATER || type == FogType.LAVA || type == FogType.POWDER_SNOW) return;
        double density = density(partialTick);
        if (density > 0.01) thicken(data, density);
    }

    private static double density(float partialTick) {
        ClientNature nature = ClientNature.get();
        if (!nature.isActive()) return 0.0;
        LocalWeather weather = nature.weather();
        double fog = weather.get(Value.FOG, partialTick);
        double precipitation = weather.get(Value.RAIN, partialTick) * 0.18 + weather.get(Value.SNOW, partialTick) * 0.45;
        double thickness = Math.max(fog, precipitation);
        // In a house you do not look through a wall of mist, and caves have no weather at all.
        double place = Maths.lerp(weather.get(Value.OUTDOORS, partialTick), 0.75, 1.0) * weather.get(Value.SURFACE, partialTick);
        return Maths.clamp01(thickness * place * ClientSettings.get().fog());
    }

    /**
     * Moves the fog planes. The visible distance shrinks evenly for the eye: the way from 200 to 100 blocks takes as
     * long as the way from 40 to 20.
     */
    private static void thicken(FogData data, double density) {
        double clear = Math.max(THICKEST * 2.0, data.renderDistanceEnd);
        double end = clear * Math.pow(THICKEST / clear, density);
        // Somebody who is blinded sees even less.
        if (data.environmentalEnd <= end) return;
        double start = end * Maths.lerp(density, 0.55, 0.0);
        // When a shower begins, Minecraft's own thin haze turns into this fog without a jump.
        double share = Maths.smooth(0.0, 0.08, density);
        data.environmentalEnd = (float) Maths.lerp(share, data.environmentalEnd, end);
        data.environmentalStart = (float) Maths.lerp(share, data.environmentalStart, start);
        // High enough that hills and trees at the edge of the visible world have the fog behind them and not the dark sky.
        data.skyEnd = Math.min(data.skyEnd, (float) (end * 0.9));
        data.cloudEnd = Math.min(data.cloudEnd, (float) (end * 2.2));
    }
}
