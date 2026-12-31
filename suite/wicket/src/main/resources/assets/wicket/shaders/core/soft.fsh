#version 150

// The game's own shader for words throws away every point that is less than a tenth there, and what fades would end in an edge.

in vec4 tint;

out vec4 fragColor;

void main() {
    fragColor = tint;
}
