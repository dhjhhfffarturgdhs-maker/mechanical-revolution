#version 330

#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:fog.glsl>
#moj_import <dynamicnature:frame.glsl>
#moj_import <dynamicnature:space.glsl>
#moj_import <dynamicnature:noise.glsl>
#moj_import <dynamicnature:billow.glsl>
#moj_import <dynamicnature:shadow.glsl>

// The main step: takes the picture that Minecraft has drawn and gives it light, shadow, water and weather.
uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D AirSampler;
uniform sampler2D CloudSampler;

in vec2 texCoord;

out vec4 fragColor;

// What is known about one visible point.
struct Point {
    vec3 color;      // as light, not as screen colour
    vec3 middle;     // relative to the camera, in the axes of the camera
    vec3 offset;     // relative to the camera, in the axes of the world
    vec3 normal;     // in the axes of the world
    float away;
    float corner;    // 1 in the open, less in corners
    float open;      // 1 under the open sky, 0 below a roof or in a cave
    float roof;      // blocks of solid ground above, only known if there is a roof map
};

// ---------------------------------------------------------------- reading the smaller pictures

// Takes the four nearest pixels of the small picture, but only those that belong to the same surface.
vec4 readAir(float depth) {
    vec2 size = vec2(textureSize(AirSampler, 0));
    vec2 place = texCoord * size - 1.0;
    vec2 corner = floor(place);
    vec2 f = place - corner;
    float middle = -fromScreen(texCoord, depth).z;
    vec4 sum = vec4(0.0);
    float weights = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 step2 = vec2(i & 1, i >> 1);
        vec2 uv = (corner + step2 + 0.5) / size;
        float there = -fromScreen(uv, textureLod(DepthSampler, uv, 0.0).r).z;
        vec2 share = mix(1.0 - f, f, step2);
        float weight = share.x * share.y * max(1.0 - abs(there - middle) / (0.3 + middle * 0.05), 0.0) + 0.0001;
        sum += textureLod(AirSampler, uv, 0.0) * weight;
        weights += weight;
    }
    return sum / weights;
}

// In a blizzard or in thick fog one cannot see the clouds either, only the light air in front of them. In rain, only the
// lower part of the sky disappears. Hills and trees there have the colour of the fog too, so they need it behind them.
float thickAir() {
    return max(Air.z, Air.x * 0.18 + Air.y * 0.45);
}

float lowFog(vec3 direction) {
    return 1.0 - smoothstep(0.02 + 0.6 * thickAir(), 0.14 + 2.2 * thickAir(), direction.y);
}

vec3 behindFog(vec3 cloud, vec3 direction) {
    float everywhere = clamp01(max(Air.z * 1.1, max(Air.y, Air.x * 0.12) * 0.95));
    return mix(cloud, toLight(FogColor.rgb), max(everywhere, lowFog(direction)));
}

vec4 readClouds() {
    vec4 cloud = textureLod(CloudSampler, texCoord - 0.5 / vec2(textureSize(CloudSampler, 0)), 0.0);
    return vec4(restore(cloud.rgb), cloud.a);
}

// ---------------------------------------------------------------- sky

vec3 sunHalo(vec3 direction) {
    float toSun = clamp01(dot(direction, SunDirection.xyz));
    float low = 1.0 - smoothstep(0.05, 0.45, SunDirection.y);
    vec3 tint = LightColor.rgb;
    return tint * SunDirection.w * (0.30 * pow(toSun, 180.0) + 0.16 * pow(toSun, 24.0) + 0.22 * low * pow(toSun, 5.0));
}

// Northern lights as water mirrors them: the same curtains as in clouds.fsh, but blurred by the waves.
vec3 northernGlow(vec3 direction) {
    if (Ground.w <= 0.0) return vec3(0.0);
    vec2 place = direction.xz / max(direction.y, 0.25) * 0.95;
    float fold = hills((place + vec2(Clock.x * 0.0035, Clock.x * 0.0013)) * 60.0, 256.0) * 1.6;
    float curtain = pow(1.0 - abs(fract(fold * 2.2) * 2.0 - 1.0), 2.0);
    return vec3(0.12, 0.80, 0.46) * curtain * smoothstep(0.06, 0.30, direction.y) * Ground.w * 0.24;
}

