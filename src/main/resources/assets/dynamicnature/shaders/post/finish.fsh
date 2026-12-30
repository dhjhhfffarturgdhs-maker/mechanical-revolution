#version 330

#moj_import <dynamicnature:frame.glsl>
#moj_import <dynamicnature:space.glsl>
#moj_import <dynamicnature:noise.glsl>
#moj_import <dynamicnature:billow.glsl>

// The last step: glow, colours of the season, drops on the view, and back to colours for the screen.
uniform sampler2D LitSampler;
uniform sampler2D DepthSampler;
uniform sampler2D GlowSampler;
uniform sampler2D WideGlowSampler;

in vec2 texCoord;

out vec4 fragColor;

// Hot air near the ground bends the light.
vec2 shimmer(vec2 uv, float away) {
    float amount = Storm.z * Place.y * LightColor.w * Effects.w * smoothstep(14.0, 70.0, away);
    if (amount <= 0.0) return vec2(0.0);
    vec2 rising = vec2(0.0, -Clock.x * 0.12);
    vec2 bend = waves(uv * vec2(0.7, 0.35) + rising * 0.5, 1.0) + waves(uv * vec2(1.3, 0.8) + rising, 1.0) * 0.6;
    return bend * vec2(0.0016, 0.0010) * amount;
}

// Drops that hit the eyes and slowly run down. The picture behind a drop looks upside down, like in a real one.
vec2 dropsOnView(vec2 uv, float aspect) {
    float amount = Air.x * Place.y * Effects.w;
    if (amount <= 0.05) return vec2(0.0);
    vec2 bend = vec2(0.0);
    for (int i = 0; i < 2; i++) {
        float size = i == 0 ? 9.0 : 15.0;
        vec2 grid = vec2(uv.x * aspect, uv.y) * size + float(i) * 3.7;
        vec2 cell = floor(grid);
        vec2 random = textureLod(NoiseSampler, (cell * 5.0 + 0.5) / 256.0, 0.0).rg;
        float life = fract(Clock.x * (0.10 + 0.08 * random.y) + random.x * 9.0);
        vec2 from = fract(grid) - 0.5 - (random - 0.5) * 0.45 + vec2(0.0, life * life * 0.28);
        from.y *= 0.82;
        float radius = 0.055 + 0.10 * random.y;
        float inside = smoothstep(radius, radius * 0.35, length(from)) * smoothstep(0.0, 0.05, life) * smoothstep(1.0, 0.45, life);
        bend -= from / size * inside * step(random.x, amount * 0.42) * 1.7;
    }
    return bend * vec2(1.0 / aspect, 1.0);
}

// Keeps dark and normal colours as they are and bends only the brightest ones down to white.
vec3 soften(vec3 light) {
    const float knee = 0.62;
    vec3 over = max(light - knee, vec3(0.0)) / (1.0 - knee);
    return min(light, vec3(knee)) + (1.0 - knee) * (over / (1.0 + over * 0.82));
}

vec3 seasonColors(vec3 light) {
    float amount = Effects.z;
    vec3 tint = vec3(0.99, 1.02, 0.98) * Season.x + vec3(1.035, 1.00, 0.94) * Season.y
            + vec3(1.055, 0.985, 0.90) * Season.z + vec3(0.955, 0.995, 1.06) * Season.w;
    float strong = 1.05 * Season.x + 1.08 * Season.y + 1.10 * Season.z + 0.93 * Season.w;
    tint = mix(tint, vec3(0.93, 1.00, 0.97), Storm.x * (0.4 + 0.6 * Storm.y));
    tint = mix(tint, vec3(1.10, 0.97, 0.76), Air.w * 0.8);
    strong *= mix(1.0, 0.82, max(Storm.x, Air.z * 0.6));
    vec3 colored = mix(vec3(brightness(light)), light, strong) * tint;
    // Slightly more contrast, but not at night, where it would hide everything.
    vec3 screen = toColor(max(colored, vec3(0.0)));
    screen = mix(screen, screen * screen * (3.0 - 2.0 * screen), 0.16 * LightColor.w * step(0.0, 1.0 - screen));
    return mix(light, toLight(screen), amount);
}

void main() {
    vec2 size = vec2(textureSize(DepthSampler, 0));
    vec2 uv = texCoord;
    if (Place.x < 1.5) {
        float away = length(fromScreen(uv, textureLod(DepthSampler, uv, 0.0).r));
        uv = clamp(uv + shimmer(uv, away) + dropsOnView(uv, size.x / size.y), vec2(0.001), vec2(0.999));
    }
    vec3 light = restore(textureLod(LitSampler, uv, 0.0).rgb);
    if (Place.x < 1.5) {
        vec3 glow = restore(textureLod(GlowSampler, uv, 0.0).rgb) * 0.55 + restore(textureLod(WideGlowSampler, uv, 0.0).rgb) * 0.45;
        light += glow * 0.34 * Effects.y;
        light = seasonColors(light);
        // Storms and tornadoes darken the edges of the view.
        vec2 edge = texCoord * 2.0 - 1.0;
        light *= 1.0 - dot(edge, edge) * (0.035 + 0.10 * Storm.x + 0.14 * Storm.w) * Effects.z;
    }
    vec3 color = toColor(soften(light));
    fragColor = vec4(color + (grain(gl_FragCoord.xy + 17.0) - 0.5) / 255.0, 1.0);
}
