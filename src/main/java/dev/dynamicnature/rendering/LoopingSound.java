package dev.dynamicnature.rendering;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** A sound that never ends but only becomes louder and quieter. It stops by itself when nobody wants to hear it. */
final class LoopingSound extends AbstractTickableSoundInstance {
    private static final float SILENCE = 0.004F;
    /** Share of the difference per tick; a change takes about two seconds. */
    private static final float GLIDE = 0.06F;

    private float targetVolume;
    private float targetPitch = 1.0F;

    LoopingSound(SoundEvent sound, RandomSource random) {
        super(sound, SoundSource.WEATHER, random);
        looping = true;
        delay = 0;
        volume = SILENCE;
        relative = true;
        attenuation = SoundInstance.Attenuation.NONE;
    }

    void aim(double newVolume, double newPitch) {
        targetVolume = (float) newVolume;
        targetPitch = (float) newPitch;
    }

    /** Puts the sound at a place in the world, so that one can hear the direction. */
    void placeAt(double newX, double newY, double newZ) {
        relative = false;
        x = newX;
        y = newY;
        z = newZ;
    }

    @Override
    public void tick() {
        volume += (targetVolume - volume) * GLIDE;
        pitch += (targetPitch - pitch) * GLIDE;
        if (targetVolume <= SILENCE && volume <= SILENCE * 2.0F) stop();
    }

    /** Without this, Minecraft would refuse to start a sound that is still quiet. */
    @Override
    public boolean canStartSilent() {
        return true;
    }
}
