#version 330

#moj_import <minecraft:fog.glsl>

// The skin of a tornado. Fog hides only a part of it, because a tornado has to be seen from far away.

uniform sampler2D Sampler0;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;

out vec4 fragColor;

const float HIDDEN_BY_FOG = 0.45;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor;
    if (color.a < 0.02) discard;
    float fog = total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    fragColor = vec4(mix(color.rgb * lightMapColor.rgb, FogColor.rgb, fog * HIDDEN_BY_FOG * FogColor.a), color.a);
}
