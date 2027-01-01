#version 150

// What lies over the stones about the door. Its colours are multiplied already, and even a glow without any body of its own counts.
uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    fragColor = texture(Sampler0, texCoord0);
}