// Colour of the sky in any direction, without sun and stars. Used by everything that mirrors.
vec3 skyTowards(vec3 direction) {
    vec3 horizon = toLight(FogColor.rgb);
    vec3 above = toLight(SkyColor.rgb);
    vec3 sky = mix(horizon, above, smoothstep(0.0, 0.45, direction.y));
    if (CloudColor.w > 0.0) {
        // One look at the cloud layer is enough for a mirror image.
        float high = max(CloudLayer.x - CameraPosition.y, 20.0) / max(direction.y, 0.05);
        vec2 place = direction.xz * min(high, 2600.0) + CameraPosition.xz + CloudLayer.zw;
        float seen = textureLod(BillowSampler, place / 2048.0, 0.0).r;
        float cover = clamp01((seen - 1.0 + CloudColor.w) * 3.0) * smoothstep(0.04, 0.42, direction.y);
        vec3 cloud = toLight(CloudColor.rgb) * mix(vec3(0.62), LightColor.rgb * 1.05, LightDirection.w) * mix(1.0, 0.6, Storm.x);
        sky = mix(sky, behindFog(cloud, direction), cover * 0.85);
    }
    return sky + northernGlow(direction) + sunHalo(direction);
}

vec3 rainbow(vec3 direction) {
    if (Ground.z <= 0.0 || direction.y < -0.05) return vec3(0.0);
    // The bow always stands opposite the sun, 42 degrees away from the shadow of your own head.
    float angle = degrees(acos(clamp(dot(direction, -SunDirection.xyz), -1.0, 1.0)));
    vec3 bow = exp(-pow((angle - vec3(42.4, 41.2, 40.1)) / vec3(0.85, 0.75, 0.80), vec3(2.0)));
    vec3 second = exp(-pow((angle - vec3(50.6, 51.9, 53.3)) / vec3(1.3, 1.2, 1.3), vec3(2.0))) * 0.28;
    float inside = 0.05 * smoothstep(42.0, 36.0, angle);
    return (bow + second + inside) * 0.40 * Ground.z * smoothstep(-0.05, 0.03, direction.y);
}

// ---------------------------------------------------------------- mirrors

// Follows a mirrored ray through the picture. The answer is a colour and how reliable it is.
vec4 findInPicture(vec3 start, vec3 direction) {
#if MIRROR_STEPS > 0
    vec3 up = toCamera(vec3(0.0, 1.0, 0.0));
    float stride = 0.35 + 0.012 * -start.z;
    float growth = pow(90.0 / stride, 1.0 / float(MIRROR_STEPS)) * 0.86;
    float before = 0.0;
    float way = stride;
    for (int i = 0; i < MIRROR_STEPS; i++) {
        vec3 point = start + direction * way;
        if (point.z > -0.1) break;
        vec4 clip = ProjMat * vec4(point, 1.0);
        vec2 uv = clip.xy / clip.w * 0.5 + 0.5;
        if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) break;
        float depth = textureLod(DepthSampler, uv, 0.0).r;
        float behind = fromScreen(uv, depth).z - point.z;
        if (behind > 0.0 && !isSky(depth)) {
            // Somewhere on the last step the ray went into something. Search the place more exactly.
            float low = before, high = way;
            for (int k = 0; k < 5; k++) {
                float mid = (low + high) * 0.5;
                vec4 c = ProjMat * vec4(start + direction * mid, 1.0);
                vec2 there = c.xy / c.w * 0.5 + 0.5;
                float d = fromScreen(there, textureLod(DepthSampler, there, 0.0).r).z - (start + direction * mid).z;
                if (d > 0.0) { high = mid; uv = there; behind = d; } else low = mid;
            }
            // Neither the back of something thin nor the water itself is a mirror image.
            vec3 found = fromScreen(uv, textureLod(DepthSampler, uv, 0.0).r) - start;
            if (behind > 0.6 + 0.05 * way || dot(found, up) < 0.08) { before = way; way *= growth; continue; }
            vec2 edge = smoothstep(0.0, 0.10, uv) * smoothstep(1.0, 0.90, uv);
            return vec4(toLight(textureLod(SceneSampler, uv, 0.0).rgb), edge.x * edge.y);
        }
        before = way;
        way *= growth;
    }
#endif
    return vec4(0.0);
}

