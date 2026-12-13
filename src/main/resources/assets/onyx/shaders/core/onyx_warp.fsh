#version 120

// Block-wireframe teleport transition. The depth buffer is turned back into world positions
// relative to the player's anchor block, so every surface splits into one-block cells.
// uMode 1 sweeps a glowing ring inward over the captured departure frame until the screen is black;
// uMode 0 reveals the new world from the player's feet outward.

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform vec4 uInverse0;
uniform vec4 uInverse1;
uniform vec4 uInverse2;
uniform vec4 uInverse3;
uniform vec4 uLook0;   // inverse view-projection of the current camera (free look)
uniform vec4 uLook1;
uniform vec4 uLook2;
uniform vec4 uLook3;
uniform vec4 uFrozen0; // view-projection of the captured departure camera
uniform vec4 uFrozen1;
uniform vec4 uFrozen2;
uniform vec4 uFrozen3;
uniform float uReproject; // 1 = re-aim the frozen frame with the current view direction
uniform vec3 uOffset;
uniform vec3 uPlayer;
uniform vec4 uState;  // x wave radius (blocks), y real scene mix, z fade to black, w unused
uniform float uMode;  // 0 = outward reveal, 1 = inward sweep
uniform float uMax;   // far edge of the scan; sky sits just past it
uniform vec2 uPixel;  // 1 / texture size

varying vec2 texCoord;

float hash(vec3 p) {
    return fract(sin(dot(p, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
}

vec3 unproject(vec2 uv, float depth) {
    vec4 p = mat4(uInverse0, uInverse1, uInverse2, uInverse3) * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

float camDistance(vec2 uv) {
    float d = texture2D(DepthSampler, uv).x;
    return d >= 0.99999 ? 1000.0 : length(unproject(uv, d));
}

void main() {
    vec2 uv = texCoord;
    float edge = 1.0;
    if (uReproject > 0.5) {
        // Direction this screen pixel looks along now, projected into the captured frame.
        vec4 r = mat4(uLook0, uLook1, uLook2, uLook3) * vec4(texCoord * 2.0 - 1.0, 0.0, 1.0);
        vec3 dir = r.xyz / r.w;
        vec4 c = mat4(uFrozen0, uFrozen1, uFrozen2, uFrozen3) * vec4(dir, 1.0);
        if (c.w <= 0.0001) {
            edge = 0.0;
            uv = vec2(0.5);
        } else {
            uv = c.xy / c.w * 0.5 + 0.5;
            vec2 m = min(uv, 1.0 - uv);
            edge = smoothstep(-0.02, 0.03, min(m.x, m.y));
            uv = clamp(uv, uPixel, 1.0 - uPixel);
        }
    }
    vec3 scene = texture2D(SceneSampler, uv).rgb;
    float depth = texture2D(DepthSampler, uv).x;
    vec3 p = unproject(uv, min(depth, 0.99999)) + uOffset;
    vec3 dx = dFdx(p);
    vec3 dy = dFdy(p);
    vec3 fw = fwidth(p);
    vec3 wire = vec3(0.0);
    float line = 0.0;
    float ring = uMax + 12.0;
    if (depth < 0.99999) {
        vec3 n = normalize(cross(dx, dy) + vec3(0.000001));
        if (dot(n, p - uOffset) > 0.0) n = -n;
        vec3 inside = p - n * 0.02;
        vec3 cell = floor(inside);
        ring = floor(length(cell + 0.5 - uPlayer));
        vec3 f = 0.5 - abs(fract(inside) - 0.5);
        vec3 w = fw * 1.4 + 0.003;
        vec3 e = 1.0 - smoothstep(vec3(0.0), w, f);
        vec3 an = abs(n);
        line = max(max(e.x * step(an.x, 0.6), e.y * step(an.y, 0.6)), e.z * step(an.z, 0.6));
        vec2 o = uPixel * 1.5;
        float rr = length(p - uOffset);
        float dr = max(max(abs(camDistance(uv + vec2(o.x, 0.0)) - rr), abs(camDistance(uv - vec2(o.x, 0.0)) - rr)),
                       max(abs(camDistance(uv + vec2(0.0, o.y)) - rr), abs(camDistance(uv - vec2(0.0, o.y)) - rr)));
        line = max(line, step(0.07 * min(rr, 80.0) + 0.3, dr));
        float t = clamp(ring / 40.0, 0.0, 1.0);
        vec3 tint = mix(vec3(0.62, 0.28, 0.92), vec3(0.14, 0.5, 1.0), t);
        float spark = step(0.99, hash(floor(p * 6.0)));
        vec3 fill = tint * (0.16 + 0.22 * hash(cell)) + scene * 0.1;
        wire = fill + mix(tint * 1.5, vec3(0.7, 0.95, 1.0), t) * line;
        wire += vec3(1.0, 0.5, 0.9) * spark * 0.7;
    }
    float band = 9.0;
    float wave = uState.x;
    float d = ring - wave;
    vec3 col;
    if (uMode > 0.5) {
        // Inward sweep: the front glows, everything nearer still shows the departure scene, and
        // passed cells fade to pure black within two bands (that is when their chunk is released).
        float passed = smoothstep(-band, band, d);
        float front = 1.0 - clamp(abs(d) / band, 0.0, 1.0);
        vec3 swept = wire * (0.05 + 1.7 * front);
        swept += vec3(1.0, 0.62, 0.12) * front * (0.45 + line);
        swept *= 1.0 - smoothstep(band, band * 2.0, d);
        col = mix(scene, swept, passed);
    } else {
        // Outward reveal, the sweep in reverse: black beyond the front, a glowing front leaving the
        // player's block, wireframe just behind it and the real scene further behind.
        float reached = 1.0 - smoothstep(-0.5, 0.5, d);
        float front = (1.0 - clamp(-d / band, 0.0, 1.0)) * reached;
        float settle = smoothstep(band, band * 5.0, -d);
        vec3 lit = wire * (0.6 + 1.1 * front) + vec3(1.0, 0.62, 0.12) * front * (0.45 + line);
        lit = mix(lit, scene, settle);
        col = mix(lit * reached, scene, uState.y);
    }
    col *= 1.0 - uState.z;
    col *= edge;
    gl_FragColor = vec4(col, 1.0);
}
