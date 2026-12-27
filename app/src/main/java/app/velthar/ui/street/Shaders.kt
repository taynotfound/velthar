package app.velthar.ui.street

/** GLSL ES 3.00. Materials are drawn here from numbers alone (see [Mat]). */
object Shaders {
    const val LAMPS = 10

    private const val VERTEX_IN = """#version 300 es
precision highp float;
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNor; layout(location=2) in vec3 aCol; layout(location=3) in vec2 aUv; layout(location=4) in float aMat;
uniform mat4 uModel; uniform float uTime;
uniform vec4 uAnim;   // stride phase, how much of a stride, 1 for a living thing, 1 with other hair than their own, below 0 an animal
vec3 turnX(vec3 p, float y, float a) { p.y -= y; float c = cos(a), s = sin(a); p = vec3(p.x, c * p.y - s * p.z, s * p.y + c * p.z); p.y += y; return p; }
vec3 pose(vec3 p, inout vec3 n) {
  if (uAnim.z > 0.5) {
    float part = aUv.x; bool pet = uAnim.w < -0.5;
    float own = uTime + uAnim.x * 7.0, calm = 1.0 - clamp(uAnim.y * 2.0, 0.0, 1.0);
    if (part > 19.5 && uAnim.w > 0.5) return vec3(0.0, -50.0, 0.0);
    if (part > 8.5 && part < 9.5) {                                // a cloak blows back and sways
      float low = clamp(1.4 - p.y, 0.0, 1.2); p.z -= low * low * uAnim.y * 0.32; p.x += sin(own * 1.3 + p.y * 3.0) * 0.018 * low; p.z += sin(own * 1.7 + p.x * 5.0) * 0.014 * low;
    } else if (part > 4.5 && (part < 6.5 || part > 10.5)) {        // the head, and what is worn on it
      if (part > 5.5 && part < 6.5) { float k = fract(own / 3.7); float shut = smoothstep(0.0, 0.018, k) - smoothstep(0.022, 0.045, k); p.y = mix(p.y, aUv.y, shut * 0.92); }
      float hang = smoothstep(1.28, 1.46, p.y);                    // long hair stays on the shoulders
      float t = (sin(own * 0.43) + sin(own * 0.29 + 1.7)) * 0.2 * calm * hang; float c = cos(t), s = sin(t);
      p.xz = vec2(c * p.x + s * p.z, c * p.z - s * p.x); n.xz = vec2(c * n.x + s * n.z, c * n.z - s * n.x);
      p = turnX(p, 1.47, sin(own * 0.61) * 0.05 * calm * hang);
    } else if (part > 0.5) {
      float less = part > 6.5 ? 0.4 : 1.0; if (part > 6.5) part -= 6.0;
      float side = (part < 1.5 || part > 3.5) ? 1.0 : -1.0; float s = sin(uAnim.x) * side, c = cos(uAnim.x) * side;
      if (pet) { p = turnX(p, 0.45, s * uAnim.y * 0.7); }
      else if (part < 2.5) {
        float knee = uAnim.y * less * (0.12 + 1.05 * max(0.0, -c)) * smoothstep(0.54, 0.44, p.y); p = turnX(p, 0.49, knee); n = turnX(n, 0.0, knee);
        float hip = s * uAnim.y * 0.72 * less; p = turnX(p, 0.9, hip); n = turnX(n, 0.0, hip);
      } else {
        float bend = -(0.16 + 0.95 * uAnim.y + 0.05 * sin(own * 0.9 + side)) * smoothstep(1.17, 1.06, p.y); p = turnX(p, 1.12, bend); n = turnX(n, 0.0, bend);
        float a = s * uAnim.y * 0.75 + sin(own * 0.8 + side) * 0.03; p = turnX(p, 1.385, a); n = turnX(n, 0.0, a);
      }
    }
    p.y += abs(cos(uAnim.x)) * 0.035 * uAnim.y + sin(uTime * 1.7 + uAnim.x) * 0.006 * p.y;
    p.z += uAnim.y * 0.07 * p.y;                                   // leans into the walk
  } else if (aMat > 8.5 && aMat < 9.5) {
    p.x += sin(uTime * 1.1 + p.x * 0.4 + p.z * 0.3) * 0.012 * p.y; p.z += cos(uTime * 0.9 + p.x * 0.5) * 0.01 * p.y;   // the wind
  }
  return p;
}
"""