// Rings that falling drops leave on water.
vec2 drops(vec2 blocks) {
    vec2 slope = vec2(0.0);
    for (int i = 0; i < 2; i++) {
        vec2 grid = blocks * (1.6 + 0.9 * float(i)) + float(i) * 7.3;
        vec2 cell = floor(grid);
        vec3 random = textureLod(NoiseSampler, (cell + 0.5) / 256.0, 0.0).rgb;
        float age = fract(Clock.x * 1.5 + random.x * 7.0 + random.y);
        vec2 from = fract(grid) - 0.5 - (random.xy - 0.5) * 0.5;
        float far = length(from);
        float ring = sin((far - age * 0.45) * 42.0) * smoothstep(0.07, 0.0, abs(far - age * 0.45)) * (1.0 - age);
        slope += from / max(far, 0.01) * ring * step(random.y, 0.25 + Air.x * 0.75);
    }
    return slope * smoothstep(0.02, 0.35, Air.x);
}

vec3 waterNormal(vec2 blocks, float away) {
    vec2 drift = vec2(Clock.x * 0.90, Clock.x * 0.55);
    vec2 slope = waves(blocks + drift, 64.0) * 0.060 + waves(blocks.yx - drift * 0.8, 32.0).yx * 0.055
            + waves(blocks - drift.yx * 0.9, 16.0) * 0.045 * smoothstep(90.0, 20.0, away)
            + waves(blocks.yx + drift * 0.6, 8.0).yx * 0.035 * smoothstep(35.0, 8.0, away);
    // From far away one only sees the average of many waves, which is almost flat.
    slope *= (0.75 + 0.9 * Air.x + 1.3 * Storm.x) / (1.0 + away * 0.022);
    slope += drops(blocks) * 0.35 * smoothstep(26.0, 8.0, away);
    return normalize(vec3(-slope.x, 1.0, -slope.y));
}

// What one sees in a wet surface: things nearby if they are in the picture, otherwise the sky.
vec3 mirrored(Point p, vec3 normal, float sunlight) {
    vec3 view = normalize(p.offset);
    vec3 direction = reflect(view, normal);
    direction.y = abs(direction.y);
    vec3 sky = skyTowards(direction) * mix(0.25, 1.0, p.open);
    vec4 found = findInPicture(p.middle + toCamera(p.normal) * 0.05, toCamera(direction));
    vec3 image = mix(sky, found.rgb, found.a);
    float glint = pow(clamp01(dot(direction, SunDirection.xyz)), 700.0) * 5.0 + pow(clamp01(dot(direction, SunDirection.xyz)), 90.0) * 0.30;
    return image + LightColor.rgb * glint * LightDirection.w * sunlight * (1.0 - found.a);
}

float fresnel(float facing, float least) {
    return least + (1.0 - least) * pow(1.0 - clamp01(facing), 5.0);
}

// Minecraft's water always ends a little below the full block.
bool hasWaterLevel(vec3 offset, float away) {
    return abs(fract(offset.y + CameraPosition.y) - 0.888) < 0.006 + away * away * 0.0000012;
}

// Water is flat, has that height, and is not part of the roof map. Lava is neither blue.
bool isWater(Point p, vec3 screenColor) {
    if (p.normal.y <= 0.9 || p.roof >= -0.05 || screenColor.b <= screenColor.r * 0.95 || !hasWaterLevel(p.offset, p.away)) return false;
    // Between leaves, a single point can have this height by chance. Water has neighbours.
    vec2 pixel = 1.0 / vec2(textureSize(DepthSampler, 0));
    int around = 0;
    for (int i = 0; i < 4; i++) {
        vec2 uv = texCoord + vec2((i & 1) * 2 - 1, (i >> 1) * 2 - 1) * pixel;
        vec3 there = toWorld(fromScreen(uv, textureLod(DepthSampler, uv, 0.0).r));
        if (hasWaterLevel(there, length(there))) around++;
    }
    return around >= 2;
}

void water(inout Point p, float sunlight) {
    vec3 normal = waterNormal(p.offset.xz + CameraPosition.xz, p.away);
    vec3 view = -normalize(p.offset);
    float mirror = fresnel(dot(view, normal), 0.04);
    p.color = mix(p.color * vec3(0.55, 0.76, 0.84) * (1.0 - 0.45 * Storm.x), mirrored(p, normal, sunlight), clamp01(mirror * 1.2));
}

