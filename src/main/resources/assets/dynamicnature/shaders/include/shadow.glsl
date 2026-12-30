#version 330

uniform sampler2D SunMapSampler;  // the world as the sun sees it: how far the light gets
uniform sampler2D SkyMapSampler;  // the same from straight above, but only for solid blocks: where are roofs?

// 1 in the middle of the map, 0 at its edge, where nothing is known any more.
float mapEdge(vec3 place) {
    vec2 fromMiddle = abs(place.xy * 2.0 - 1.0);
    return (1.0 - smoothstep(0.82, 0.98, max(fromMiddle.x, fromMiddle.y))) * step(place.z, 1.0) * step(0.0, place.z);
}

// Does the light reach this point? A quick answer, yes or no, for points in the air.
float lightAt(vec3 offset) {
    vec3 place = (SunMap * vec4(offset, 1.0)).xyz;
    float free = step(place.z, textureLod(SunMapSampler, place.xy, 0.0).r);
    return mix(1.0, free, mapEdge(place));
}

// The same for surfaces: looks at 4 x 4 pixels of the map and blends them, which gives soft edges.
float lightOn(vec3 offset, vec3 normal) {
    float pixel = Shadows.x;
    float blocks = pixel * 2.0 * Shadows.y;
    float slope = 1.0 - abs(dot(normal, LightDirection.xyz));
    vec3 place = (SunMap * vec4(offset + normal * blocks * (0.9 + 1.6 * slope), 1.0)).xyz;
    float known = mapEdge(place);
    if (known <= 0.0) return 1.0;

    vec2 grid = place.xy / pixel - 0.5;
    vec2 corner = floor(grid);
    vec2 f = grid - corner;
    vec4 wx = vec4(1.0 - f.x, 1.0, 1.0, f.x);
    vec4 wy = vec4(1.0 - f.y, 1.0, 1.0, f.y);
    float light = 0.0;
    for (int y = 0; y < 4; y++) {
        for (int x = 0; x < 4; x++) {
            float reaches = textureLod(SunMapSampler, (corner + vec2(x, y) - 0.5) * pixel, 0.0).r;
            light += step(place.z, reaches) * wx[x] * wy[y];
        }
    }
    return mix(1.0, light / 9.0, known);
}

// How many blocks of solid ground or roof are above this point. Zero or less means open sky.
float roofAbove(vec3 offset) {
    vec3 place = (SkyMap * vec4(offset, 1.0)).xyz;
    if (mapEdge(place) <= 0.0) return 0.0;
    float blocks = -1.0 / SkyMap[1][2];
    return (place.z - textureLod(SkyMapSampler, place.xy, 0.0).r) * blocks;
}
