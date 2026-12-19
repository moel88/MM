#version 150

// Stone Free's H, the Möbius strip (2.210.0): its band, drawn as the anime draws it (the user's picture of Jolyne): a
// ribbon of fine threads, clear sky blue across its face and deep blue at its edges and in its shade, the threads lit
// silken where the light runs along them and streaked with light, outlined dark (the outline is its own pass: the
// band's far side pushed out, stone_free_band.vsh).
//
// Its face is many threads lying side by side along it, each round (lit down its middle, a fine dark line between it and
// the next), wandering a little across it as they go (as water's lines do in the anime's), a silken sheen on them where
// they lie square to the light (each thread its own, a little apart from the next), and streaks of light running along
// each. All of it flows along the band as its light goes round (UV0's along runs on with it), and the light in it
// (Color's red: packets of it running round each eight with their tails, a blow's swells) shines out of its threads (its
// green: how far the way along it lies toward the half way between the light and the eye, for the sheen). The
// band has but one side: a thread round it comes back to the band's other edge after once round, so every pattern on it
// is laid out to meet itself there (an even count of threads, a thread's the same as the one across from it's, whole
// waves and streaks once round, even ones round it).
//
// The lining of a hole through the body (UV1 1) is the same thread wound round the hole's inside, deep blue.

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec2 band;
in vec3 viewNormal;
in vec3 viewPos;
flat in ivec2 kind;

out vec4 fragColor;

const float TAU = 6.2831853;
// Its colours: the outline's, deep blue (its edges, its shade), its own blue, clear sky blue (across its face), and the
// white of its light.
const vec3 INK = vec3(0.02, 0.05, 0.15);
const vec3 DEEP = vec3(0.04, 0.15, 0.45);
const vec3 MID = vec3(0.13, 0.42, 0.88);
const vec3 SKY = vec3(0.44, 0.77, 1.0);
const vec3 LIT = vec3(0.86, 0.96, 1.0);
// Where its light comes from as seen (from the upper left, a little toward the eye): the same however the band is
// turned, as it would be drawn by hand (StoneMobiusFeature.KEY the same, for its sheen).
const vec3 KEY = vec3(-0.58, 0.72, 0.38);

float hash(float n) {
    return fract(sin(n * 91.3458) * 47453.5453);
}

vec4 fogged(vec4 inColor, float vertexDistance, float fogStart, float fogEnd, vec4 fogColor) {
    if (vertexDistance <= fogStart) {
        return inColor;
    }
    float fogValue = vertexDistance < fogEnd ? smoothstep(fogStart, fogEnd, vertexDistance) : 1.0;
    return vec4(mix(inColor.rgb, fogColor.rgb, fogValue * fogColor.a), inColor.a);
}