    const val SHADOW_V = VERTEX_IN + """
uniform mat4 uLightVP;
void main() { vec3 n = aNor; gl_Position = uLightVP * uModel * vec4(pose(aPos, n), 1.0); }
"""
    const val SHADOW_F = """#version 300 es
precision mediump float;
void main() {}
"""

    const val TOWN_V = VERTEX_IN + """
uniform mat4 uVP, uLightVP; uniform vec3 uCloth, uHair, uSkin;
out vec3 vPos, vNor, vCol; out vec2 vUv; out vec4 vLight; flat out float vMat;
void main() {
  vec3 n = aNor; vec4 w = uModel * vec4(pose(aPos, n), 1.0);
  vPos = w.xyz; vNor = normalize(mat3(uModel) * n); vCol = aCol; vUv = aUv; vMat = aMat;
  if (aMat > 19.5) { vCol = aMat < 20.5 ? uCloth : aMat < 21.5 ? uHair : aMat < 22.5 ? uSkin : uAnim.w < -0.5 ? uCloth * 0.7 : mix(uCloth, uCloth.zxy, 0.8) * 0.62; vCol *= aCol / vec3(0.922, 0.867, 0.753); vMat = 0.0; }   // hair and skin may be shaded; a cloak in another colour than the coat
  vLight = uLightVP * vec4(vPos + vNor * 0.06, 1.0);
  gl_Position = uVP * w;
}
"""

    private const val NOISE = """
float hash(vec2 p) { p = fract(p * vec2(123.34, 345.45)); p += dot(p, p + 34.345); return fract(p.x * p.y); }
float noise(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f); return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y); }
float fbm(vec2 p) { return noise(p) * 0.5 + noise(p * 2.1 + 7.0) * 0.27 + noise(p * 4.3 + 3.0) * 0.15 + noise(p * 8.7) * 0.08; }
"""
    private const val SKY_FN = """
uniform vec3 uZenith, uHorizon, uSunDir, uSunCol; uniform float uNight;
vec3 heaven(vec3 d) {
  float h = clamp(d.y, 0.0, 1.0);
  vec3 c = mix(uHorizon, uZenith, pow(h, 0.55));
  float s = max(dot(d, uSunDir), 0.0);
  c += uSunCol * (pow(s, 12.0) * 0.10 + pow(s, 90.0) * 0.22);
  return c;
}
vec3 tone(vec3 c) { c *= 0.86; c = (c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14); c = mix(vec3(dot(c, vec3(0.3, 0.59, 0.11))), c, 1.1); return pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2)); }
"""

