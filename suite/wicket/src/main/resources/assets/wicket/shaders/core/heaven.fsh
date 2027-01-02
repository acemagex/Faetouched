#version 150

// The sky of a castle's painted picture all around its land. Straight ahead, to the north, every pixel lies where the picture has it, so
// that nothing moves when that melts into the real castle. To the sides the picture's plane would grow without end: there it bends
// into a ring that closes behind the eye, of twice the sheets' width. Above and below are planes again, of stars and of clouds.
// The stars and the veil are those of prototypes/wicket-island-castle/paint.js (`sky`), worked out anew: in the picture the castle
// hides many of them. film/heaven.html there compares the two and shows the rest of the sky.

uniform sampler2D Sky;
uniform sampler2D Far;
uniform sampler2D Middle;
uniform sampler2D Near;

uniform float Seconds;
uniform float Focal;       // of the picture, in its pixels
uniform vec4 Moon;         // where the castle's moon is seen just now, and its radius as an angle; 0 without one
uniform vec3 Dip;          // as in picture.fsh
uniform vec3 Speeds;
uniform vec2 Eye;          // where the eye is, in blocks: the clouds below go by

in vec3 to;                // the way the eye looks

out vec4 fragColor;

const float BAYER[16] = float[16](0.5, 8.5, 2.5, 10.5, 12.5, 4.5, 14.5, 6.5, 3.5, 11.5, 1.5, 9.5, 15.5, 7.5, 13.5, 5.5);
const float PI = 3.14159265;
// the plane ends at the one and the ring is whole from the other on
const float FLAT = 50.0 * PI / 180.0, ROUND = 70.0 * PI / 180.0;
// how deep the clouds below lie, and how wide one of their pixels is, in blocks
const float DROP = 120.0, CELL = 0.6;
// how far under the horizon the heads of the three strips lie, in the picture's pixels
const vec3 HEADS = vec3(20.0, 50.0, 115.0);
const vec3 CLOUDS[5] = vec3[5](vec3(17.0, 29.0, 73.0), vec3(26.0, 44.0, 98.0), vec3(40.0, 65.0, 128.0), vec3(60.0, 91.0, 159.0), vec3(88.0, 123.0, 189.0));

float lean(ivec2 p) { return BAYER[(p.y & 3) * 4 + (p.x & 3)] / 16.0; }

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

float noise(vec2 p, float size, int seed) {
    vec2 q = p / size, f = floor(q), k = q - f;
    ivec2 a = ivec2(f);
    k = k * k * (3.0 - 2.0 * k);
    return mix(mix(hash(a.x, a.y, seed), hash(a.x + 1, a.y, seed), k.x), mix(hash(a.x, a.y + 1, seed), hash(a.x + 1, a.y + 1, seed), k.x), k.y);
}

// the veil of stars. Above the picture and beside it, it fades
float veil(ivec2 p, ivec2 size) {
    vec2 q = vec2(p), from = q - vec2(size) * vec2(0.62, 0.16);
    float across = (from.x * 0.55 + from.y * 1.05) / 74.0;
    if (abs(across) > 2.6) return 0.0;
    float there = smoothly(1.0 + q.y / 110.0) * smoothly(q.x / 110.0) * smoothly((float(size.x) - q.x) / 110.0);
    return there * exp(-across * across) * (0.35 + 0.9 * noise(q, 26.0, 210) * noise(q + vec2(50.0, 0.0), 9.0, 211));
}

// a star's size, 0 to 2, or -1 where none is
int star(ivec2 p, ivec2 size) {
    float up = min(1.0 - float(p.y) / (float(size.y) * 0.52), 1.3), h = hash(p.x, p.y, 212);
    // most pixels need no look at the veil
    if (up <= 0.04 || h > 0.0042 * 1.21 * 5.0) return -1;
    if (h >= 0.0042 * pow(up, 0.7) * (1.0 + veil(p, size) * 3.2)) return -1;
    float s = hash(p.x, p.y, 213);
    return s > 0.965 ? 2 : s > 0.7 ? 1 : 0;
}

vec3 shine(vec3 c, ivec2 p, float strong, float dim) {
    float phase = floor(hash(p.x, p.y, 214) * 100.0 + 0.5) / 100.0;
    vec3 own = hash(p.x, p.y, 215) < 0.2 ? vec3(255.0, 226.0, 178.0) : vec3(214.0, 228.0, 255.0);
    return mix(c, own / 255.0, (0.35 + 0.65 * abs(sin(Seconds * (0.5 + phase) + phase * 40.0))) * dim * strong);
}

// all stars that reach into this pixel: its own, and the rays of a large one beside it
vec3 stars(vec3 c, ivec2 p, ivec2 size, float dim) {
    if (dim <= 0.0) return c;
    int own = star(p, size);
    if (own >= 0) return shine(c, p, own > 0 ? 0.95 : 0.55, dim);
    for (int i = 0; i < 4; i++) {
        ivec2 q = p + ivec2(i == 0 ? 1 : i == 1 ? -1 : 0, i == 2 ? 1 : i == 3 ? -1 : 0);
        if (star(q, size) == 2) c = shine(c, q, 0.4, dim);
    }
    return c;
}

