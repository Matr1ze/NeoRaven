#version 120

#include "onyx_rain_trace.glsl"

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
    float wetness = slope * exposure * exposureFade(column, center) * smoothstep(0.01, 1.0, uRain.x)
        * (1.0 - smoothstep(36.0, 47.0, range));
    if (wetness <= 0.0) return;

    vec2 worldXZ = mod(uNoiseOrigin + worldOffset.xz, 1024.0);
    float shape = noise(worldXZ * 0.25, 256.0) * 0.72 + noise(worldXZ, 1024.0) * 0.28;
    float puddle = smoothstep(0.30, 0.66, shape + (uRain.x - 1.0) * 0.15);

    vec3 incident = normalize(position);
    float facing = clamp(dot(-incident, worldUp), 0.0, 1.0);
    float fresnel = 0.06 + 0.94 * pow(1.0 - facing, 4.0);
    // Looking straight down leaves few reflected objects on screen. Fade their
    // contribution into a weaker sky reflection while keeping the surface damp.
    float viewFade = 1.0 - smoothstep(0.70, 0.98, facing);
    float skyAmount = (0.014 + puddle * (0.055 + fresnel * 0.24)) * mix(0.18, 1.0, viewFade);
    float hitAmount = puddle * (0.34 + fresnel * 0.50);
    vec3 sky = uSky * (0.87 * skyAmount);
    vec3 reflected = vec3(0.0);
    float hitWeight = 0.0;
    if (hitAmount > 0.0 && viewFade > 0.0) {
        vec2 wave = ripple(worldXZ);
        vec3 waterNormal = normalize(worldUp + uWorldX * wave.x + uWorldZ * wave.y);
        vec3 hit = traceReflection(position + worldUp * 0.055, reflect(incident, waterNormal), worldUp);
        hitWeight = hit.z * viewFade;
        if (hitWeight > 0.0) {
            vec2 softness = uPixel * vec2(1.35, 0.85);
            reflected = texture2D(SceneSampler, hit.xy).rgb * 0.66
                + (texture2D(SceneSampler, hit.xy - softness).rgb
                + texture2D(SceneSampler, hit.xy + softness).rgb) * 0.17;
        }
    }
    float amount = mix(skyAmount, hitAmount, hitWeight) * wetness;
    float darken = wetness * (0.055 + puddle * 0.15);
    vec3 color = mix(sky, reflected * hitAmount, hitWeight) * wetness;
    gl_FragColor = vec4(color, 1.0 - (1.0 - amount) * (1.0 - darken));
}
