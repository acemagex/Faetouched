#version 150

// The door's own picture, 96 by 106 points: 16 to a block, from three blocks left of its middle to three right of it, and from
// five points under its sill up. In the opening: night, stars and gold, and nothing at all where the world is seen. On the stones
// about it: what lies over them. Colours are multiplied by how much there is of them already, so that gold can hide the stone,
// a groove can darken it and a glow can light it, all in one picture.
// The look was drawn first as a page that runs by itself: prototypes/wicket-door-look/index.html. Keep the two alike.

uniform float Seconds;  // in steps of a twentieth
uniform float Level;    // how far the world is, 0 to 1
uniform float Turned;   // how far the whirl has turned. Its speed grows with Level, so it is summed up outside
uniform float Fallen;   // how far the stars were drawn in
uniform float Open;     // how far the door has opened, 0 to 1, once the world is there

out vec4 fragColor;

const float ROUND = 6.28318;

vec3 rgb(float r, float g, float b) { return vec3(r, g, b) / 255.0; }

// everything ends in one of a few colours
vec3 night(float i, float v) {
    vec3 c = mix(rgb(6., 7., 26.), rgb(11., 7., 32.), v);
    c = mix(c, mix(rgb(10., 14., 48.), rgb(24., 14., 60.), v), step(1.0, i));
    c = mix(c, mix(rgb(17., 27., 84.), rgb(41., 25., 96.), v), step(2.0, i));
    c = mix(c, mix(rgb(27., 47., 130.), rgb(64., 40., 140.), v), step(3.0, i));
    c = mix(c, mix(rgb(43., 78., 182.), rgb(94., 64., 184.), v), step(4.0, i));
    c = mix(c, mix(rgb(78., 130., 224.), rgb(138., 106., 222.), v), step(5.0, i));
    return mix(c, mix(rgb(156., 200., 248.), rgb(200., 174., 246.), v), step(6.0, i));
}

vec3 gold(float i) {
    vec3 c = rgb(92., 50., 18.);
    c = mix(c, rgb(146., 84., 22.), step(1.0, i));
    c = mix(c, rgb(200., 130., 30.), step(2.0, i));
    c = mix(c, rgb(240., 178., 50.), step(3.0, i));
    c = mix(c, rgb(255., 217., 102.), step(4.0, i));
    return mix(c, rgb(255., 244., 196.), step(5.0, i));
}

