#version 150

in vec3 Position;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec3 to;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    // behind all there is
    gl_Position.z = gl_Position.w;
    to = Position;
}
