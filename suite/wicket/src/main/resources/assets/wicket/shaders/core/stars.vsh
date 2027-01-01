#version 150

in vec3 Position;

// the whole of the small picture
void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
}
