#version 330

// A picture full of random numbers. It repeats without a seam, and everything here repeats after 4096 blocks.
uniform sampler2D NoiseSampler;  // red: random, green: the same shifted by (37, 17), blue: soft hills

// Smooth noise in three dimensions. One look at the flat picture gives two layers, because green is shifted red.
float noise3(vec3 p) {
    vec3 cell = floor(p);
    vec3 f = p - cell;
    f = f * f * (3.0 - 2.0 * f);
    vec2 uv = cell.xy + vec2(37.0, 17.0) * cell.z + f.xy + 0.5;
    vec2 layers = textureLod(NoiseSampler, uv / 256.0, 0.0).rg;
    return mix(layers.x, layers.y, f.z);
}

// Soft hills. "size" is the length of the whole pattern in blocks and must divide 4096 evenly.
float hills(vec2 blocks, float size) {
    return textureLod(NoiseSampler, blocks / size, 0.0).b;
}