    const val TOWN_F = """#version 300 es
precision highp float; precision highp sampler2DShadow;
in vec3 vPos, vNor, vCol; in vec2 vUv; in vec4 vLight; flat in float vMat;
uniform vec3 uEye, uAmbient, uBounce; uniform float uTime, uFog;
uniform sampler2DShadow uShadow;
uniform vec4 uLampPos[10]; uniform vec3 uLampCol[10];
out vec4 frag;
""" + NOISE + SKY_FN + """
float cells(vec2 p) { vec2 i = floor(p), f = fract(p); float a = 9.0, b = 9.0; for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) { vec2 g = vec2(x, y); vec2 r = g + 0.5 + 0.36 * (vec2(hash(i + g), hash(i + g + 17.0)) - 0.5) * 2.0 - f; float d = dot(r, r); if (d < a) { b = a; a = d; } else if (d < b) b = d; } return sqrt(b) - sqrt(a); }
float shadow(float ndl) {
  vec3 p = vLight.xyz / vLight.w * 0.5 + 0.5; if (p.x < 0.01 || p.y < 0.01 || p.x > 0.99 || p.y > 0.99 || p.z > 1.0) return 1.0;
  float s = 0.0; float px = 1.0 / 2048.0; float bias = 0.0007 + 0.0016 * (1.0 - ndl);
  for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) s += texture(uShadow, vec3(p.xy + vec2(x, y) * px * 1.3, p.z - bias));
  s /= 9.0; float edge = max(abs(p.x - 0.5), abs(p.y - 0.5)) * 2.0; return mix(s, 1.0, smoothstep(0.86, 0.98, edge));
}
void main() {
  vec3 n = normalize(vNor); vec3 toEye = uEye - vPos; float dist = length(toEye); vec3 v = toEye / dist;
  if (dot(n, v) < 0.0 && vMat > 8.5 && vMat < 9.5) n = -n;
  vec3 c = pow(vCol, vec3(2.2)); vec3 glow = vec3(0.0); float shine = 0.0; float ground = 1.0; int m = int(vMat + 0.5);
  float near = 1.0 - smoothstep(28.0, 70.0, dist);                // patterns fade before they start to flicker
  if (m == 1) {                                                    // roof tiles, row over row
    float row = floor(vUv.y / 0.34); vec2 g = vec2(vUv.x / 0.3 + mod(row, 2.0) * 0.5, vUv.y / 0.34); vec2 f = fract(g);
    float k = 0.82 + 0.3 * hash(floor(g)); k *= mix(1.0, smoothstep(0.0, 0.22, f.y) * (0.8 + 0.2 * smoothstep(0.0, 0.1, min(f.x, 1.0 - f.x))), 0.75); c *= mix(0.88, k, near);
    c = mix(c, vec3(0.10, 0.15, 0.05), smoothstep(0.62, 0.8, fbm(vPos.xz * 0.6)) * 0.35);
  } else if (m == 2) { c *= 0.86 + 0.24 * fbm(vUv * 1.7); c *= mix(1.0, 0.94 + 0.12 * noise(vUv * 19.0), near); ground = 0.0; }
  else if (m == 3) {                                               // blocks of stone in mortar
    float row = floor(vUv.y / 0.42); vec2 g = vec2(vUv.x / 0.78 + mod(row, 2.0) * 0.5, vUv.y / 0.42); vec2 f = fract(g); vec2 e = min(f, 1.0 - f) * vec2(0.78, 0.42);
    float k = 0.78 + 0.36 * hash(floor(g)); k *= mix(0.62, 1.0, smoothstep(0.012, 0.05, min(e.x, e.y))); k *= 0.92 + 0.16 * noise(vUv * 9.0); c *= mix(0.92, k, near); ground = 0.0;
  } else if (m == 4) { float q = vUv.x / 0.24; float f = fract(q); float k = 0.78 + 0.3 * hash(vec2(floor(q), 3.0)); k *= mix(0.5, 1.0, smoothstep(0.0, 0.08, min(f, 1.0 - f))); k *= 0.88 + 0.24 * noise(vec2(q * 7.0, vUv.y * 1.6)); c *= mix(0.9, k, near); ground = 0.0; }
  else if (m == 5) { float a = fbm(vPos.xz * 0.11), b = noise(vPos.xz * 2.7), d = noise(vPos.xz * vec2(13.0, 11.0)); c *= 0.66 + 0.5 * a + mix(0.1, 0.2 * b + 0.24 * d * near, near); c = mix(c, c * vec3(1.35, 1.15, 0.6), smoothstep(0.5, 0.75, a) * 0.5); }
  else if (m == 6) { float w = cells(vPos.xz * 3.7); float k = 0.62 + 0.5 * smoothstep(0.03, 0.2, w); k *= 0.86 + 0.28 * noise(floor(vPos.xz * 3.7) * 1.7); c *= mix(0.96, k, near) * (0.84 + 0.3 * fbm(vPos.xz * 0.35)); shine = 0.06; }
  else if (m == 7 || m == 8) {                                      // a window: bars, and light behind it when someone is in
    vec2 f = fract(vUv * vec2(2.0, 3.0)); float bar = step(min(min(f.x, 1.0 - f.x) * 0.5, min(f.y, 1.0 - f.y) * 0.34), 0.035);
    vec3 r = heaven(reflect(-v, n)); vec3 glass = mix(vec3(0.03, 0.05, 0.07), r, 0.35 + 0.5 * pow(1.0 - max(dot(n, v), 0.0), 3.0));
    if (m == 7) { float warm = 0.62 + 0.38 * noise(vUv * vec2(2.5, 2.0) + floor(vPos.xz)); glow = c * c * warm * 1.25 * smoothstep(0.12, 0.7, uNight) * (1.0 - bar); }
    c = mix(glass, vec3(0.10, 0.07, 0.045), bar); shine = (1.0 - bar) * 0.5;
  } else if (m == 9) { c *= 0.8 + 0.4 * noise(vPos.xz * 1.6 + vPos.y * 1.9); glow = c * uSunCol * pow(max(dot(-v, uSunDir), 0.0), 3.0) * 0.18; }
  else if (m == 10) {                                              // water: ripples, sky, a path of light
    vec2 q = vPos.xz; float t = uTime; vec2 g = vec2(noise(q * 1.3 + vec2(t * 0.35, t * 0.2)) - noise(q * 1.3 + vec2(-t * 0.25, t * 0.3) + 5.0), noise(q * 2.1 + vec2(t * 0.3, -t * 0.4)) - noise(q * 2.1 - vec2(t * 0.2, t * 0.1) + 9.0));
    n = normalize(vec3(g.x * 0.22, 1.0, g.y * 0.22)); float f = 0.12 + 0.88 * pow(1.0 - max(dot(n, v), 0.0), 4.0); c = mix(c * 0.7, heaven(reflect(-v, n)), clamp(f, 0.0, 1.0)); shine = 1.4;
  } else if (m == 11) { glow = c * (0.25 + 1.5 * uNight); }
  else if (m == 12) { c *= 0.72 + 0.5 * fbm(vPos.xz * 0.35 + vPos.y * 0.5); c = mix(c, vec3(0.75, 0.8, 0.88), smoothstep(24.0, 36.0, vPos.y + 8.0 * fbm(vPos.xz * 0.08)) * step(0.3, n.y)); }
  else if (m == 13) { float k = 0.74 + 0.4 * noise(vec2(vUv.x * 16.0, vUv.y * 2.2)); k *= 0.82 + 0.18 * smoothstep(0.0, 0.3, fract(vUv.y / 0.7)); c *= mix(0.92, k, near); }
  float ndl = max(dot(n, uSunDir), 0.0); float sh = ndl > 0.0 ? shadow(ndl) : 0.0;
  vec3 light = uSunCol * ndl * sh + mix(uBounce, uAmbient, n.y * 0.5 + 0.5);
  if (ground < 0.5 && n.y < 0.5) light *= mix(0.62, 1.0, smoothstep(0.0, 1.3, vPos.y));   // darker where a wall meets the ground
  for (int i = 0; i < 10; i++) { vec3 l = uLampPos[i].xyz - vPos; float d2 = dot(l, l); float r = uLampPos[i].w; if (d2 < r * r) { float k = 1.0 - d2 / (r * r); light += uLampCol[i] * k * k / (1.0 + d2 * 0.09) * (0.35 + 0.65 * max(dot(n, l * inversesqrt(d2)), 0.0)); } }
  vec3 col = c * light + glow;
  col += uSunCol * shine * pow(max(dot(n, normalize(uSunDir + v)), 0.0), 80.0) * sh;
  float fog = 1.0 - exp(-pow(dist * uFog, 1.6)); vec3 dir = -v; dir.y = max(dir.y, 0.02); col = mix(col, heaven(normalize(dir)), fog * 0.92);
  frag = vec4(tone(col), 1.0);
}
"""

