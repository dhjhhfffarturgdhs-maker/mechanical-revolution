#version 330

#moj_import <dynamicnature:frame.glsl>

// Blurs in one direction. Two passes, one sideways and one upwards, cost much less than one blur in all directions.
uniform sampler2D GlowSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
#ifdef SIDEWAYS
    vec2 pixel = vec2(1.0 / float(textureSize(GlowSampler, 0).x), 0.0);
#else
    vec2 pixel = vec2(0.0, 1.0 / float(textureSize(GlowSampler, 0).y));
#endif
    vec3 sum = restore(textureLod(GlowSampler, texCoord, 0.0).rgb) * 0.1964;
    sum += (restore(textureLod(GlowSampler, texCoord + pixel * 1.4118, 0.0).rgb) + restore(textureLod(GlowSampler, texCoord - pixel * 1.4118, 0.0).rgb)) * 0.2969;
    sum += (restore(textureLod(GlowSampler, texCoord + pixel * 3.2941, 0.0).rgb) + restore(textureLod(GlowSampler, texCoord - pixel * 3.2941, 0.0).rgb)) * 0.0945;
    sum += (restore(textureLod(GlowSampler, texCoord + pixel * 5.1765, 0.0).rgb) + restore(textureLod(GlowSampler, texCoord - pixel * 5.1765, 0.0).rgb)) * 0.0104;
    fragColor = vec4(store(sum), 1.0);
}
