#version 330

// A storm cloud made of one soft picture. It keeps the colour it was born with and dissolves in the distance.

uniform sampler2D Sampler0;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor;
    color.a *= 1.0 - smoothstep(85.0, 150.0, cylindricalVertexDistance);
    if (color.a < 0.004) discard;
    fragColor = color;
}
