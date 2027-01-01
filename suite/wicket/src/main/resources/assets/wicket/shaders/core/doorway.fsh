#version 150

// The picture of the world beyond was taken through the same lens as this one, so each point of the doorway shows its own spot.
uniform sampler2D Sampler0;
// The door's own picture (stars.fsh), with its colours multiplied by how much there is of them. Nothing where the door has opened.
uniform sampler2D Sampler1;
uniform vec2 ScreenSize;

uniform vec3 Door;     // how wide, high and deep the opening is
uniform vec3 Eye;      // right of the middle of the sill, over it, and behind it
uniform float Cover;   // how much of the door's own picture there is
uniform float Seen;    // 1: there is a picture of the world, 0: mist
uniform float There;   // how much there is to be seen of the door itself
uniform float Bright;  // how much light falls on the mist, 0 to 1
uniform float Seconds;

in vec2 place;         // across and up the doorway, 0 to 1
in float behind;       // from its plane to its end, 0 to 1

out vec4 fragColor;

const vec3 MIST = vec3(0.78, 0.83, 0.90);
const vec3 GLOW = vec3(0.17, 0.24, 0.36);  // what is left of it where no light falls

// slow bands that drift upwards, never the same twice
float drift(vec2 p) {
    float a = sin(p.x * 7.0 + p.y * 3.0 - Seconds * 0.9) + sin(p.x * -4.0 + p.y * 8.0 - Seconds * 1.4);
    return a * 0.25 + sin(p.x * 13.0 + p.y * 5.0 - Seconds * 0.6) * 0.25;
}

// The door's own picture lies flat in the plane of the opening, though the opening is drawn as a box: each point of that shows what
// the eye's way to it meets in the plane. For an eye in the plane itself there is no such place, so there it lies on the box.
vec4 own() {
    vec3 at = vec3((place.x - 0.5) * Door.x, place.y * Door.y, behind * Door.z);
    float before = max(-Eye.z, 1e-4);
    vec2 p = mix(at.xy, mix(Eye.xy, at.xy, before / (before + at.z)), smoothstep(0.0, 0.25, before));
    // never a point of what lies on the stones beside it
    p = clamp(p, vec2(-Door.x * 0.5, 0.0) + 0.03, vec2(Door.x * 0.5, Door.y) - 0.03);
    return texture(Sampler1, (p + vec2(3.0, 0.3125)) / vec2(6.0, 6.625));
}

void main() {
    vec3 beyond = Seen > 0.5 ? texture(Sampler0, gl_FragCoord.xy / ScreenSize).rgb : mix(GLOW, MIST, Bright) + 0.05 * drift(place);
    if (Cover > 0.0) {
        vec4 night = own();
        beyond = mix(beyond, night.rgb + beyond * (1.0 - night.a), Cover);
    }
    fragColor = vec4(beyond, There);
}