    const val SKY_V = """#version 300 es
precision highp float;
uniform vec4 uRight, uUp, uFront;   // the camera's axes; w of the first two: how far it sees to the side and up
out vec3 vDir;
void main() { vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2)) * 2.0 - 1.0; vDir = uFront.xyz + uRight.xyz * p.x * uRight.w + uUp.xyz * p.y * uUp.w; gl_Position = vec4(p, 1.0, 1.0); }
"""
    const val SKY_F = """#version 300 es
precision highp float;
in vec3 vDir; uniform float uTime; out vec4 frag;
""" + NOISE + SKY_FN + """
void main() {
  vec3 d = normalize(vDir); vec3 c = heaven(d); float s = dot(d, uSunDir);
  if (uNight > 0.3 && d.y > 0.0) { vec2 g = d.xz / (d.y + 0.35) * 46.0; vec2 i = floor(g); float h = hash(i); vec2 o = fract(g) - 0.5 - (vec2(hash(i + 3.0), hash(i + 9.0)) - 0.5) * 0.7; c += step(0.93, h) * smoothstep(0.09, 0.0, length(o)) * (0.5 + 0.5 * sin(uTime * 2.0 + h * 90.0)) * smoothstep(0.3, 0.9, uNight) * smoothstep(0.0, 0.25, d.y); }
  if (uNight < 0.6) c += uSunCol * smoothstep(0.9990, 0.9996, s) * 3.0;
  else { float r = smoothstep(0.9985, 0.9988, s); c = mix(c, vec3(0.9, 0.93, 0.98) * (0.72 + 0.3 * noise(d.xy * 90.0)), r); }
  if (d.y > 0.01) { vec2 q = d.xz / (d.y + 0.14) * 1.15 + uTime * 0.006; float k = smoothstep(0.52, 0.78, fbm(q)) * smoothstep(0.01, 0.2, d.y); float lit = smoothstep(0.3, 0.8, fbm(q + uSunDir.xz * 0.16)); vec3 cl = mix(uHorizon * 0.9 + uSunCol * 0.24, uHorizon * 0.62 + uZenith * 0.2, lit); c = mix(c, cl, k * 0.85); }
  frag = vec4(tone(c), 1.0);
}
"""