void wetGround(inout Point p, float sunlight) {
    // Water runs off walls, and nothing gets wet below a roof. Leaves and glass are above the solid ground.
    float flat_ = smoothstep(0.55, 0.95, p.normal.y);
    float reached = Shadows.z > 0.0 ? p.open * smoothstep(-0.6, -0.2, p.roof) * (1.0 - smoothstep(0.35, 0.7, p.roof)) : Place.y;
    float wet = Ground.x * reached * Place.z * (1.0 - smoothstep(60.0, 90.0, p.away));
    if (wet <= 0.01) return;
    vec2 blocks = p.offset.xz + CameraPosition.xz;
    float low = hills(blocks, 32.0) * 0.62 + hills(blocks + 9.0, 128.0) * 0.38;
    // Grass drinks the water: puddles stand mostly on stone, sand, earth and paths.
    float grass = smoothstep(0.04, 0.22, (p.color.g - max(p.color.r, p.color.b)) / max(p.color.g, 0.004));
    float puddle = smoothstep(0.60 - 0.34 * Ground.x, 0.67 - 0.30 * Ground.x, low - 0.34 * grass) * step(0.95, p.normal.y);
    float dark = brightness(p.color);
    p.color = mix(p.color, mix(vec3(dark), p.color, 1.18) * 0.62, wet * mix(0.55, 0.85, puddle) * (0.45 + 0.55 * flat_));

    vec3 normal = normalize(vec3(0.0, 1.0, 0.0) + vec3(drops(blocks), 0.0).xzy * 0.30 * puddle);
    vec3 view = -normalize(p.offset);
    float mirror = fresnel(dot(view, normal), mix(0.05, 0.16, puddle)) * mix(0.22 * flat_, 1.35, puddle) * wet;
    if (mirror > 0.012) p.color = mix(p.color, mirrored(p, normal, sunlight), clamp01(mirror));
}

// ---------------------------------------------------------------- light

void sparkle(inout Point p, float sunlight) {
    float white = smoothstep(0.55, 0.80, min(p.color.r, min(p.color.g, p.color.b)) / max(brightness(p.color), 0.01) * smoothstep(0.25, 0.6, brightness(p.color)));
    float amount = Ground.y * white * sunlight * step(0.9, p.normal.y) * (1.0 - smoothstep(10.0, 26.0, p.away));
    if (amount <= 0.0) return;
    vec2 cell = floor((p.offset.xz + CameraPosition.xz) * 24.0);
    vec2 random = textureLod(NoiseSampler, (cell + 0.5) / 256.0, 0.0).rg;
    // Every crystal shines in one direction only, so the sparkle changes while one walks.
    vec3 view = normalize(p.offset);
    float turn = fract(random.x * 13.0 + dot(view.xz, vec2(5.0, 9.0)) + view.y * 7.0);
    p.color += LightColor.rgb * step(0.965, random.y) * smoothstep(0.90, 1.0, turn) * amount * 1.6;
}

