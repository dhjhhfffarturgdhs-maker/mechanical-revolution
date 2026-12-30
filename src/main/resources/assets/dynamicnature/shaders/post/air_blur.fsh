#version 330

#moj_import <dynamicnature:frame.glsl>
#moj_import <dynamicnature:space.glsl>

// Smooths the result of air.fsh, but never across the edge between something near and something far.
uniform sampler2D AirSampler;
uniform sampler2D DepthSampler;

in vec2 texCoord;

out vec4 fragColor;

float distanceAt(vec2 uv) {
    return -fromScreen(uv, textureLod(DepthSampler, uv, 0.0).r).z;
}

void main() {
    ivec2 size = textureSize(AirSampler, 0);
    float middle = distanceAt(texCoord);
    vec4 sum = vec4(0.0);
    float weights = 0.0;
    // 4 x 4 pixels: exactly one repetition of the pattern in air.fsh.
    for (int y = -1; y <= 2; y++) {
        for (int x = -1; x <= 2; x++) {
            ivec2 pixel = clamp(ivec2(gl_FragCoord.xy) + ivec2(x, y), ivec2(0), size - 1);
            float difference = abs(distanceAt((vec2(pixel) + 0.5) / vec2(size)) - middle);
            float weight = max(1.0 - difference / (0.35 + middle * 0.06), 0.001);
            sum += texelFetch(AirSampler, pixel, 0) * weight;
            weights += weight;
        }
    }
    fragColor = sum / weights;
}
