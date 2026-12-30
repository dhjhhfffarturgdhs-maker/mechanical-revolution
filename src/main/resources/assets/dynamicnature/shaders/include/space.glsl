#version 330

// Finds out where in the world a pixel lies. The depth buffer knows how far away it is.
flat in mat4 Unproject;

vec3 fromScreen(vec2 uv, float depth) {
    vec4 point = Unproject * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    return point.xyz / point.w;
}

// From the axes of the camera to the axes of the world: x east, y up, z south.
vec3 toWorld(vec3 direction) {
    return mat3(CameraToWorld) * direction;
}

vec3 toCamera(vec3 direction) {
    return direction * mat3(CameraToWorld);
}

// The sky is infinitely far away.
bool isSky(float depth) {
    return depth >= 1.0;
}

// Direction in which a surface looks. Of both neighbours the nearer one counts, otherwise edges would look bent.
vec3 surfaceNormal(sampler2D depths, ivec2 pixel, vec2 size, vec3 middle) {
    ivec2 last = ivec2(size) - 1;
    ivec2 r = min(pixel + ivec2(1, 0), last), l = max(pixel - ivec2(1, 0), ivec2(0));
    ivec2 u = min(pixel + ivec2(0, 1), last), d = max(pixel - ivec2(0, 1), ivec2(0));
    vec3 right = fromScreen((vec2(r) + 0.5) / size, texelFetch(depths, r, 0).r) - middle;
    vec3 left = middle - fromScreen((vec2(l) + 0.5) / size, texelFetch(depths, l, 0).r);
    vec3 up = fromScreen((vec2(u) + 0.5) / size, texelFetch(depths, u, 0).r) - middle;
    vec3 down = middle - fromScreen((vec2(d) + 0.5) / size, texelFetch(depths, d, 0).r);
    vec3 across = pixel.x == last.x || (pixel.x > 0 && abs(left.z) < abs(right.z)) ? left : right;
    vec3 along = pixel.y == last.y || (pixel.y > 0 && abs(down.z) < abs(up.z)) ? down : up;
    vec3 normal = toWorld(normalize(cross(across, along)));
    // Almost everything in this world is made of blocks, so small errors can be corrected.
    vec3 size3 = abs(normal);
    float most = max(size3.x, max(size3.y, size3.z));
    return most > 0.98 ? normalize(step(vec3(most), size3) * sign(normal)) : normal;
}
