#version 150

// The painted picture that a castle brings in its own file, out of seven sheets of the same size: sky, two strips of clouds, the moon
// (dark at first, full at the end), the castle with its windows, and a strip of clouds before it. Every pixel of the screen takes
// its colour from one pixel of the sheets. The stars are laid over it by picture/Scene.java.
// The painter has the same player in JavaScript, prototypes/wicket-island-castle/play.js. Keep the two alike: film/twin.html there
// compares them pixel for pixel.

uniform sampler2D Sky;
uniform sampler2D Dark;    // the castle under the dark moon; its alpha says where the castle is
uniform sampler2D Full;    // under the full one; its alpha is a half where water glitters, and three quarters where a spark breathes
uniform sampler2D Gold;    // with its windows lit; its alpha says when a pixel wakes, in parts of 250, or 255 for never
uniform sampler2D Far;
uniform sampler2D Middle;
uniform sampler2D Near;

uniform float Shown;       // how far the castle is, 0 to 1
uniform float Seconds;
uniform vec3 Moon;         // its middle and its radius, in pixels of the sheets
uniform vec3 Dip;          // the clouds in front sink here: the middle, half the width, how deep
uniform vec3 Speeds;       // of the three strips, in pixels a second

in vec2 at;                // in pixels of the sheets

out vec4 fragColor;

const float BAYER[16] = float[16](0.5, 8.5, 2.5, 10.5, 12.5, 4.5, 14.5, 6.5, 3.5, 11.5, 1.5, 9.5, 15.5, 7.5, 13.5, 5.5);
// the moon's dark seas, in parts of its radius: where, and how wide
const vec3 SEAS[7] = vec3[7](vec3(-0.34, -0.36, 0.4), vec3(-0.1, -0.16, 0.26), vec3(0.3, -0.3, 0.3), vec3(-0.45, 0.12, 0.28), vec3(0.16, 0.34, 0.24), vec3(0.46, 0.1, 0.2), vec3(-0.12, 0.62, 0.16));

float smoothly(float k) {
    float c = clamp(k, 0.0, 1.0);
    return c * c * (3.0 - 2.0 * c);
}

float hash(int x, int y, int seed) {
    uint h = uint(x) * 0x27D4EB2Du ^ uint(y) * 0x165667B1u ^ uint(seed) * 0x9E3779B1u;
    h = (h ^ h >> 15u) * 0x85EBCA6Bu;
    h = (h ^ h >> 13u) * 0xC2B2AE35u;
    return float((h ^ h >> 16u) >> 8u) / 16777216.0;
}

vec3 rgb(float r, float g, float b) { return vec3(r, g, b) / 255.0; }

vec4 strip(sampler2D sheet, ivec2 p, float speed, int wide) {
    return texelFetch(sheet, ivec2((p.x + int(floor(Seconds * speed))) % wide, p.y), 0);
}

void main() {
    ivec2 size = textureSize(Sky, 0), p = clamp(ivec2(floor(at)), ivec2(0), size - 1);
    float grown = smoothly(Shown / 0.95), lean = BAYER[(p.y & 3) * 4 + (p.x & 3)] / 16.0;
    vec3 c = texelFetch(Sky, p, 0).rgb;

    // the moon's shine in the sky, in rings that grow with it
    vec2 d = (vec2(p) + 0.5 - Moon.xy) / Moon.z;
    float away = length(d), shine = clamp(1.35 - away / (2.2 + 4.2 * grown), 0.0, 1.0) * (0.14 + 0.86 * grown);
    c += rgb(46.0, 62.0, 84.0) * floor(shine * 7.0 + lean) / 7.0;

    vec4 cloud = strip(Far, p, Speeds.x, size.x);
    if (cloud.a > 0.0) c = cloud.rgb * (0.66 + 0.34 * grown);
    cloud = strip(Middle, p, Speeds.y, size.x);
    if (cloud.a > 0.0) c = cloud.rgb * (0.66 + 0.34 * grown);

    if (away < 1.0) {
        // its dark part keeps a breath of light; the bright one grows from a sickle on the right, as the moon waxes
        bool bright = d.x > cos(3.14159265 * (0.16 + 0.86 * grown)) * sqrt(1.0 - d.y * d.y), rim = away > 0.84;
        float sea = 0.0;
        for (int i = 0; i < 7; i++) sea = max(sea, 1.0 - distance(d, SEAS[i].xy) / SEAS[i].z);
        float soft = sea * 2.2 + (lean - 0.5) * 0.9;
        if (bright) c = soft > 0.95 ? rgb(176.0, 198.0, 236.0) : soft > 0.3 ? rgb(212.0, 226.0, 248.0) : rim ? rgb(224.0, 234.0, 252.0) : rgb(250.0, 252.0, 255.0);
        else c = rim ? rgb(46.0, 62.0, 120.0) : soft > 0.5 ? rgb(21.0, 31.0, 76.0) : rgb(27.0, 39.0, 90.0);
    }

    vec4 castle = texelFetch(Dark, p, 0);
    if (castle.a > 0.0) {
        vec4 full = texelFetch(Full, p, 0), gold = texelFetch(Gold, p, 0);
        c = mix(castle.rgb, full.rgb, grown);
        float when = floor(gold.a * 255.0 + 0.5);
        if (when < 255.0) {
            // it warms up, a little more than it stays, and flickers from then on
            float age = (Shown - when / 250.0) * 32.0, k = smoothly(age) * (1.0 + 0.22 * max(0.0, 1.0 - abs(age - 1.2)));
            if (k > 0.0) c += (gold.rgb - c) * k * (0.93 + 0.07 * sin(Seconds * 3.1 + when * 1.7));
        }
        if (full.a < 0.6) {
            float run = hash(p.x, int(floor(float(p.y) * 0.5 - Seconds * 11.0)), 9);
            if (run < 0.3) c += rgb(60.0, 66.0, 50.0);
            else if (run > 0.8) c *= vec3(0.78, 0.82, 0.9);
        } else if (full.a < 0.9) {
            // a spark: berries under the island, lanterns beside the paths
            float own = hash(p.x, p.y, 11);
            c *= 0.68 + 0.32 * sin(Seconds * (0.8 + 1.4 * own) + own * 6.28);
        }
    }

    // the clouds before the island sink where it floats, so that one sees what hangs under it
    int low = p.y - int(floor(Dip.z * smoothly(1.25 - abs(float(p.x) - Dip.x) / Dip.y) + 0.5));
    if (low >= 0) {
        cloud = strip(Near, ivec2(p.x, low), Speeds.z, size.x);
        if (cloud.a > 0.0) c = cloud.rgb * (0.72 + 0.28 * grown);
    }
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
