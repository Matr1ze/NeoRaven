#version 120

// Block-wireframe teleport transition. The depth buffer is turned back into world positions
// relative to the player's anchor block, so every surface splits into one-block cells.
// uMode 1 sweeps a glowing ring inward over a frozen frame until the screen is black;
// uMode 0 reveals the new world outward as wireframe and blends back into the real picture.

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform vec4 uInverse0;
uniform vec4 uInverse1;
uniform vec4 uInverse2;
uniform vec4 uInverse3;
uniform vec3 uOffset; // camera position minus anchor block: keeps grid cells on whole numbers
uniform vec3 uPlayer; // player feet minus anchor block
uniform vec4 uState;  // x wave radius (blocks), y real scene mix (expand), z fade to black, w unused
uniform float uMode;  // 0 = outward reveal, 1 = inward sweep
uniform float uMax;   // maximum reveal radius, keeps sky just past the far edge
uniform vec2 uPixel;  // 1 / framebuffer size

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
    vec3 scene = texture2D(SceneSampler, uv).rgb;
    float depth = texture2D(DepthSampler, uv).x;
    vec3 p = unproject(uv, min(depth, 0.99999)) + uOffset;
    // Derivatives stay outside the branch below so they are defined on every pixel.
    vec3 dx = dFdx(p);
    vec3 dy = dFdy(p);
    vec3 fw = fwidth(p);
    vec3 wire = vec3(0.0);
    float line = 0.0;
    // Sky sits one band past the far edge, so it sweeps first and the terrain follows.
    float ring = uMax + 12.0;
    if (depth < 0.99999) {
        vec3 n = normalize(cross(dx, dy) + vec3(0.000001));
        if (dot(n, p - uOffset) > 0.0) n = -n;
        vec3 inside = p - n * 0.02;
        vec3 cell = floor(inside);
        ring = floor(length(cell + 0.5 - uPlayer));
        // Grid lines sit on the cell borders of the two axes that lie in the face plane.
        vec3 f = 0.5 - abs(fract(inside) - 0.5);
        vec3 w = fw * 1.4 + 0.003;
        vec3 e = 1.0 - smoothstep(vec3(0.0), w, f);
        vec3 an = abs(n);
        line = max(max(e.x * step(an.x, 0.6), e.y * step(an.y, 0.6)), e.z * step(an.z, 0.6));
        // Silhouettes: depth jumps outline blocks and entities alike.
        vec2 o = uPixel * 1.5;
        float r = length(p - uOffset);
        float dr = max(max(abs(camDistance(uv + vec2(o.x, 0.0)) - r), abs(camDistance(uv - vec2(o.x, 0.0)) - r)),
                       max(abs(camDistance(uv + vec2(0.0, o.y)) - r), abs(camDistance(uv - vec2(0.0, o.y)) - r)));
        line = max(line, step(0.07 * min(r, 80.0) + 0.3, dr));
        float t = clamp(ring / 40.0, 0.0, 1.0);
        vec3 tint = mix(vec3(0.62, 0.28, 0.92), vec3(0.14, 0.5, 1.0), t);
        float spark = step(0.99, hash(floor(p * 6.0)));
        vec3 fill = tint * (0.16 + 0.22 * hash(cell)) + scene * 0.1;
        wire = fill + mix(tint * 1.5, vec3(0.7, 0.95, 1.0), t) * line;
        wire += vec3(1.0, 0.5, 0.9) * spark * 0.7;
    }
    vec3 col;
    if (uMode > 0.5) {
        // Inward sweep over the live departure scene: the wave starts beyond the farthest
        // visible terrain and runs to the player. A ring counts as passed once the front has
        // moved inside it; unpassed pixels keep the real scene, the band itself glows orange.
        float wave = uState.x;
        float band = 9.0;
        float d = ring - wave;
        float passed = smoothstep(-band, band, d);
        float front = 1.0 - clamp(abs(d) / band, 0.0, 1.0);
        vec3 swept = wire * (0.05 + 1.7 * front);
        swept += vec3(1.0, 0.62, 0.12) * front * (0.45 + line);
        col = mix(scene, swept, passed);
    } else {
        // Outward reveal: wireframe inside the expanding radius, black beyond it, then the
        // real scene blends in from the centre outwards.
        float lit = step(ring, uState.x);
        col = mix(wire * lit, scene, uState.y);
    }
    col *= 1.0 - uState.z;
    gl_FragColor = vec4(col, 1.0);
}
