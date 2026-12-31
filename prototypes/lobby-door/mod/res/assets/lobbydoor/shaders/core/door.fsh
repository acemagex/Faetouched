#version 150

// The save's picture has the size of the window and was taken through the same lens, so each point of the door shows its own spot.
uniform sampler2D Sampler0;

out vec4 fragColor;

void main() {
    fragColor = vec4(texelFetch(Sampler0, ivec2(gl_FragCoord.xy), 0).rgb, 1.0);
}
