#version 120

varying vec2 uv;
uniform sampler2D scene, depthMap, volumes;
uniform vec4 inv0, inv1, inv2, inv3;
uniform vec4 lights[8];
uniform vec3 tint, origin;
uniform float radius, strength;
uniform int count;

void main() {
    float depth = texture2D(depthMap, uv).r;
    vec4 point = mat4(inv0, inv1, inv2, inv3) * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec3 p = point.xyz / max(point.w, 0.00001);
    vec3 normal = normalize(cross(dFdx(p), dFdy(p)));
    if (depth >= 1.0) discard;

    // Sample the air cell just outside the surface, even when the camera is far from world zero.
    vec3 cell = floor(p + origin + normal * 0.035);
    float illumination = 0.0;
    for (int i = 0; i < 8; ++i) {
        if (i >= count) break;
        vec3 ray = lights[i].xyz - p;
        float d2 = dot(ray, ray);
        if (d2 >= radius * radius) continue;
        vec3 index = cell - floor(lights[i].xyz + origin) + 10.0;
        // Each 20^3 volume occupies 20 rows of a 400 x 160 luminance atlas.
        vec2 at = vec2(index.x + index.z * 20.0, index.y + lights[i].w * 20.0);
        float open = texture2D(volumes, (at + 0.5) / vec2(400.0, 160.0)).r;
        float facing = max(0.0, dot(normal, ray) * inversesqrt(max(d2, 0.001)));
        float radial = 1.0 - smoothstep(0.0, radius, sqrt(d2));
        illumination = max(illumination, open * radial * (0.26 + 0.74 * sqrt(facing)));
    }
    if (illumination <= 0.0) discard;
    vec4 base = texture2D(scene, uv);
    float luma = dot(base.rgb, vec3(0.299, 0.587, 0.114));
    float detail = 0.14 + 0.66 * luma / (luma + 0.10);
    vec3 glow = tint * detail * illumination * strength;
    gl_FragColor = vec4(base.rgb + (1.0 - base.rgb) * glow, base.a);
}
