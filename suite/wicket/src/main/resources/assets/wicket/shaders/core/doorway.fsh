#version 150

// The picture of the world beyond was taken through the same lens as this one, so each point of the doorway shows its own spot.
uniform sampler2D Sampler0;
uniform vec2 ScreenSize;

uniform float Level;   // how high the light stands, 0 at the sill to 1 at the top
uniform float Glow;    // how strongly it burns
uniform float Veil;    // how much of what lies behind is covered
uniform float Seen;    // 1: there is a picture, 0: mist
uniform float There;   // how much there is to be seen of the door itself
uniform float Bright;  // how much light falls on the mist, 0 to 1
uniform float Seconds;

in vec2 place;         // across and up the doorway, 0 to 1

out vec4 fragColor;

const vec3 DARK = vec3(0.010, 0.010, 0.018);
const vec3 EMBER = vec3(1.00, 0.52, 0.18);
const vec3 DAY = vec3(1.00, 0.93, 0.80);
const vec3 MIST = vec3(0.78, 0.83, 0.90);
const vec3 GLOW = vec3(0.17, 0.24, 0.36);  // what is left of it where no light falls

// slow bands that drift upwards, never the same twice
float drift(vec2 p) {
    float a = sin(p.x * 7.0 + p.y * 3.0 - Seconds * 0.9) + sin(p.x * -4.0 + p.y * 8.0 - Seconds * 1.4);
    return a * 0.25 + sin(p.x * 13.0 + p.y * 5.0 - Seconds * 0.6) * 0.25;
}

void main() {
    float wave = drift(place);
    // a little below the sill at 0 and a little above the top at 1, so that nothing and all of it are really that
    float top = mix(-0.22, 1.25, Level) + wave * 0.05;
    float lit = 1.0 - smoothstep(top - 0.20, top + 0.20, place.y);
    // what the light throws ahead of itself
    float ahead = exp(-max(place.y - top, 0.0) * 4.0) * 0.22 * smoothstep(0.0, 0.15, Level);
    float strength = Glow * (lit * mix(0.45, 1.0, Level) * (0.93 + 0.07 * wave) + ahead * (1.0 - lit));
    vec3 cover = DARK + mix(EMBER, DAY, Level * Level) * strength;

    vec3 beyond = Seen > 0.5 ? texture(Sampler0, gl_FragCoord.xy / ScreenSize).rgb : mix(GLOW, MIST, Bright) + 0.05 * wave;
    fragColor = vec4(mix(beyond, cover, Veil), There);
}