    /** Lantern halos, chimney smoke, flames, fireflies: small squares that always face you. */
    const val SPRITE_V = """#version 300 es
precision highp float;
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNor; layout(location=2) in vec3 aCol; layout(location=3) in vec2 aUv; layout(location=4) in float aMat;
uniform mat4 uVP; uniform vec4 uRight, uUp; uniform float uTime, uNight;
out vec2 vUv; out vec4 vCol; flat out float vKind;
void main() {
  float seed = aNor.x, size = aNor.y; vec3 p = aPos; float a = 1.0;
  if (aMat < 0.5) a = 0.5 * smoothstep(0.15, 0.8, uNight) * (0.94 + 0.06 * sin(uTime * 9.0 + seed * 40.0));
  else if (aMat < 1.5) { float q = fract(uTime * 0.09 + seed); p += vec3(sin(q * 5.0 + seed * 9.0) * 0.4 + q * 1.6, q * 6.0, q * 0.5); size *= 0.35 + q * 1.5; a = 0.34 * smoothstep(0.0, 0.12, q) * (1.0 - q); }
  else if (aMat < 2.5) { size *= 0.85 + 0.25 * sin(uTime * 11.0 + seed * 30.0); p.x += sin(uTime * 7.0 + seed * 20.0) * 0.04; }
  else { p += vec3(sin(uTime * 0.5 + seed * 40.0) * 1.8, sin(uTime * 0.8 + seed * 70.0) * 0.6, cos(uTime * 0.4 + seed * 55.0) * 1.8); a = smoothstep(0.45, 0.9, uNight) * max(0.0, sin(uTime * 1.6 + seed * 80.0)); }
  p += (uRight.xyz * aUv.x + uUp.xyz * aUv.y) * size; vUv = aUv; vCol = vec4(aCol, a); vKind = aMat; gl_Position = uVP * vec4(p, 1.0);
}
"""
    const val SPRITE_F = """#version 300 es
precision highp float;
in vec2 vUv; in vec4 vCol; flat in float vKind; uniform float uNight; out vec4 frag;
void main() {
  float r = length(vUv); if (r > 1.0 || vCol.a < 0.004) discard; float k = 1.0 - r;
  if (vKind > 0.5 && vKind < 1.5) { float a = vCol.a * smoothstep(0.0, 0.6, k); frag = vec4(vCol.rgb * mix(1.0, 0.22, uNight) * a, a); }
  else if (vKind > 1.5 && vKind < 2.5) { float w = 0.62 - vUv.y * 0.42; float f = smoothstep(w, w * 0.2, abs(vUv.x)) * smoothstep(1.0, 0.1, r); frag = vec4(mix(vCol.rgb, vec3(1.0, 0.92, 0.6), f) * f, f * 0.6); }
  else frag = vec4(vCol.rgb * k * k * vCol.a, 0.0);
}
"""
}
