#version 120
varying vec2 texCoord;
uniform sampler2D source;
uniform vec2 pixel;
uniform float stride;
uniform int first;

// Relative offsets fit exactly in two normalized bytes for radii up to 100.
void main() {
    vec2 best = vec2(0.0);
    float shortest = 65536.0;
    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 delta = vec2(float(x), float(y)) * stride;
            vec2 uv = texCoord + delta * pixel;
            if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) continue;
            vec4 sampleValue = texture2D(source, uv);
            if (sampleValue.a < 0.01) continue;
            if (first == 0) delta += floor(sampleValue.rg * 255.0 + 0.5) - 128.0;
            float dist = dot(delta, delta);
            if (dist < shortest) {
                best = delta;
                shortest = dist;
            }
        }
    }
    gl_FragColor = vec4((best + 128.0) / 255.0, 0.0, shortest < 65536.0 ? 1.0 : 0.0);
}