vec4 strip(sampler2D sheet, ivec2 p, float speed, ivec2 size) {
    // it goes on below its end
    int y = p.y < size.y ? p.y : size.y - 4 + (p.y & 3);
    if (y < 0) return vec4(0.0);
    // behind the viewer p.x is negative, and what % makes of a negative number is every graphics card's own affair: one cut the clouds
    // there by 2^32 modulo the sheet's width. So it is never given one
    return texelFetch(sheet, ivec2((p.x + int(floor(Seconds * speed)) + size.x * 4) % size.x, y), 0);
}

float heap(vec2 p) { return noise(p, 46.0, 401) * 0.55 + noise(p, 19.0, 402) * 0.3 + noise(p, 7.0, 403) * 0.15; }

// the sea of clouds under the island, lit from the north, where the moon stands
vec3 below(vec3 d) {
    ivec2 c = ivec2(floor((Eye + d.xz / -d.y * DROP) / CELL + vec2(Seconds * Speeds.z, 0.0)));
    float n = heap(vec2(c)), lit = n - heap(vec2(c) - vec2(0.0, 7.0));
    float v = clamp((n - 0.36) * 4.2 + lit * 2.4, 0.0, 3.99);
    return CLOUDS[int(floor(clamp(v + (lean(c) - 0.5) * 0.8, 0.0, 4.0)))] / 255.0;
}

void main() {
    ivec2 size = textureSize(Sky, 0);
    vec3 d = normalize(to);
    float wide = float(size.x), turn = atan(d.x, -d.z), side = abs(turn), level = length(d.xz);

    // how many pixels to a turn of one radian where the plane ends, and on the ring, across and up
    float edge = Focal / (cos(FLAT) * cos(FLAT)), lift = Focal / cos(FLAT);
    float even = (wide - Focal * tan(FLAT) - edge * (ROUND - FLAT) * 0.5) / (PI - (ROUND + FLAT) * 0.5);
    float across, up;
    if (side <= FLAT) {
        across = Focal * tan(side);
        up = Focal / cos(side);
    } else {
        float k = min((side - FLAT) / (ROUND - FLAT), 1.0);
        across = Focal * tan(FLAT) + (ROUND - FLAT) * (edge * k + (even - edge) * k * k * 0.5) + even * max(side - ROUND, 0.0);
        up = mix(lift, even, smoothly(k));
    }
    vec2 at = vec2(wide * 0.5 + sign(turn) * across, float(size.y) * 0.5 - up * d.y / max(level, 1e-4));

    // round the moon they pale
    float dim = Moon.w > 0.0 ? clamp(acos(clamp(dot(d, Moon.xyz), -1.0, 1.0)) / Moon.w / 4.5 - 0.35, 0.0, 1.0) : 1.0;
    vec3 c;
    if (at.y < -170.0) {
        ivec2 p = ivec2(floor(d.xz / d.y * Focal)) + ivec2(5000, -5000);
        c = stars(texelFetch(Sky, ivec2(0), 0).rgb, p, size, dim);
    } else {
        ivec2 p = ivec2(floor(vec2(at.x, min(at.y, 4000.0))));
        if (side <= FLAT && p.y >= 0 && p.y < size.y) {
            c = texelFetch(Sky, p, 0).rgb;
        } else {
            // the plain sky, from where the sheet has no veil
            int row = clamp(p.y, 0, size.y - 1);
            c = texelFetch(Sky, ivec2((row < 140 ? 0 : size.x - 4) + (p.x & 3), row), 0).rgb;
            c += vec3(26.0, 30.0, 52.0) / 255.0 * floor(clamp(veil(p, size) * 0.9, 0.0, 1.0) * 5.0 + lean(p) * 0.9) / 5.0;
        }
        c = stars(c, p, size, dim);
        // on the ring all is drawn smaller: about the heads of the clouds, or they would dive there like waves
        ivec3 y = ivec3(floor(min(at.y, 4000.0) + (side <= FLAT ? vec3(0.0) : HEADS * (1.0 - up / lift))));
        vec4 cloud = strip(Far, ivec2(p.x, y.x), Speeds.x, size);
        if (cloud.a > 0.0) c = cloud.rgb;
        cloud = strip(Middle, ivec2(p.x, y.y), Speeds.y, size);
        if (cloud.a > 0.0) c = cloud.rgb;
        cloud = strip(Near, ivec2(p.x, y.z - int(floor(Dip.z * smoothly(1.25 - abs(float(p.x) - Dip.x) / Dip.y) + 0.5))), Speeds.z, size);
        if (cloud.a > 0.0) c = cloud.rgb;
        // where the strips end, the sea of clouds begins: on the ring as deep as where the plane ends
        float deep = float(size.y) * 0.5 - (side <= FLAT ? up : lift) * d.y / max(level, 1e-4);
        if (smoothly((deep - float(size.y) + 40.0) / 130.0) > lean(p)) c = below(d);
    }
    fragColor = vec4(c, 1.0);
}
