#version 330

// Everything the mod tells the shaders about this picture.
// SceneFrame.java writes these numbers and explains each of them. The order must be the same there.
layout(std140) uniform NatureFrame {
    mat4 CameraToWorld;
    mat4 SunMap;
    mat4 SkyMap;
    vec4 CameraPosition;
    vec4 LightDirection;
    vec4 LightColor;
    vec4 SunDirection;
    vec4 SkyColor;
    vec4 CloudColor;
    vec4 CloudLayer;
    vec4 Air;
    vec4 Storm;
    vec4 Season;
    vec4 Ground;
    vec4 Mist;
    vec4 Clock;
    vec4 Place;
    vec4 Shadows;
    vec4 Effects;
};

float clamp01(float value) {
    return clamp(value, 0.0, 1.0);
}

// The colours of the screen are not proportional to light. Light may only be added and multiplied after this step.
vec3 toLight(vec3 color) {
    return color * color;
}

vec3 toColor(vec3 light) {
    return sqrt(max(light, vec3(0.0)));
}

// Between two passes a picture can only store numbers from 0 to 1. Half of that range is kept free for bright light.
const float HEADROOM = 2.0;

vec3 store(vec3 light) {
    return sqrt(clamp(light / HEADROOM, 0.0, 1.0));
}

vec3 restore(vec3 stored) {
    return stored * stored * HEADROOM;
}

float brightness(vec3 light) {
    return dot(light, vec3(0.2126, 0.7152, 0.0722));
}

// A pattern of 16 different values in a square of 4 x 4 pixels. Blurring over such a square removes it completely.
float pattern(vec2 pixel) {
    ivec2 p = ivec2(pixel) & 3;
    int fine = ((p.x & 1) ^ (p.y & 1)) << 1 | (p.y & 1);
    int coarse = ((p.x >> 1) ^ (p.y >> 1)) << 1 | (p.y >> 1);
    return (float(fine << 2 | coarse) + 0.5) / 16.0;
}

// Irregular grain, used to hide the steps between neighbouring colours.
float grain(vec2 pixel) {
    return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715))));
}