float h1(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
vec2 h2(vec2 p) { return vec2(h1(p), h1(p + 37.3)); }

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(h1(i), h1(i + vec2(1.0, 0.0)), f.x), mix(h1(i + vec2(0.0, 1.0)), h1(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < 3; i++) { s += a * noise(p); p = mat2(1.6, 1.2, -1.2, 1.6) * p; a *= 0.5; }
    return s * 1.14;
}

// one star: a point, a cross, or a cross with long arms, as strongly as it twinkles just now
float star(vec2 q, vec2 at, float big, float tw) {
    vec2 d = abs(floor(q * 16.0) - floor(at * 16.0));
    float far = d.x + d.y, arm = min(d.x, d.y);
    if (far < 0.5) return tw > 0.12 ? (tw > 0.45 ? 3.0 : 2.0) : 0.0;
    if (far < 1.5) return tw > 0.50 && big > 0.35 ? 2.0 : 0.0;
    return far < 2.5 && arm < 0.5 && tw > 0.72 && big > 0.68 ? 1.0 : 0.0;
}

// x is white, y is gold
vec2 kind(float s, float k) { return k > 0.45 ? vec2(0.0, s) : vec2(s, 0.0); }

// stars on a net of spokes and rings that turns and is drawn in to the middle
vec2 falling(vec2 q, float r, float a, float spokes, float rings, float turn, float pull, float seed, float much) {
    vec2 cell = floor(vec2((a + turn) / ROUND * spokes, log(r + 0.04) * rings + pull));
    // the rows are counted round in 64, so that Fallen can begin anew
    vec2 id = vec2(mod(cell.x, spokes), mod(cell.y, 64.0)) + seed, rnd = h2(id);
    float k = h1(id + 9.0), a1 = (cell.x + 0.2 + 0.6 * rnd.x) / spokes * ROUND - turn, r1 = exp((cell.y + 0.2 + 0.6 * rnd.y - pull) / rings) - 0.04;
    vec2 w = vec2(cos(a1), sin(a1));
    if (k < 0.30 || r1 < 0.22) return vec2(0.0);
    return kind(star(q, w * r1 / length(w * vec2(1.0, 0.84)), k * 1.1 - 0.1, much * (0.5 + 0.5 * sin(Seconds * (1.5 + 2.0 * k) + k * 40.0))), rnd.x);
}

// the same at rest: they twinkle and rise slowly, spread over the whole door
vec2 drifting(vec2 q, float net, float seed, float much) {
    vec2 o = vec2(sin(Seconds * 0.13 + seed) * 0.35, -Seconds * 0.05 * (2.0 + seed)), cell = floor(q * net + o), id = cell + seed * 31.0, rnd = h2(id);
    float k = h1(id + 9.0);
    if (k < 0.58) return vec2(0.0);
    return kind(star(q, (cell + 0.25 + 0.5 * rnd - o) / net, k, much * pow(0.5 + 0.5 * sin(Seconds * (0.7 + 1.3 * k) + k * 60.0), 1.4)), rnd.y);
}

// how far along the frame a point lies: up a side, round the corner, to the middle of the top (6.5), and how far off its middle line
vec2 along(vec2 v) {
    float x = abs(v.x);
    if (v.y < 4.0) return vec2(v.y, x - 2.0);
    if (x < 1.5) return vec2(5.0 + 1.5 - x, v.y - 4.5);
    vec2 k = vec2(x - 1.5, v.y - 4.0);
    return vec2(4.0 + atan(k.y, k.x) / 1.5708, length(k) - 0.5);
}

vec4 surface(vec2 q, float rim, float lit) {
    float r = length(q * vec2(1.0, 0.84)), a = atan(q.y, q.x);
    float turn = a + Turned + mix(0.35, 2.3, Level) * log(r + 0.10);
    vec2 n = vec2(cos(turn), sin(turn)) * r;
    float f = fbm(n * 1.5 + vec2(3.0, Seconds * 0.05)), g = fbm(n * 2.6 + f * 2.0 + vec2(7.0, -Seconds * 0.07));
    float dark = 0.06 + 0.46 * smoothstep(0.30, 0.78, f) + 0.10 * smoothstep(0.5, 0.9, g), warm = 0.0;
    // arms of light, blue without and gold within
    float arm = pow(0.5 + 0.5 * cos(3.0 * turn + g * 2.4), 3.0) * smoothstep(0.04, 0.45, Level) * (1.0 - smoothstep(0.15, 2.4, r));
    dark += arm * (0.30 + 0.30 * Level);
    warm += arm * (1.0 - smoothstep(0.15, 1.35, r)) * smoothstep(0.10, 0.75, Level) * 0.95;
    // rings that fall into it
    for (int i = 0; i < 3; i++) {
        float k = fract(Seconds * 0.28 + float(i) / 3.0), e = (r - 2.5 * (1.0 - k) * (1.0 + 0.05 * sin(a * 5.0 + Seconds))) * 9.0;
        dark += exp(-e * e) * k * (1.0 - k) * 1.5 * smoothstep(0.30, 0.50, Level);
    }
    // threads of gold
    warm += (1.0 - smoothstep(0.010, 0.050, abs(fbm(n * 2.1 + vec2(Seconds * 0.10, 11.0)) - 0.50))) * smoothstep(0.50, 0.85, Level) * (1.0 - smoothstep(0.4, 1.9, r)) * 0.55;
    // comets, one after another
    float comet = 0.0;
    for (int i = 0; i < 6; i++) {
        float j = float(i), on = step(0.20 + 0.11 * j, Level), head = 2.6 * (1.0 - fract(Seconds * (0.20 + 0.025 * j) + j * 0.37));
        float way = j * 2.3 - Turned * 0.35 - 1.5 * log(r + 0.10), off = (mod(a - way + 3.14159, ROUND) - 3.14159) * r, tail = r - head;
        comet = max(comet, on * step(0.0, tail) * step(abs(off), 0.055 - 0.02 * tail) * (1.0 - tail / 0.9) * step(0.12, head));
    }
    // rays and the heart
    warm += pow(0.5 + 0.5 * sin(a * 8.0 + Seconds * 0.6 + 2.0 * sin(a * 3.0 - Seconds * 0.8)), 3.0) * exp(-r * 1.2) * smoothstep(0.55, 1.0, Level) * 0.55;
    float heart = (0.05 + 0.36 * Level * Level) * (1.0 + 0.07 * sin(Seconds * 5.0));
    warm += exp(-r * r / (heart * heart)) * 1.3 * smoothstep(0.0, 0.06, Level) + exp(-r / (heart * 2.4)) * 0.5 * Level;
    // the world is there: the gold goes on turning and spreads along its own arms, until it fills the door
    float spread = clamp(Open / 0.46, 0.0, 1.0), strands = 0.5 + 0.5 * cos(3.0 * turn + g * 3.2), full = 0.0;
    if (Open > 0.0) full = step(r, 0.35 + 3.0 * spread * spread * (3.0 - 2.0 * spread) + 0.9 * (strands - 0.6) * (1.0 - spread * spread));

    float violet = step(0.56, noise(n * 1.9 + vec2(20.0, Seconds * 0.04)));
    vec3 c = night(clamp(floor(dark * 7.5) - step(rim, 0.07), 0.0, 6.0), violet);
    if (warm > 0.22) c = gold(min(1.0 + floor((warm - 0.22) * 5.5), 5.0));
    if (full > 0.5) {
        float grain = 0.55 * strands + 0.75 * fbm(n * vec2(2.4, 2.4) + vec2(Seconds * 0.3, 4.0)) - 0.18 + 0.35 * exp(-r * 1.6);
        c = gold(clamp(floor(1.0 + grain * 4.2), 1.0, 5.0));
    }
    float k = smoothstep(0.01, 0.14, Level) * (1.0 - full);
    vec2 s = vec2(0.0);
    if (Level < 0.14) s = max(max(drifting(q, 1.6, 1.0, 1.0 - k), drifting(q, 2.5, 2.0, 0.85 * (1.0 - k))), drifting(q, 3.6, 3.0, 0.44 * (1.0 - k)));
    if (k > 0.0) s = max(s, max(max(falling(q, r, a, 11.0, 2.9, Turned * 0.55, Fallen * 0.55, 1.0, k), falling(q, r, a, 8.0, 2.2, Turned * 0.8, Fallen * 0.8, 21.0, k)), falling(q, r, a, 6.0, 1.6, Turned * 1.1, Fallen * 1.1, 51.0, k)));
    if (s.x > 0.5) c = s.x > 2.5 ? vec3(1.0) : s.x > 1.5 ? rgb(190., 216., 255.) : rgb(108., 150., 232.);
    if (s.y > 0.5) c = gold(s.y > 2.5 ? 5.0 : s.y > 1.5 ? 3.0 : 2.0);
    if (comet > 0.0 && full < 0.5) c = comet > 0.75 ? vec3(1.0) : gold(floor(1.0 + comet * 5.5));
    // the frame's gold lies on the rim of it
    if (rim < 0.07 && lit > 0.5 && full < 0.5) c = gold(1.0 + step(0.5, h1(floor(q * 16.0) + floor(Seconds * 4.0))));

    // then the middle opens in the same whirl, ever faster, and the world is behind it
    float open = clamp((Open - 0.34) / 0.66, 0.0, 1.0);
    if (open > 0.0) {
        float wind = a + Turned * 1.25 + (2.9 - 1.2 * open) * log(r + 0.10), curl = fbm(vec2(cos(wind), sin(wind)) * r * 2.2 + vec2(5.0, Seconds * 0.4)) - 0.5;
        float reach = 3.9 * pow(open, 1.9), arms = 0.5 * cos(3.0 * wind + 4.0 * curl) + 1.1 * curl;
        float e = r - reach + arms * min(0.16 + 0.75 * reach, 0.85) * (1.0 - open * open * open);
        if (e < 0.0) return vec4(0.0);
        if (e < 0.065) c = gold(5.0);
        else if (e < 0.15) c = gold(4.0);
    }
    return vec4(c, 1.0);
}

// What lies on the stones of the frame: two strands that wind about each other, rails beside them, a pearl in every eye. Each fills at its own pace
vec4 frame(vec2 v, vec2 px) {
    vec2 p = along(v);
    float front = Level * 7.6 - 0.2, wave = 0.24 * sin(p.x * 3.1416), rough = (h1(px + 3.0) - 0.5) * 0.30;
    float a1 = abs(p.y - wave), a2 = abs(p.y + wave), eye = length(vec2(fract(p.x) - 0.5, p.y)), at = p.x + rough - front;
    float line = 0.0, full = 0.0;
    if (abs(abs(p.y) - 0.406) < 0.033) { line = 1.0; full = step(at, -0.65); }
    if (a2 < 0.062) { line = 1.0; full = step(at, -0.35); }
    if (a1 < 0.062) { line = 1.0; full = step(at, 0.0); }
    if (eye < 0.062) { line = 1.0; full = step(at, -0.20); }
    float tip = (1.0 - smoothstep(0.0, 0.55, abs(p.x - front))) * step(0.005, Level) * step(Level, 0.985), flash = smoothstep(0.02, 0.18, Open) * (1.0 - smoothstep(0.2, 0.9, Open));
    float gleam = pow(0.5 + 0.5 * sin(p.x * 1.9 - Seconds * 2.4), 10.0);
    vec4 c;
    if (line > 0.5) {
        float flow = fbm(vec2(p.x * 2.5 - Seconds * 1.1, p.y * 7.0));
        // unlit it is a groove in the stone
        c = full > 0.5 ? vec4(gold(clamp(floor(1.4 + flow * 2.6 + gleam * 2.0 + flash * 2.0 + 2.0 * step(-0.18, at)), 1.0, 5.0)), 1.0) : vec4(vec3(0.0), 0.48);
    } else {
        // the gold lights the stone beside it
        float near = exp(-min(a1, a2) * 7.0) * step(p.x, front);
        c = vec4(vec3(0.20, 0.08, 0.0) * clamp(near * (0.5 + 0.5 * gleam + flash) + 0.55 * tip, 0.0, 1.2), 0.0);
    }
    // sparks that fly up from the tip
    float up = floor(Seconds * (9.0 + 9.0 * h1(vec2(px.x, 1.0))));
    if (h1(vec2(px.x, px.y - up)) > 0.90 && tip * step(front - 0.15, p.x) > 0.25) c = vec4(gold(3.0 + floor(3.0 * h1(px))), 1.0);
    return c;
}

void main() {
    // the middle of this point, in blocks from the middle of the sill
    vec2 v = gl_FragCoord.xy / 16.0 - vec2(3.0, 0.3125), px = floor(v * 16.0);
    vec4 c;
    if (abs(v.x) < 1.5 && v.y > 0.0 && v.y < 4.0) {
        float rim = min(1.5 - abs(v.x), 4.0 - v.y);
        vec2 p = along(vec2(1.5, v.y));
        c = surface(v - vec2(0.0, 2.0), rim, step(4.0 - v.y < 0.07 ? 6.5 - abs(v.x) : p.x, Level * 7.6 - 0.2));
    } else {
        // night or gold, the door lights the stones about it
        float near = length(max(abs(v - vec2(0.0, 2.0)) - vec2(1.5, 2.0), 0.0));
        vec3 glow = mix(vec3(0.07, 0.13, 0.38), vec3(0.62, 0.38, 0.10), smoothstep(0.1, 0.9, Level));
        // it ends before the picture does
        float ends = smoothstep(0.0, 0.5, min(3.0 - abs(v.x), 6.3125 - v.y));
        if (abs(v.x) < 2.5 && v.y > 0.0 && v.y < 5.0) c = frame(v, px) + vec4(glow * exp(-near * 2.6) * (0.10 + 0.20 * Level), 0.0);
        else c = vec4(glow * exp(-near * 1.5) * (0.28 + 0.30 * Level) * ends, 0.0);
    }
    // dust that drifts out of the door into the hall
    for (int i = 0; i < 2; i++) {
        float j = float(i), z = 2.2 + j * 1.3;
        vec2 o = vec2(sin(Seconds * 0.4 + j) * 0.4, -Seconds * (0.35 + 0.15 * j)), id = floor(v * z + o), at = (id + 0.2 + 0.6 * h2(id + j * 17.0) - o) / z;
        float k = h1(id + 3.0 + j), tw = (0.5 + 0.5 * sin(Seconds * 2.0 + k * 50.0)) * smoothstep(0.45, 0.9, Level) * (1.0 - 0.6 * Open);
        if (k > 0.72 && tw > 0.35 && length(v - vec2(0.0, 2.2)) < 3.1 && floor(at * 16.0) == px) c = vec4(gold(3.0 + floor(tw * 2.9)), 1.0);
    }
    fragColor = c;
}