void main() {
    float shown = vertexColor.a;
    if (shown < 0.004) {
        discard;
    }
    if (kind.x == 2) {
        fragColor = fogged(vec4(INK, shown) * ColorModulator, vertexDistance, FogStart, FogEnd, FogColor);
        return;
    }
    vec3 n = normalize(viewNormal);
    vec3 eye = normalize(-viewPos);
    vec3 key = normalize(KEY);
    float facing = clamp(dot(n, eye), 0.0, 1.0);
    float toward = dot(n, key);
    float energy = vertexColor.r * 2.0;
    vec3 col;
    float a;
    if (kind.x == 0) {
        float fibers = float(max(kind.y & 63, 2));
        float streaks = float(kind.y >> 6);
        // the threads lying along it, wandering a little across it as they go
        float wander = 0.5 * sin(TAU * (3.0 * band.x + 2.0 * band.y) + 1.3) + 0.28 * sin(TAU * (8.0 * band.x - 2.0 * band.y) + 4.1);
        float f = band.y * fibers + wander;
        float k = floor(f);
        float x = fract(f) - 0.5;
        // (fine as they are, the threads and their streaks fade where the band is too small on the screen to show them)
        float detail = 1.0 - smoothstep(0.35, 0.8, fwidth(f));
        // (each thread the same as the one across the band from it: the band meets itself half turned)
        float kk = mod(k, fibers * 0.5);
        float h1 = hash(kk + 1.0);
        float h2 = hash(kk + 17.0);
        float h3 = hash(kk + 33.0);
        float crown = 1.0 - 4.0 * x * x;
        float seam = smoothstep(0.34, 0.5, abs(x)) * detail;
        // streaks of light running along each thread, long and short, bright and faint
        float run = band.x * streaks + h1 * 5.0 + 0.12 * sin(TAU * (2.0 * band.x + h2));
        float streak = pow(0.5 + 0.5 * cos(TAU * run), mix(5.0, 26.0, h2));
        streak *= (0.3 + 0.7 * h3) * detail * (1.0 - smoothstep(0.25, 0.6, fwidth(run)));
        // its shading in three tones: deep at its edges and in its shade, its blue across its face, sky blue where it
        // turns toward the light (the light going round in it shows against its blue)
        float tone = 0.4 * facing + 0.6 * (0.5 + 0.5 * toward);
        col = mix(DEEP, MID, smoothstep(0.3, 0.38, tone));
        col = mix(col, SKY, smoothstep(0.8, 0.88, tone) * 0.85);
        // each thread round, a fine dark line between it and the next
        col *= mix(1.0, 0.8 + 0.35 * crown * (0.6 + 0.8 * h3), detail);
        col = mix(col, DEEP * 0.55, seam * 0.55);
        // a silken sheen along the threads where they lie square to the half way between the light and the eye (the way
        // along them as each point of the band has it: Color's green), each thread's leaning a little apart from the next's
        float shift = ((h1 - 0.5) * 0.6 + x * 0.3) * detail;
        float th = (vertexColor.g * 2.0 - 1.0 + shift * dot(n, normalize(key + eye))) / sqrt(1.0 + shift * shift);
        float sheen = pow(max(0.0, 1.0 - th * th), 40.0);
        sheen = smoothstep(0.2, 0.55, sheen) * mix(1.0, 0.45 + 0.55 * crown, detail) * smoothstep(-0.2, 0.3, toward);
        col = mix(col, LIT, sheen * 0.7);
        // (its streaks faint where no light goes round: brightest in a packet of it, below)
        col = mix(col, LIT, streak * (0.2 + 0.3 * smoothstep(0.3, 0.8, tone)));
        // a cool light round its edge
        col = mix(col, SKY, pow(1.0 - facing, 2.5) * 0.4);
        // its gloss: one sharp highlight where the light glances off it to the eye
        float gloss = smoothstep(0.92, 0.95, dot(reflect(-key, n), eye));
        col = mix(col, vec3(1.0), gloss * 0.7);
        // the light going round in it: the band a little deeper where none goes, lit up sky blue where it does, its
        // threads brightest down their middles, in their streaks and their sheen, white hot at a packet's head
        col *= 0.86 + 0.14 * clamp(energy * 1.5, 0.0, 1.0);
        col = mix(col, SKY * 1.1, clamp(energy * 0.5, 0.0, 0.75));
        col += LIT * energy * (0.1 + 0.25 * crown + 1.1 * streak + 0.3 * sheen);
        col = mix(col, vec3(1.0), smoothstep(0.6, 1.3, energy) * (0.5 + 0.45 * crown));
        a = 0.92 + 0.08 * min(energy, 1.0);
    } else {
        // the thread lining a hole: finely wound round its inside, deep blue, its windings lit along their crowns
        float c = band.x + band.y;
        float detail = 1.0 - smoothstep(0.3, 0.75, fwidth(c));
        float x = fract(c) - 0.5;
        float crown = 1.0 - 4.0 * x * x;
        float groove = smoothstep(0.34, 0.5, abs(x)) * detail;
        float tone = 0.5 + 0.5 * toward;
        col = mix(DEEP * 0.6, MID * 0.85, smoothstep(0.35, 0.85, tone));
        col *= mix(1.0, 0.82 + 0.3 * crown, detail);
        col = mix(col, INK, groove * 0.4);
        col += SKY * energy * 0.35 * (0.4 + 0.6 * crown);
        a = 0.97;
    }
    // its own light: nearly as bright in the dark as in the day
    col *= mix(vec3(0.7), vec3(1.0), lightMapColor.rgb);
    vec4 color = vec4(col, min(1.0, a) * shown) * ColorModulator;
    fragColor = fogged(color, vertexDistance, FogStart, FogEnd, FogColor);
}
