#version 330

#moj_import <dynamicnature:frame.glsl>
#moj_import <dynamicnature:space.glsl>
#moj_import <dynamicnature:noise.glsl>
#moj_import <dynamicnature:billow.glsl>

// Draws the clouds and the northern lights on a smaller picture: their colour, and in alpha how much they hide.
uniform sampler2D DepthSampler;

in vec2 texCoord;

out vec4 fragColor;

const float FARTHEST = 3400.0;

// Thickness of the cloud at one place. "height" is 0 at the lower side of the layer and 1 at the top.
float cloudAt(vec2 place, float height, bool fine) {
    float seen = textureLod(BillowSampler, place / 2048.0, 0.0).r;
    float body = (seen - 1.0 + CloudColor.w) * 3.4;
    // Flat below and round above. Storm clouds pile up to the top of the layer.
    float dome = mix(1.9, 0.75, Storm.y) * height * height;
    body = min(body, 1.0) - dome * (1.15 - clamp01(body)) - (1.0 - smoothstep(0.0, 0.12, height)) * 0.75;
    if (body <= 0.0 || !fine) return clamp01(body);
    vec3 p = vec3(place, height * CloudLayer.y);
    float ragged = noise3(p / 16.0) * 0.50 + noise3(p / 8.0 + 11.0) * 0.30 + noise3(p / 4.0 + 23.0) * 0.20;
    return clamp01((body - ragged * 0.72 * (1.0 - body * 0.65)) * 2.4);
}

vec4 clouds(vec3 direction, float limit, float jitter) {
    float below = CloudLayer.x - CameraPosition.y;
    float above = below + CloudLayer.y;
    float slope = abs(direction.y) < 0.002 ? 0.002 : direction.y;
    float enter = max(min(below / slope, above / slope), 0.0);
    float leave = min(max(below / slope, above / slope), min(limit, FARTHEST));
    if (CloudColor.w <= 0.0 || leave <= enter) return vec4(0.0);

    float part = min(leave - enter, CloudLayer.y * 5.0) / float(CLOUD_STEPS);
    vec3 toSun = LightDirection.xyz;
    float facing = clamp01(dot(direction, SunDirection.xyz) * 0.5 + 0.5);
    vec3 cloud = toLight(CloudColor.rgb);
    vec3 shade = cloud * mix(vec3(0.42), toLight(SkyColor.rgb) * 0.55 + 0.16, 0.6 * LightColor.w) * mix(1.0, 0.62, Storm.x);
    vec3 bright = cloud * mix(vec3(0.72), LightColor.rgb * (1.05 + 0.55 * pow(facing, 6.0)), LightDirection.w);

    vec3 color = vec3(0.0);
    float clear = 1.0;
    for (int i = 0; i < CLOUD_STEPS; i++) {
        vec3 point = direction * (enter + (float(i) + jitter) * part);
        vec2 place = point.xz + CameraPosition.xz + CloudLayer.zw;
        float height = (point.y - below) / CloudLayer.y;
        float density = cloudAt(place, height, true);
        if (density <= 0.0) continue;
        // Is there more cloud on the way to the sun? Then this side is dark.
        vec3 towards = toSun * 22.0;
        float between = cloudAt(place + towards.xz, height + towards.y / CloudLayer.y, false);
        float lit = exp(-1.7 * between - 0.8 * density) * (0.55 + 0.45 * height);
        float hidden = 1.0 - exp(-density * part * 0.075);
        color += clear * hidden * mix(shade, bright, lit * 1.35);
        clear *= 1.0 - hidden;
        if (clear < 0.02) break;
    }
    // Far away everything melts into the haze.
    float haze = 1.0 - exp(-max(enter - 350.0, 0.0) / 1150.0);
    float hides = 1.0 - clear;
    // Also where there is no cloud, the picture needs the colour of one. Otherwise the clouds would get dark edges.
    return vec4(mix(mix(shade, bright, 0.6), color / max(hides, 0.001), smoothstep(0.0, 0.1, hides)), hides * (1.0 - haze));
}

// Curtains of light, far above the clouds.
vec3 northernLights(vec3 direction, float jitter) {
    if (direction.y < 0.06) return vec3(0.0);
    vec3 sum = vec3(0.0);
    for (int i = 0; i < 14; i++) {
        float level = (float(i) + jitter) / 14.0;
        vec2 place = direction.xz / direction.y * (0.75 + 0.55 * level);
        vec2 drift = vec2(Clock.x * 0.0035, Clock.x * 0.0013);
        float fold = hills(place * 60.0 + drift * 60.0, 256.0) * 1.6 + hills(place * 170.0 - drift * 90.0, 512.0) * 0.5;
        float curtain = pow(1.0 - abs(fract(fold * 2.2) * 2.0 - 1.0), 7.0);
        float rays = 0.55 + 0.75 * hills(vec2(place.x + place.y, place.x - place.y) * 420.0, 512.0);
        vec3 tint = mix(vec3(0.10, 0.95, 0.42), vec3(0.42, 0.16, 0.85), smoothstep(0.15, 1.0, level));
        sum += tint * curtain * rays * (1.0 - level) * smoothstep(0.0, 0.12, level);
    }
    float low = smoothstep(0.06, 0.30, direction.y);
    return sum / 14.0 * low * Ground.w * 1.25;
}

void main() {
    // Of the pixels that share this small one, the farthest decides. So no gap remains at the edge of a roof.
    vec2 size = vec2(textureSize(DepthSampler, 0));
    vec2 quarter = 0.5 / size;
    float depth = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 uv = texCoord + vec2((i & 1) * 2 - 1, (i >> 1) * 2 - 1) * quarter;
        depth = max(depth, textureLod(DepthSampler, uv, 0.0).r);
    }
    vec3 offset = toWorld(fromScreen(texCoord, depth));
    vec3 direction = normalize(offset);
    float jitter = pattern(gl_FragCoord.xy);
    vec4 result = clouds(direction, isSky(depth) ? FARTHEST : length(offset), jitter);
    if (Ground.w > 0.0) {
        // Northern lights are added to the sky. With them, the colour is stored as it will be added.
        vec3 light = isSky(depth) ? northernLights(direction, jitter) : vec3(0.0);
        result.rgb = result.rgb * result.a + light * (1.0 - result.a);
    }
    fragColor = vec4(store(result.rgb), result.a);
}
