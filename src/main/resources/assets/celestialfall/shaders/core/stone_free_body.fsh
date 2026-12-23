#version 150

// Stone Free's thread body: the body as the game draws it, come undone into thread.
//
// (2.203.0) The body itself is wound thread. Round the torso, each arm and each leg the skin is cut in a winding gap
// (what is behind the body is seen through it, and the inside of its far side), and what is left between the turns of
// the gap is thread lying side by side: strands with a groove between them, a pale thread along each edge. It comes
// undone from the neck down as the skill begins, is thrown wider for a moment as a basic attack goes through it, and
// winds shut from the feet up as it ends. All of it is laid out on the skin itself: the four sides of a limb lie side
// by side across the skin, so a slanted stripe on the skin is a winding round the limb, whole across its corners and
// across its elbow or knee. The head is left as it is.
//
// (2.202.0) The holes a basic attack goes through. Each hole: where its middle is on the torso (x, y: blocks), how wide
// it is open (its radius) and its own uneven edge (a number: StoneBodyShapes.edge is the same edge, the thread round it
// is laid by; below 0, a round hole: (2.210.0) the inside of a loop of Stone Free's H's eights, (2.235.0) the one King
// Crimson's arm leaves through a belly, whoever's it is). Only the torso and the jacket over it are cut (their part of
// the skin), so an arm or a leg in front of a hole is whole.

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

uniform vec4 Hole0;
uniform vec4 Hole1;
uniform vec4 Hole2;
uniform vec4 Hole3;
uniform vec4 Hole4;
// how far the body is undone into thread (0 whole, 1 thread), its clock (seconds), how wide a blow going through it has
// thrown it (0 to 1), and how far round an arm is on the skin (16 of its pixels; a slim arm 14)
uniform vec4 Thread;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;
in vec4 normal;
in vec2 bodyAt;

out vec4 fragColor;

// The winding (StoneBodyShapes has the same numbers, for the checks): skin pixels along a limb from one turn of the gap
// to the next, how much of that the gap takes once undone and how much more as a blow goes through, the strands of
// thread between two turns, how fast the winding runs along the body (turns a second), and how much later the feet come
// undone than the neck (of the whole).
const float BAND = 4.4;
const float GAP = 0.36;
const float GAP_PULSE = 0.2;
const float STRANDS = 4.0;
const float DRIFT = 0.16;
const float SWEEP = 0.9;

// The thread's own colours (StoneThreads' picture: pale sky blue, white where it is lit) and the dark of the body's inside.
const vec3 THREAD_PALE = vec3(0.66, 0.84, 0.97);
const vec3 THREAD_LIT = vec3(0.95, 0.985, 1.0);
const vec3 INSIDE = vec3(0.07, 0.11, 0.21);

bool holed(vec4 hole) {
    if (hole.z <= 0.0) {
        return false;
    }
    vec2 d = bodyAt - hole.xy;
    float far = dot(d, d);
    // (2.210.0) a round hole (Stone Free's H: the inside of a loop of its eights, its band's inner edge over its edge)
    if (hole.w < 0.0) {
        return far < hole.z * hole.z;
    }
    if (far < hole.z * hole.z * 0.7) {
        return true;
    }
    float turn = atan(d.y, d.x);
    float edge = hole.z * (1.0 + 0.07 * sin(2.0 * turn + hole.w) + 0.035 * sin(3.0 * turn + 1.7 * hole.w));
    return far < edge * edge;
}

// Where on a wound part of the skin a point lies (skin pixels of a 64 by 64 skin): how far round the part (0 to 1), how
// far down it (0 to 12), how far down the body (0 the neck, 24 the feet), and which part (1 the torso, 2 and 3 the right
// and left arm, 4 and 5 the right and left leg; 0: none of them, the head or an end of a limb).
vec4 woundAt(vec2 p) {
    float arm = Thread.w;
    if (p.y >= 20.0 && p.y < 32.0 || p.y >= 36.0 && p.y < 48.0) {
        float y = p.y >= 36.0 ? p.y - 36.0 : p.y - 20.0;
        if (p.x < 16.0) {
            return vec4(p.x / 16.0, y, y + 12.0, 4.0);
        }
        if (p.x < 40.0) {
            return vec4((p.x - 16.0) / 24.0, y, y, 1.0);
        }
        if (p.x < 40.0 + arm) {
            return vec4((p.x - 40.0) / arm, y, y, 2.0);
        }
    } else if (p.y >= 52.0 && p.y < 64.0) {
        float y = p.y - 52.0;
        if (p.x < 32.0) {
            return vec4(fract(p.x / 16.0), y, y + 12.0, 5.0);
        }
        if (p.x < 32.0 + arm) {
            return vec4((p.x - 32.0) / arm, y, y, 3.0);
        }
        if (p.x >= 48.0 && p.x < 48.0 + arm) {
            return vec4((p.x - 48.0) / arm, y, y, 3.0);
        }
    }
    return vec4(0.0);
}

