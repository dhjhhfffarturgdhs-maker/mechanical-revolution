#version 330

// A second picture that repeats without a seam, for everything that moves with the wind.
uniform sampler2D BillowSampler;  // red: clouds seen from above, green and blue: how steep waves are towards east and south

// How steep the waves of one size are at this place, from -1 to 1 in both directions.
vec2 waves(vec2 blocks, float size) {
    return textureLod(BillowSampler, blocks / size, 0.0).gb * 2.0 - 1.0;
}
