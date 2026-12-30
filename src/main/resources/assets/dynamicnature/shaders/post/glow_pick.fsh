#version 330

#moj_import <dynamicnature:frame.glsl>

// Picks the bright parts of the picture and makes it four times smaller. Only they will glow.
uniform sampler2D LitSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 pixel = 1.0 / vec2(textureSize(LitSampler, 0));
    vec3 sum = vec3(0.0);
    for (int y = 0; y < 2; y++) {
        for (int x = 0; x < 2; x++) {
            vec3 light = restore(textureLod(LitSampler, texCoord + (vec2(x, y) * 2.0 - 1.0) * pixel, 0.0).rgb);
            float bright = brightness(light);
            // At night a lamp is bright. By day only the sun and its mirror images are, but not snow or sand.
            float limit = mix(0.22, 1.15, LightColor.w);
            sum += light * smoothstep(limit, limit + 0.55, bright);
        }
    }
    fragColor = vec4(store(sum * 0.25), 1.0);
}
