#version 120
uniform float uTime;
varying vec3 direction;
varying float coverage;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(.1031, .11369, .13787));
    q += dot(q, q.yzx + 19.19);
    return fract((q.x + q.y) * q.z);
}

float noise2D(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x),
               mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

float clouds(vec2 p) {
    mat2 turn = mat2(1.68, 1.22, -1.22, 1.68);
    float n = .54 * noise2D(p);
    p = turn * p;
    n += .26 * noise2D(p);
    p = turn * p;
    return n + .14 * noise2D(p) + .06 * noise2D(turn * p);
}

void main() {
    vec3 ray = normalize(direction);
    // Stereographic coordinates keep the wisps continuous across the azimuth seam.
    vec2 p = ray.xz / (1.0 + max(-.5, ray.y));
    vec2 drift = vec2(.08, -.06) * uTime;
    float haze = clouds(p * 3.8 + drift);
    float silk = clouds(p * (8.0 + 2.0 * haze) + haze * 2.6 - drift);
    float height = max(0.0, ray.y);
    float wave = .5 + .5 * cos(12.0 * height - 4.7 * uTime + 4.0 * haze);
    float pulse = pow(wave, 6.0);
    float veins = smoothstep(.46, .82, silk + .28 * (haze - .5));
    float heat = .09 + .48 * haze + veins * (.42 + .58 * pulse)
               + .24 * pulse + .21 * (1.0 - height);
    vec3 shade = mix(vec3(.065, .013, .012), vec3(.295, .086, .018), heat * heat);
    shade += vec3(.59, .41, .095) * smoothstep(.92, 1.65, heat);
    shade += vec3(.82, .53, .08) * (1.0 - coverage) * (.55 + silk);
    gl_FragColor = vec4(shade, coverage);
}
