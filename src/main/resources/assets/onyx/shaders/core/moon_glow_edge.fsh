#version 120
varying vec2 texCoord;
uniform sampler2D source;
uniform float radius;

void main() {
    vec4 seed = texture2D(source, texCoord);
    float d = length(floor(seed.rg * 255.0 + 0.5) - 128.0);
    float a = 0.0;
    if (seed.a > 0.0 && d > 0.0 && d < radius + 1.0) {
        // Invert the cubic x(t) with control points .25 and .6.
        float x = min(d / radius, 1.0);
        float t = x;
        for (int i = 0; i < 3; ++i) {
            t -= (t * (0.75 + t * (0.30 - 0.05 * t)) - x) / (0.75 + t * (0.60 - 0.15 * t));
        }
        a = (1.0 - 0.7 * t * t * t) * min(1.0, radius + 1.0 - d);
    }
    gl_FragColor = vec4(a);
}
