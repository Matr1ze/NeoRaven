#version 120
#include "onyx_rain_trace.glsl"

uniform float uWetness;
uniform int uRingCount;
uniform vec4 uRing[20];
uniform float uAmplitude[20];

// World-locked basins and finer patches. Periods match the camera origin wrap.
float basin(vec2 p) {
    return 0.42 * noise(p * 0.125, 128.0)
         + 0.30 * noise(p * 0.25, 256.0)
         + 0.21 * noise(p * 0.5, 512.0)
         + 0.07 * noise(p * 1.625, 1664.0);
}

float luminance(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

// Approximate recessed mortar by comparing the texel to its local surroundings.
float crevice(vec2 p) {
    vec2 dx = vec2(2.0 * uPixel.x, 0.0);
    vec2 dy = vec2(0.0, 2.0 * uPixel.y);
    vec3 around = texture2D(SceneSampler, p - dx).rgb + texture2D(SceneSampler, p + dx).rgb
                + texture2D(SceneSampler, p - dy).rgb + texture2D(SceneSampler, p + dy).rgb;
    float value = luminance(texture2D(SceneSampler, p).rgb);
    return clamp((luminance(around * 0.25) - value) * 2.8 + (0.42 - value) * 0.35, -0.45, 0.45);
}

vec2 impactWaves(vec3 offset) {
    vec2 waves = vec2(0.0);
    for (int i = 0; i < 20; i++) {
        if (i >= uRingCount) break;
        vec3 delta = offset - uRing[i].xyz;
        if (abs(delta.y) > 0.36 || dot(delta.xz, delta.xz) > 5.0) continue;
        float radius = length(delta.xz);
        float front = radius - uRing[i].w;
        float wake = front + 0.19;
        float wave = sin(front * 23.0) * exp(-front * front * 28.0)
                   + sin(wake * 23.0) * exp(-wake * wake * 36.0) * 0.48;
        waves += delta.xz / max(radius, 0.001) * wave * uAmplitude[i];
    }
    return waves * 0.044;
}

// Filter only confirmed SSR hits. Increase the footprint on shallow films and at distance.
vec3 glossy(vec2 p, float roughness) {
    vec2 r = uPixel * vec2(0.95, 1.35) * (1.0 + 4.0 * roughness);
    vec3 sharp = texture2D(SceneSampler, p).rgb;
    vec3 inner = texture2D(SceneSampler, p + vec2(r.x, 0.0)).rgb
               + texture2D(SceneSampler, p - vec2(r.x, 0.0)).rgb
               + texture2D(SceneSampler, p + vec2(0.0, r.y)).rgb
               + texture2D(SceneSampler, p - vec2(0.0, r.y)).rgb;
    vec3 outer = texture2D(SceneSampler, p + r).rgb + texture2D(SceneSampler, p - r).rgb
               + texture2D(SceneSampler, p + vec2(r.x, -r.y)).rgb
               + texture2D(SceneSampler, p + vec2(-r.x, r.y)).rgb;
    return mix(sharp, (4.0 * sharp + 2.0 * inner + outer) / 16.0, 0.35 + 0.65 * roughness);
}

void main() {
    gl_FragColor = vec4(0.0);
    // Half-resolution samples sit on depth texel boundaries at even window sizes.
    // Reconstruct at the same texel center that supplied the depth.
    vec2 coord = (floor(uv / uPixel + 0.001) + 0.5) * uPixel;
    float rawDepth = texture2D(DepthSampler, coord).r;
    if (rawDepth >= 0.999999) return;
    float depth = eyeDepth(rawDepth);
    vec3 position = viewPoint(coord, depth);
    float range = length(position);
    if (range > 47.0) return;
    vec3 worldOffset = vec3(dot(uWorldX, position), dot(uWorldY, position), dot(uWorldZ, position));
    vec3 column = worldOffset + uExposure.xyz;
    vec2 exposureUV = column.xz / uExposure.w;
    if (any(lessThan(exposureUV, vec2(0.0))) || any(greaterThanEqual(exposureUV, vec2(1.0)))) return;
    vec2 center = floor(column.xz) + 0.5;
    float exposure = exposedAt(center, column.y);
    if (exposure <= 0.0) return;
    vec3 worldUp = normalize(uWorldY);
    float slope = smoothstep(0.92, 0.99, dot(worldUp, groundNormal(coord, position, depth)));
    if (slope <= 0.0) return;
    float mask = slope * exposure * exposureFade(column, center)
               * (1.0 - smoothstep(36.0, 47.0, range));
    if (mask < 0.001) return;
    bool water = texture2D(ExposureSampler, center / uExposure.w).a < 0.75;
    vec2 p = mod(uNoiseOrigin + worldOffset.xz, 1024.0);
    float shape = basin(p);
    float level = shape + crevice(coord) * 0.16 * (1.0 - smoothstep(14.0, 32.0, range));
    float threshold = mix(0.76, 0.48, uWetness);
    float puddle = water ? 1.0 : smoothstep(threshold - 0.09, threshold + 0.085, level) * uWetness;
    float damp = max(puddle, uWetness * 0.72);
    float rim = smoothstep(0.01, 0.16, puddle) * (1.0 - smoothstep(0.16, 0.45, puddle));
    vec3 incident = normalize(position);
    float facing = clamp(dot(-incident, worldUp), 0.0, 1.0);
    float viewFade = 1.0 - smoothstep(0.72, 0.99, facing);
    float darken = water ? 0.0 : (0.13 * damp + 0.09 * rim + 0.055 * puddle) * (1.0 - 0.32 * facing * facing);
    vec2 wave = vec2(0.0);
    if (puddle > 0.04 && range < 40.0) {
        float proximity = 1.0 - smoothstep(12.0, 40.0, range);
        vec2 rainRipples = ripple(p) + ripple(p.yx * 2.0 + 19.7).yx * 0.58;
        wave = (rainRipples * (1.4 * uRain.x) + impactWaves(worldOffset)) * proximity;
        if (rim > 0.01) {
            vec2 gradient = vec2(basin(p + vec2(0.08, 0.0)), basin(p + vec2(0.0, 0.08))) - shape;
            wave += gradient * (0.3 * rim);
        }
        if (water) {
            float phase = uRain.y * 6.2831853;
            wave += 0.007 * sin(p * 3.14159265 + phase * vec2(13.0, -19.0));
        }
    }
    vec3 n = normalize(worldUp + uWorldX * wave.x + uWorldZ * wave.y);
    float grazing = 1.0 - clamp(dot(-incident, n), 0.0, 1.0);
    float fresnel = mix(0.22, 0.96, pow(grazing, 3.2));
    float sheen = mix(0.02, 0.24, pow(grazing, 4.2)) * damp;
    float gloss = smoothstep(0.06, 0.65, puddle);
    float amount = mix(sheen, fresnel, gloss) * 0.86 * mix(0.42, 1.0, viewFade);
    vec3 reflected = uSky * 1.08;
    if (gloss > 0.0 && viewFade > 0.0) {
        vec3 hit = traceReflection(position + worldUp * 0.055, reflect(incident, n), worldUp);
        if (hit.z > 0.0) {
            float sharpness = smoothstep(0.18, 0.8, puddle) * (1.0 - smoothstep(14.0, 47.0, range));
            reflected = mix(reflected, glossy(hit.xy, 1.0 - sharpness), hit.z * viewFade * gloss);
        }
    }
    float glint = min(0.10, length(wave) * 2.5) * puddle;
    float fade = mask * (water ? smoothstep(0.0, 0.25, uWetness) : 1.0);
    gl_FragColor = vec4(reflected * amount + vec3(glint), amount + (1.0 - amount) * darken) * fade;
}
