package dev.dynamicnature.registry;

import dev.dynamicnature.DynamicNature;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** All sounds of the mod. The files are listed in {@code assets/dynamicnature/sounds.json}. */
public final class ModSounds {
    /** Soft wind in the trees, loops. */
    public static final SoundEvent WIND = register("ambient.wind");
    /** Howling storm wind, loops. */
    public static final SoundEvent STORM_WIND = register("ambient.storm_wind");
    /** Dense, heavy rain, loops on top of the normal rain sound. */
    public static final SoundEvent HEAVY_RAIN = register("ambient.heavy_rain");
    /** Muffled hiss of a snow storm, loops. */
    public static final SoundEvent BLIZZARD = register("ambient.blizzard");
    /** Insects on a hot day, loops. */
    public static final SoundEvent SUMMER_INSECTS = register("ambient.summer_insects");
    /** The freight train roar of a tornado, loops. */
    public static final SoundEvent TORNADO = register("tornado.roar");
    /** Thunder that rolls far away. */
    public static final SoundEvent DISTANT_THUNDER = register("ambient.distant_thunder");

    private ModSounds() {}

    /** Java loads this class when the method is called, and the lines above enter the sounds into Minecraft's list. */
    public static void register() {}

    private static SoundEvent register(String name) {
        Identifier id = DynamicNature.id(name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
