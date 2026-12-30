#version 330

// Draws a piece of the world as the light sees it. Only the depth matters.
in vec3 Position;
in vec2 UV0;

layout(std140) uniform NatureLight {
    mat4 ToClip;
};

layout(std140) uniform NatureSection {
    vec4 Origin;
};

out vec2 texCoord;

void main() {
    gl_Position = ToClip * vec4(Position + Origin.xyz, 1.0);
    texCoord = UV0;
}
