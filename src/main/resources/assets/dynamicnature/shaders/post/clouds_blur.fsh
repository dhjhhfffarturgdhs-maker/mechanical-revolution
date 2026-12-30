#version 330

#moj_import <dynamicnature:frame.glsl>

// Removes the pattern that the few steps through the clouds leave behind.
uniform sampler2D CloudSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 pixel = 1.0 / vec2(textureSize(CloudSampler, 0));
    vec4 sum = vec4(0.0);
    // The graphics card can blend four pixels in one look. Four such looks are the average of 4 x 4 pixels.
    for (int y = 0; y < 2; y++) {
        for (int x = 0; x < 2; x++) sum += textureLod(CloudSampler, texCoord + (vec2(x, y) * 2.0 - 0.5) * pixel, 0.0);
    }
    fragColor = sum * 0.25;
}