// An end of a wound part (the top of a shoulder, the sole of a foot, the lids of the torso; their sleeves' too): how far
// down the body its part's middle is (6 the torso and the arms, 18 the legs), or less than none: not one.
float endAt(vec2 p) {
    if (p.y >= 16.0 && p.y < 20.0 || p.y >= 32.0 && p.y < 36.0) {
        if (p.x >= 4.0 && p.x < 12.0) {
            return 18.0;
        }
        if (p.x >= 20.0 && p.x < 36.0 || p.x >= 44.0 && p.x < 52.0) {
            return 6.0;
        }
    } else if (p.y >= 48.0 && p.y < 52.0) {
        if (p.x >= 4.0 && p.x < 12.0 || p.x >= 20.0 && p.x < 28.0) {
            return 18.0;
        }
        if (p.x >= 36.0 && p.x < 44.0 || p.x >= 52.0 && p.x < 60.0) {
            return 6.0;
        }
    }
    return -1.0;
}

float undoneAt(float height) {
    float local = clamp(Thread.x * (1.0 + SWEEP) - SWEEP * height / 24.0, 0.0, 1.0);
    return local * local * (3.0 - 2.0 * local);
}

vec4 fogged(vec4 inColor, float vertexDistance, float fogStart, float fogEnd, vec4 fogColor) {
    if (vertexDistance <= fogStart) {
        return inColor;
    }
    float fogValue = vertexDistance < fogEnd ? smoothstep(fogStart, fogEnd, vertexDistance) : 1.0;
    return vec4(mix(inColor.rgb, fogColor.rgb, fogValue * fogColor.a), inColor.a);
}

void main() {
    if (texCoord0.x > 0.25 && texCoord0.x < 0.625 && texCoord0.y > 0.25 && texCoord0.y < 0.75
        && (holed(Hole0) || holed(Hole1) || holed(Hole2) || holed(Hole3) || holed(Hole4))) {
        discard;
    }
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.1) {
        discard;
    }
    // what of it is thread here: none, the body as it is
    float lit = 0.0;
    if (Thread.x > 0.0) {
        // (the lid inside an elbow or a knee is one point of the skin all over: it is not drawn in a body come undone,
        // or it would be seen through the winding)
        if (fwidth(texCoord0.x) + fwidth(texCoord0.y) == 0.0) {
            discard;
        }
        vec4 at = woundAt(texCoord0 * 64.0);
        if (at.w == 0.0) {
            // an end of a part: a winding has no lid. It darkens to the body's inside and is gone as its part comes undone
            float end = endAt(texCoord0 * 64.0);
            if (end >= 0.0) {
                float local = undoneAt(end);
                if (local > 0.45) {
                    discard;
                }
                color.rgb = mix(color.rgb, INSIDE, 0.85 * smoothstep(0.0, 0.45, local));
            }
        } else {
            float local = undoneAt(at.z);
            if (local > 0.0) {
                // the winding: twice round the torso for each turn along it, once round a limb; a left arm and a right
                // leg wound the other way, each part from its own place
                float way = (at.w == 3.0 || at.w == 4.0) ? -1.0 : 1.0;
                float phase = way * (at.w == 1.0 ? 2.0 : 1.0) * at.x + at.y / BAND + 0.37 * at.w + Thread.y * DRIFT;
                float along = fract(phase);
                float wide = fwidth(phase);
                float gap = (GAP + GAP_PULSE * Thread.z) * local;
                if (along < gap) {
                    discard;
                }
                // between two turns of the gap: strands lying side by side, a groove between each and the next
                float across = (along - gap) / (1.0 - gap);
                float strand = abs(fract(across * STRANDS) - 0.5) * 2.0;
                float groove = smoothstep(0.5, 1.0, strand);
                // (each strand round: lit along its middle)
                float crown = 1.0 - smoothstep(0.0, 0.42, strand);
                // the thread along each edge of the gap
                float soft = max(wide * 1.5, 0.004);
                float rim = 1.0 - smoothstep(0.075 - soft, 0.075 + soft, min(across, 1.0 - across));
                // where it is coming undone, or winding shut, just now
                float front = local * (1.0 - local) * 4.0;
                vec3 thread = mix(THREAD_LIT, THREAD_PALE, strand * strand);
                if (gl_FrontFacing) {
                    color.rgb = mix(color.rgb, thread, (0.4 + 0.3 * rim) * local);
                    color.rgb *= 1.0 - 0.5 * groove * local;
                    color.rgb = mix(color.rgb, THREAD_LIT, (0.55 * rim + 0.2 * crown * (1.0 - rim)) * local);
                    lit = (0.16 * rim + 0.45 * front + (0.2 + 0.5 * rim) * Thread.z) * local;
                } else {
                    // its inside, through the winding of its near side: dark, its strands just seen
                    color.rgb = mix(color.rgb, INSIDE * (1.0 + 0.9 * (1.0 - groove)), 0.82 * local);
                    lit = (0.12 * front + 0.12 * Thread.z) * local;
                }
            }
        }
    }
    color *= vertexColor * ColorModulator;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;
    // (the thread's own light: its edges, the line it comes undone along, a blow going through it)
    color.rgb += THREAD_LIT * lit;
    fragColor = fogged(color, vertexDistance, FogStart, FogEnd, FogColor);
}
