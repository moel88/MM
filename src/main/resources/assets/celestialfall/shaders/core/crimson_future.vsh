#version 150

// What will be, as King Crimson's Epitaph shows it (2.239.0, client/stand/CrimsonFuture): a body as it is at one moment of
// the time to come (CrimsonShot), or a mark of where it will strike, drawn into a picture of its own.

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
// where the body's feet are, and the way it faces (cosine, sine): its blocks are square to it
uniform vec3 Feet;
uniform vec2 Turn;

out vec2 skin;
out vec4 tone;
out vec3 on;
out vec3 there;
out float light;
// how far before the eye it is (blocks)
out float ahead;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    ahead = -(ModelViewMat * vec4(Position, 1.0)).z;
    skin = UV0;
    tone = Color;
    there = Position;
    vec3 o = Position - Feet;
    on = vec3(o.x * Turn.x + o.z * Turn.y, o.y, o.z * Turn.x - o.x * Turn.y);
    // lit as Minecraft lights a block's sides
    vec3 n = normalize(Normal + vec3(0.0, 1e-4, 0.0));
    light = n.x * n.x * 0.64 + n.z * n.z * 0.82 + n.y * n.y * (n.y > 0.0 ? 1.0 : 0.5);
}
