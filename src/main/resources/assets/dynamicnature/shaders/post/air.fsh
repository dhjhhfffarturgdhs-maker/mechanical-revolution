#version 330

#moj_import <dynamicnature:frame.glsl>
#moj_import <dynamicnature:space.glsl>
#moj_import <dynamicnature:noise.glsl>
#moj_import <dynamicnature:shadow.glsl>

// Works on a smaller picture and answers four questions for every pixel:
// red:   does it lie in a corner?  green: how much sunlit mist is in front of it?
// blue:  how much does the mist hide?  alpha: can it see the sky?
uniform sampler2D DepthSampler;

in vec2 texCoord;

out vec4 fragColor;

const float TURN = 2.399963; // the golden angle spreads points evenly over a disc

// Mist lies on the ground, gets thinner upwards and is not the same everywhere.
float mistAt(vec3 offset) {
    float height = max(offset.y + CameraPosition.y - Mist.y, 0.0);
    vec2 place = offset.xz + CameraPosition.xz + CloudLayer.zw * 0.35;
    float bank = 0.35 + 1.3 * hills(place, 256.0);
    return Mist.x * exp(-height * Mist.z) * bank + 0.0006 * Mist.w;
}

// Mist between two heights along a straight way, without the banks. This formula needs no steps at all.
float mistBeyond(float fromHeight, float rise, float way) {
    float start = Mist.x * exp(-max(fromHeight, 0.0) * Mist.z);
    float k = rise * Mist.z;
    return start * (abs(k * way) < 0.001 ? way : (1.0 - exp(-clamp(k * way, -20.0, 60.0))) / k);
}

float corners(vec3 middle, vec3 normal, vec2 size, float turn) {
    float hidden = 0.0;
    float reach = 1.1;
    float onScreen = reach * 0.5 / max(-middle.z, 0.2);
    for (int i = 0; i < CORNER_SAMPLES; i++) {
        float ring = sqrt((float(i) + 0.6) / float(CORNER_SAMPLES));
        float angle = (float(i) + turn) * TURN;
        vec2 uv = texCoord + vec2(cos(angle), sin(angle) * size.x / size.y) * ring * onScreen;
        vec3 other = fromScreen(uv, textureLod(DepthSampler, uv, 0.0).r) - middle;
        float squared = dot(other, other);
        hidden += max(dot(other, normal) - 0.04, 0.0) * (1.0 - smoothstep(0.6, 1.6, squared)) / (squared + 0.05);
    }
    return clamp01(1.0 - hidden * 0.62 / float(CORNER_SAMPLES));
}

float openSky(vec3 offset, vec3 normal, float turn) {
    float open = 0.0;
    for (int i = 0; i < 6; i++) {
        float angle = (float(i) + turn) * TURN;
        vec3 around = vec3(cos(angle), 0.0, sin(angle)) * (0.4 + 0.9 * float(i));
        open += step(roofAbove(offset + normal * 0.6 + around), 0.9);
    }
    return open / 6.0;
}

void main() {
    vec2 size = vec2(textureSize(DepthSampler, 0));
    float depth = textureLod(DepthSampler, texCoord, 0.0).r;
    float jitter = pattern(gl_FragCoord.xy);
    vec3 middle = fromScreen(texCoord, depth);
    vec3 offset = toWorld(middle);
    bool sky = isSky(depth);

    float corner = 1.0;
    float open = 1.0;
    if (!sky) {
        vec3 normal = surfaceNormal(DepthSampler, ivec2(texCoord * size), size, middle);
        float near = 1.0 - smoothstep(40.0, 70.0, length(offset));
        if (near > 0.0) corner = mix(1.0, corners(middle, toCamera(normal), size, jitter * 16.0), near);
        if (Shadows.z > 0.0) open = openSky(offset, normal, jitter * 16.0);
    }

    float away = sky ? 700.0 : length(offset);
    vec3 direction = normalize(offset);
    float light = 0.0;
    float clear = 1.0;
    if (Mist.x + Mist.w > 0.0 && Place.x < 0.5) {
        // Close to the eyes step by step, so that shadows cut light shafts out of the mist.
        float near = min(away, Shadows.y * 0.9);
        float part = near / float(AIR_STEPS);
        for (int i = 0; i < AIR_STEPS; i++) {
            vec3 point = direction * (float(i) + jitter) * part;
            float passed = exp(-mistAt(point) * part);
            light += clear * (1.0 - passed) * (Shadows.w > 0.0 ? mix(1.0, lightAt(point), Shadows.w) : 1.0);
            clear *= passed;
        }
        float rest = min(away, 700.0) - near;
        float passed = exp(-mistBeyond(CameraPosition.y + direction.y * near - Mist.y, direction.y, rest));
        light += clear * (1.0 - passed);
        clear *= passed;
    }
    fragColor = vec4(corner, light, 1.0 - clear, open);
}