// How far Minecraft's own fog hides this point.
float fogAt(vec3 offset) {
    float across = max(length(offset.xz), abs(offset.y));
    return total_fog_value(length(offset), across, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
}

void shine(inout Point p, float sunlight, float fog) {
    float towards = dot(p.normal, LightDirection.xyz);
    float direct = smoothstep(0.0, 0.32, towards);
    // Grass, flowers and animals have slanted surfaces. Light goes around and through them, so they are never half black.
    vec3 straight = abs(p.normal);
    float slanted = 1.0 - smoothstep(0.90, 0.99, max(straight.x, max(straight.y, straight.z)));
    direct = sunlight * mix(direct, 0.72 + 0.28 * towards, slanted);
    float strength = LightDirection.w * p.open * Place.w;
    // The shadow is not black: the blue sky shines into it.
    vec3 shade = mix(vec3(0.45), toLight(SkyColor.rgb) * 0.34 + 0.21, 0.55);
    vec3 light = mix(shade, LightColor.rgb * 1.32, direct);
    vec3 factor = mix(vec3(1.0), light, strength) * mix(0.55, 1.0, p.corner);
    // Fog in front of a surface is not lit by the surface.
    vec3 veil = toLight(FogColor.rgb);
    vec3 surface = max(p.color - veil * fog * 0.98, p.color * (1.0 - fog));
    p.color = max(p.color + surface * (factor - 1.0), vec3(0.0));
}

// Patterns of light that waves throw on the ground of a lake.
float caustics(vec3 offset) {
    vec2 blocks = offset.xz + CameraPosition.xz + offset.y * LightDirection.xz * 0.4;
    float a = hills(blocks + Clock.x * vec2(0.55, 0.35), 16.0);
    float b = hills(blocks.yx - Clock.x * vec2(0.40, 0.60), 16.0);
    return pow(clamp01(1.0 - abs(a - b) * 2.2), 5.0);
}

void main() {
    vec3 screen = textureLod(SceneSampler, texCoord, 0.0).rgb;
    float depth = textureLod(DepthSampler, texCoord, 0.0).r;
    // In lava, in powder snow, while blinded and in a camera without perspective nothing is changed.
    if (ProjMat[3][3] > 0.5 || Place.x > 1.5) {
        fragColor = vec4(store(toLight(screen)), 1.0);
        return;
    }
    vec3 middle = fromScreen(texCoord, depth);
    vec3 offset = toWorld(middle);
    vec3 direction = normalize(offset);
    bool sky = isSky(depth);
    bool dive = Place.x > 0.5;
    vec4 air = readAir(depth);
    vec3 color = toLight(screen);

    if (sky) {
        if (!dive) color = mix(color, toLight(FogColor.rgb), lowFog(direction) * clamp01(thickAir() * 6.0)) + sunHalo(direction);
    } else {
        Point p;
        p.color = color;
        p.middle = middle;
        p.offset = offset;
        p.normal = surfaceNormal(DepthSampler, ivec2(gl_FragCoord.xy), vec2(textureSize(DepthSampler, 0)), middle);
        p.away = length(offset);
        p.corner = air.r;
        p.open = air.a;
        p.roof = Shadows.z > 0.0 ? roofAbove(offset + p.normal * 0.02) : -1.0;

        float sunlight = 1.0;
        if (Shadows.w > 0.0 && LightDirection.w > 0.0) {
            // Shadows far away get softer and vanish before the map ends.
            sunlight = mix(1.0, lightOn(offset, p.normal), Shadows.w);
        }
        float fog = fogAt(offset);
        bool mirror = !dive && Effects.x > 0.0 && fog < 0.97;
        bool wetBlock = mirror && isWater(p, screen);
        shine(p, sunlight, fog);
        if (dive) p.color *= 1.0 + 0.9 * caustics(offset) * LightDirection.w * p.open * smoothstep(0.2, 0.8, p.normal.y) * exp(-p.away * 0.05);
        sparkle(p, sunlight * LightDirection.w * p.open);
        vec3 before = p.color;
        if (wetBlock) water(p, sunlight);
        else if (mirror && Ground.x > 0.0) wetGround(p, sunlight);
        color = mix(p.color, before, fog);
    }

    if (!dive) {
        float away = sky ? 100000.0 : length(offset);
        // The top of a tornado, or of a high mountain, is inside the clouds.
        if (away > 150.0 || offset.y > CloudLayer.x - CameraPosition.y - 6.0) {
            vec4 cloud = readClouds();
            // At night the picture holds the northern lights too, and they are light that is added.
            color = Ground.w > 0.0 ? color * (1.0 - cloud.a) + cloud.rgb : mix(color, behindFog(cloud.rgb, direction), cloud.a);
        }
        if (Ground.z > 0.0) color += rainbow(direction) * smoothstep(60.0, 260.0, away);
        // Mist: it hides what is behind it, and where the sun reaches it, it shines.
        float facing = dot(direction, SunDirection.xyz);
        float forward = 0.45 + 2.6 * pow(clamp01(facing * 0.5 + 0.5), 7.0);
        vec3 haze = toLight(mix(FogColor.rgb, SkyColor.rgb, 0.25)) * mix(1.0, 0.72, LightDirection.w);
        vec3 shaft = LightColor.rgb * forward * LightDirection.w * mix(0.35, 1.0, LightColor.w) * 0.62;
        color = color * (1.0 - air.b) + haze * air.b + shaft * air.g;
    }
    // A little grain hides the steps between the 256 brightness levels of the stored picture.
    fragColor = vec4(store(color) + (grain(gl_FragCoord.xy) - 0.5) / 255.0, 1.0);
}
