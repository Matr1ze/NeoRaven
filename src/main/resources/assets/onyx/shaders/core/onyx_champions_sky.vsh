#version 120
varying vec3 direction;
varying float coverage;

void main() {
    gl_Position = ftransform();
    direction = gl_Vertex.xyz;
    coverage = gl_Color.a;
}
