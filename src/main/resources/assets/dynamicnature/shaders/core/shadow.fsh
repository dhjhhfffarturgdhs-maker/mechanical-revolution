#version 330

uniform sampler2D BlockSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    // The holes in leaves let the light through.
    if (textureLod(BlockSampler, texCoord, 0.0).a < 0.5) discard;
    fragColor = vec4(1.0);
}
