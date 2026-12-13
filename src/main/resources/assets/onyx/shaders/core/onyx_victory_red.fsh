#version 120

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform float uStrength;
uniform float uTime;
uniform float uUseDepth;
uniform vec3 uOffset;
uniform vec4 uInverse0;
uniform vec4 uInverse1;
uniform vec4 uInverse2;
uniform vec4 uInverse3;
varying vec2 uv;

float sweepCoverage() {
    if (uTime >= 0.88) return 1.0;
    if (uUseDepth < 0.5) {
        float front = uTime * (1.12 / 0.88);
        return 1.0 - smoothstep(front - 0.12, front, uv.y);
    }
    float depth = texture2D(DepthSampler, uv).r;
    vec4 point = mat4(uInverse0, uInverse1, uInverse2, uInverse3)
               * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec3 relative = point.xyz / point.w + uOffset;
    // The wave spreads across the floor and reaches higher surfaces progressively later.
    float arrival = 0.46 * (1.0 - exp(-length(relative.xz) / 38.0))
                  + 0.30 * (1.0 - exp(-max(relative.y, 0.0) / 16.0))
                  + 0.08 * (1.0 - exp(-max(-relative.y, 0.0) / 16.0));
    return smoothstep(arrival, arrival + 0.12, uTime);
}

void main() {
    vec4 source = texture2D(SceneSampler, uv);
    // Use all channels so blue and green surfaces keep their texture in the red light.
    float light = dot(source.rgb, vec3(0.30, 0.55, 0.15));
    float highlights = light * light;
    vec3 crimson = vec3(0.025 + 1.18 * light - 0.21 * highlights,
                        0.035 * light + 0.17 * highlights,
                        0.012 + 0.055 * light + 0.14 * highlights);
    gl_FragColor = vec4(mix(source.rgb, crimson, uStrength * sweepCoverage()), source.a);
}
