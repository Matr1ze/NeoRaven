#version 120

// Dreamy haze: strong radial chromatic dispersion, highlight overexposure, a white veil that
// thickens with distance, and an eye-adaptation flash when stepping from dark into daylight.

uniform sampler2D SceneSampler;
uniform sampler2D BlurSampler;
uniform sampler2D DepthSampler;

uniform vec4 uParams; // x intensity, y dispersion, z overexposure, w softness
uniform vec4 uAdapt;  // x terrain adaptive (0/1), y openness 0..1, z haze range in blocks, w exit flash 0..1
uniform vec4 uExtra;  // x exit flash strength
uniform vec2 uProj;   // projection [2][2] and [3][2], used to linearise depth

varying vec2 texCoord;

float viewDistance(vec2 uv) {
    float d = texture2D(DepthSampler, uv).x;
    if (d >= 0.99999) return 100000.0;
    return uProj.y / (2.0 * d - 1.0 + uProj.x);
}

void main() {
    vec2 q = texCoord * 2.0 - 1.0;
    float edge = dot(q, q);

    float flash = clamp(uAdapt.w * uExtra.x, 0.0, 1.0);
    float adapt = mix(1.0, 0.45 + 0.75 * uAdapt.y, uAdapt.x);
    float strength = clamp(uParams.x * adapt, 0.0, 1.5);
    float amount = clamp(strength + flash, 0.0, 1.5);

    float range = max(uAdapt.z, 1.0);
    float haze = smoothstep(0.03 * range, 0.6 * range, viewDistance(texCoord));
    float veil = clamp(strength * (0.35 + 0.65 * haze) + flash * 0.7, 0.0, 1.0);

    // Chromatic dispersion: red and blue split apart, more toward the edges and in the distance.
    vec2 shift = q * (0.004 + 0.02 * edge) * uParams.y * amount * (0.6 + 0.8 * haze);
    vec3 sharp = vec3(texture2D(SceneSampler, texCoord + shift).r,
                      texture2D(SceneSampler, texCoord).g,
                      texture2D(SceneSampler, texCoord - shift).b);
    vec3 blur = vec3(texture2D(BlurSampler, texCoord + shift * 1.8).r,
                     texture2D(BlurSampler, texCoord).g,
                     texture2D(BlurSampler, texCoord - shift * 1.8).b);

    // Soft focus.
    vec3 color = mix(sharp, blur, clamp(veil * uParams.w * 1.15, 0.0, 1.0));

    // Bloom: bright areas bleed outward, much stronger during the exit flash.
    float luma = dot(blur, vec3(0.299, 0.587, 0.114));
    float glow = smoothstep(0.25, 0.85, luma);
    color += blur * glow * uParams.z * amount * (0.8 + 1.2 * haze + 1.5 * flash);

    // Washed-out look: lower saturation inside the veil.
    float grey = dot(color, vec3(0.299, 0.587, 0.114));
    color = mix(vec3(grey), color, 1.0 - 0.3 * veil);

    // Overexposure: gain, then lift toward white (far terrain and the exit flash), then a soft shoulder.
    color *= 1.0 + uParams.z * (0.5 * strength + 1.6 * flash);
    float lift = clamp(uParams.z * (0.55 * strength * haze + 0.75 * flash), 0.0, 0.95);
    color = mix(color, vec3(1.0), lift);
    vec3 toned = (1.0 - exp(-color * 1.35)) / (1.0 - exp(-1.35));
    color = mix(color, toned, clamp(uParams.z * amount, 0.0, 1.0));

    gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
