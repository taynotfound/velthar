package app.velthar.ui.street

/**
 * GLSL ES 3.00. One picture: [BAKE_F] once draws the surfaces (colour, height, normal, roughness, hollows) into textures, from numbers
 * alone; then shadows, the world mirrored at the water or floor, the world itself in high dynamic range, light in the air ([AIR_F]),
 * the glow round bright things ([DOWN_F], [UP_F]), and at last exposure and colours ([FINAL_F]).
 */
object Shaders {
    const val LAMPS = 10

    private const val VERTEX_IN = """#version 300 es
precision highp float;
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNor; layout(location=2) in vec3 aCol; layout(location=3) in vec2 aUv; layout(location=4) in float aMat;
uniform mat4 uModel; uniform float uTime; uniform float uStyle; uniform vec4 uPose;   // which posture ([Act]), how far into it, the face ([Mien] and how much of it in the fraction; the hat of a toy), 1 a toy, -1 speaking
uniform vec4 uBody, uLimb, uFace, uMore;   // the build of a person (Physique.kt); all 0 for the town, animals and toys
uniform vec4 uBone[84];   // three rows for each bone of a figure (Figures.kt)
uniform vec4 uAnim;   // stride phase, how much of a stride, 1 for a living thing (2: with bones), 1 with other hair than their own, below 0 an animal
vec3 turnX(vec3 p, float y, float a) { p.y -= y; float c = cos(a), s = sin(a); p = vec3(p.x, c * p.y - s * p.z, s * p.y + c * p.z); p.y += y; return p; }
// Outwards (away from the body) and inwards (before the chest), for the arm on side q.
void lift(inout vec3 p, inout vec3 n, vec2 o, float a, float q) { float c = cos(a), s = sin(a) * q; p.xy -= o; p.xy = vec2(c * p.x - s * p.y, c * p.y + s * p.x) + o; n.xy = vec2(c * n.x - s * n.y, c * n.y + s * n.x); }
void fold(inout vec3 p, inout vec3 n, vec2 o, float a, float q) { float c = cos(a), s = sin(a) * q; p.xz -= o; p.xz = vec2(c * p.x - s * p.z, c * p.z + s * p.x) + o; n.xz = vec2(c * n.x - s * n.z, c * n.z + s * n.x); }
// One body in its own shape, still standing upright: widths by height, big hands and boots, a face of its own.
vec3 shaped(vec3 p, float part, bool drawn) {
  float y = p.y; bool limb = part > 0.5 && part < 4.5 || part > 6.5 && part < 8.5;
  if (part > 2.5 && part < 4.5) { float q = part < 3.5 ? 1.0 : -1.0, ax = q * (0.168 + (1.385 - y) * 0.09), k = mix(uLimb.w * mix(1.26, 0.98, smoothstep(0.95, 1.28, y)), 1.0, smoothstep(1.3, 1.4, y)), h = smoothstep(0.90, 0.87, y) * smoothstep(0.70, 0.745, y);
    k = mix(k, uLimb.z, h); p.x = ax + (p.x - ax) * k; p.z *= k; p.y = mix(p.y, 0.885 + (y - 0.885) * mix(1.0, uLimb.z, 0.72), h); p.x += q * (uBody.x - 1.0) * 0.172; return p; }
  if (limb) { float q = p.x < 0.0 ? -1.0 : 1.0, ax = q * 0.084, k = uLimb.w * mix(1.02, 1.18, smoothstep(0.75, 0.45, y)) * mix(1.0, 1.18, smoothstep(0.34, 0.12, y)); p.x = ax * mix(1.0, uBody.z, 0.7) + (p.x - ax) * k; p.z = p.z * k; if (y < 0.13) p.z += 0.03 * smoothstep(0.0, 0.08, p.z); return p; }
  if (part > 4.5 && part < 6.5 || part > 14.5) {
    if (!drawn && (part < 6.5 || part < 15.5)) {                    // the face: jaw, chin, nose, eyes. Everything on it moves along
      float hs = abs(uMore.w);   // how large the mesh has its head
      float jy = 1.47 + (1.585 - 1.47) * hs, low = smoothstep(jy, 1.47 + (1.52 - 1.47) * hs, y) * smoothstep(1.46, 1.49, y); if (part > 14.5 || y < jy) p.x *= mix(1.0, uFace.x, low); p.y -= uFace.w * low;
      if (part > 14.5 || part > 5.5) { vec2 eye = vec2(0.037 * hs, 1.47 + 0.142 * hs); vec2 d = vec2(abs(p.x), y) - eye; float r = length(d * vec2(1.0, 1.15)); float k = mix(uFace.z * (part < 6.5 ? mix(1.24, 1.0, smoothstep(0.013, 0.021, r)) : 1.0), 1.0, smoothstep(0.034, 0.070, r)); if (p.z > 0.05) { p.x += sign(p.x) * d.x * (k - 1.0); p.y += d.y * (k - 1.0); if (part > 14.5 && uFace.y > 0.1) p.y += 0.0015 * smoothstep(0.004, 0.012, d.y) * smoothstep(0.058, 0.026, r); } }
      if (part > 14.5 && uFace.y > 0.1) { float o = smoothstep(0.034, 0.012, abs(p.x)) * smoothstep(1.47 + 0.092 * hs, 1.47 + 0.102 * hs, y) * smoothstep(1.47 + 0.146 * hs, 1.47 + 0.112 * hs, y) * step(0.1, p.z); p.z += o * 0.020 * (uFace.y - 1.0); p.x *= 1.0 + o * (0.45 * uFace.y - 0.15); }
    }
    p.xz *= uLimb.y; p.y = 1.452 + (p.y - 1.47) * uLimb.y; return p; }
  // The trunk, skirts and cloaks.
  float up = smoothstep(1.08, 1.30, y) * smoothstep(1.47, 1.40, y), mid = smoothstep(0.90, 1.04, y) * smoothstep(1.26, 1.10, y), lower = smoothstep(1.02, 0.84, y); float k = 1.0 + (uBody.x - 1.0) * up + (uBody.y - 1.0) * mid + (uBody.z - 1.0) * lower;
  p.x *= k; p.z *= mix(1.0, k, part > 8.5 ? 0.9 : 0.62); p.z += (p.z > 0.0 ? 1.0 : 0.12) * uBody.w * smoothstep(0.62, 1.0, y) * smoothstep(1.30, 1.08, y); return p;
}
void bone(float at, float k, vec4 p, vec4 n, inout vec3 q, inout vec3 m) { int i = int(at + 0.5) * 3; q += k * vec3(dot(uBone[i], p), dot(uBone[i + 1], p), dot(uBone[i + 2], p)); m += k * vec3(dot(uBone[i], n), dot(uBone[i + 1], n), dot(uBone[i + 2], n)); }
vec3 pose(vec3 p, inout vec3 n) {
  if (uAnim.z > 1.5) {                                               // three bones and two weights, packed
    float a = mod(aUv.x, 32.0), b = mod(floor(aUv.x / 32.0), 32.0), c = floor(aUv.x / 1024.0), u = mod(aUv.y, 256.0) / 255.0, v = floor(aUv.y / 256.0) / 255.0; vec3 q = vec3(0.0), m = vec3(0.0); vec4 p4 = vec4(p, 1.0), n4 = vec4(n, 0.0);
    bone(a, u, p4, n4, q, m); if (v > 0.0) bone(b, v, p4, n4, q, m); if (u + v < 0.995) bone(c, 1.0 - u - v, p4, n4, q, m); n = m; return q; }
  float uTime = uStyle > 2.5 ? floor(uTime * 8.0) / 8.0 : uStyle > 1.5 ? floor(uTime * 12.0) / 12.0 : uTime; float beat = uStyle > 2.5 ? 1.2732 : 2.5465; vec4 uAnim = uStyle > 1.5 && uAnim.z > 0.5 ? vec4(floor(uAnim.x * beat) / beat, uAnim.yzw) : uAnim;   // drawn people move in single pictures
  if (uAnim.z > 0.5) {
    float part = aUv.x; bool pet = uAnim.w < -0.5;
    int act = pet ? 0 : int(uPose.x + 0.5); float into = uPose.y; bool sit = act == 2, toy = uPose.w > 0.5; float hipY = toy ? 0.62 : 0.9; float own = uTime + uAnim.x * 7.0, calm = 1.0 - clamp(uAnim.y * 2.0, 0.0, 1.0);
    if (part > 19.5 && uAnim.w > 0.5) return vec3(0.0, -50.0, 0.0);
    if (part > 16.5 && uAnim.w > 0.2 && uAnim.w < 0.5 && p.y > 1.69) { p.xz *= 0.7; p.y = min(p.y, 1.72); }   // hair lies flat under a pointed hat
    if (part > 10.5 && part < 14.5) { if (abs(part - 10.0 - uPose.z) > 0.5) return vec3(0.0, -50.0, 0.0); part = 0.0; }   // the hats of the toy figures
    bool drawn = uStyle > 1.5 && !pet && !toy, pixel = uStyle > 2.5;
    if (part > 16.5 && part < 17.5) { if (!drawn || uAnim.w > 0.5) return vec3(0.0, -50.0, 0.0); part = 20.0; }   // drawn locks of their own hair
    if (part > 14.5 && part < 16.5) { if ((part > 15.5) != drawn) return vec3(0.0, -50.0, 0.0); part = 5.0; } else if (drawn && part > 5.5 && part < 6.5) return vec3(0.0, -50.0, 0.0);
    if (drawn && (part > 4.5 && part < 6.5 || part > 19.5)) { float k = pixel ? 1.52 : 0.87; p.xz *= k; float o = pixel ? 1.53 : 1.47; p.y = o + (p.y - o) * k; }   // large in pixels, the size of a grown-up's in anime
    bool made = uLimb.y > 0.1; if (made) { if (aMat > 20.5 && aMat < 21.5 && (part > 4.5 && part < 6.5 || part > 14.5) && aUv.y < 30.5 && uFace.y > 0.1) p += n * vec3(0.012, 0.009, 0.012) * (uMore.w < 0.0 ? smoothstep(1.71, 1.64, p.y) : 1.0); if (uMore.w < 0.0 && aMat > 20.5 && aMat < 21.5 && aUv.y < 30.5) { float hs = abs(uMore.w); p.xz *= mix(1.0, 0.84, smoothstep(1.47 + 0.205 * hs, 1.47 + 0.232 * hs, p.y)); p.y = min(p.y, 1.47 + 0.27 * hs); } if (uFace.y < 0.1 && aUv.x > 14.5 && aUv.x < 15.5 && aUv.y > 30.5 && aUv.y < 31.5) return vec3(0.0, -50.0, 0.0); p = shaped(p, part, drawn); }   // hair with some body
    if (part > 8.5 && part < 9.5) {                                // a cloak blows back and sways
      float low = clamp(1.4 - p.y, 0.0, 1.2); p.z -= low * low * uAnim.y * 0.32; if (sit) p.y = mix(p.y, max(p.y, 0.86 + 0.1 * (p.y - 0.86)), into); p.x += sin(own * 1.3 + p.y * 3.0) * 0.018 * low; p.z += sin(own * 1.7 + p.x * 5.0) * 0.014 * low;
    } else if (part > 4.5 && (part < 6.5 || part > 10.5)) {        // the head, and what is worn on it
      if (part > 5.5 && part < 6.5) { float k = fract(own / 3.7); float shut = smoothstep(0.0, 0.018, k) - smoothstep(0.022, 0.045, k); p.y = mix(p.y, made ? 1.452 + (aUv.y - 1.47) * uLimb.y : aUv.y, shut * 0.92); }
      if (!pet && aUv.x > 4.5 && aUv.x < 5.5 && aUv.y > 34.5 && aUv.y < 35.5 && uPose.w < -0.5) p.y -= max(0.0, p.z - 0.05) * (0.10 + 0.16 * sin(uTime * 10.0) * sin(uTime * 3.7 + own));   // the jaw of a snout
      if (!drawn && !toy && !pet && aUv.x > 14.5 && aUv.x < 15.5 && aUv.y > 30.5) {   // brows and lips
        float m = floor(uPose.z), k = fract(uPose.z) / 0.9, ax = abs(p.x), open = uPose.w < -0.5 ? 0.35 + 0.65 * sin(uTime * 10.0) * sin(uTime * 3.7 + own) : 0.0; open = max(open, m > 3.5 ? 0.8 * k : 0.0);
        if (aUv.y < 31.5) { float o = smoothstep(0.014, 0.060, ax); if (made) { p.y += n.y * 0.0042 + 0.003; p.z += 0.002; } p.y += k * (m < 0.5 ? 0.0 : m < 1.5 ? 0.0035 : m < 2.5 ? mix(0.0085, -0.0050, o) : m < 3.5 ? mix(-0.0095, 0.0035, o) : 0.0120); if (m > 2.5 && m < 3.5) p.x *= 1.0 - 0.10 * k * (1.0 - o); }
        else { float c = ax / 0.0275; c *= c; if (made && m < 0.5) p.y += 0.0032 * c - 0.0008; p.y += k * (m < 0.5 ? 0.0 : m < 1.5 ? (made ? 0.0058 : 0.0085) * c - 0.0015 : m < 2.5 ? -0.0070 * c + 0.0015 : m < 3.5 ? -0.0045 * c + 0.0005 : 0.0); if (m > 0.5 && m < 1.5) p.x *= 1.0 + 0.16 * k; if (m > 3.5) p.x *= 1.0 - 0.3 * k;
          float drop = 0.0165 * open * (1.0 - min(1.0, c)); if (aUv.y > 33.5) { p.y -= drop * step(aPos.y, 1.5458 + 0.003 * c); p.z += 0.62 * drop; } else if (aUv.y > 32.5) { p.y -= drop; p.z += 0.45 * drop; } }
      }
      float hang = smoothstep(1.28, 1.46, p.y);                    // long hair stays on the shoulders
      float t = (sin(own * 0.43) + sin(own * 0.29 + 1.7)) * 0.2 * calm * hang * (act > 7 ? 1.0 - 0.8 * into : 1.0); if (act == 9) t += 0.34 * sin(uTime * 8.0) * into * hang; float c = cos(t), s = sin(t);
      p.xz = vec2(c * p.x + s * p.z, c * p.z - s * p.x); n.xz = vec2(c * n.x + s * n.z, c * n.z - s * n.x);
      p = turnX(p, 1.47, (sin(own * 0.61) * 0.05 * calm + (act == 8 ? 0.10 + 0.17 * sin(uTime * 8.5) : act == 10 ? -0.20 + 0.05 * sin(uTime * 13.0) : act == 11 ? 0.25 : act == 14 ? 0.14 : 0.0) * into) * hang);
    } else if (part > 0.5) {
      float less = part > 6.5 ? 0.4 : 1.0; if (part > 6.5) part -= 6.0;
      float side = (part < 1.5 || part > 3.5) ? 1.0 : -1.0; float s = sin(uAnim.x) * side, c = cos(uAnim.x) * side;
      if (pet) { p = turnX(p, 0.45, s * uAnim.y * 0.7); }
      else if (part < 2.5) {
        float knee = uAnim.y * less * (0.12 + 1.05 * max(0.0, -c)) * smoothstep(0.54, 0.44, p.y) * (toy ? 0.0 : 1.0); p = turnX(p, 0.49, knee); n = turnX(n, 0.0, knee);
        if (sit && !toy) { float k = 1.42 * into * smoothstep(0.55, 0.43, p.y); p = turnX(p, 0.49, k); n = turnX(n, 0.0, k); }
        float hip = s * uAnim.y * 0.72 * less; if (sit) hip = -(toy ? 1.5 : 1.42) * into * (toy ? 1.0 : smoothstep(1.0, 0.86, p.y)); p = turnX(p, hipY, hip); n = turnX(n, 0.0, hip);
      } else {
        float bend = -(0.16 + 0.95 * uAnim.y + 0.05 * sin(own * 0.9 + side)) * smoothstep(1.17, 1.06, p.y) * (toy ? 0.0 : 1.0); p = turnX(p, 1.12, bend); n = turnX(n, 0.0, bend);
        float a = s * uAnim.y * 0.75 + sin(own * 0.8 + side) * 0.03;
        if (act > 0) {
          float q = aPos.x < 0.0 ? -1.0 : 1.0, k = into * smoothstep(1.17, 1.07, aPos.y), u = 0.0, e = 0.0, f = 0.0, o = 0.0, g = 0.0; vec2 el = vec2((0.235 + (made ? (uBody.x - 1.0) * 0.172 : 0.0)) * q, 0.0);
          if (act == 1) { u = -0.75; e = -0.72; f = 0.5; } else if (act == 2) { u = -0.42; e = -0.62; f = 0.35; }
          else if (act == 3) { if (q < 0.0) { o = 2.25; g = 0.55 + 0.42 * sin(uTime * 8.0); } }
          else if (act == 4) { u = -0.52 - 0.1 * q; e = -1.12 - 0.1 * q; f = 1.32; }
          else if (act == 5) { float w = sin(own * 1.9 + q * 1.3); u = -0.22 - 0.1 * w; e = -0.95 - 0.4 * w * step(0.0, sin(own * 0.37 + q)); f = 0.12 - 0.35 * w; }
          else if (act == 6) { u = -0.62; e = -0.7 + 0.05 * sin(own * 1.1 + q); f = 0.2; } else if (act == 7) { o = 0.62; g = -1.55; u = 0.12; }
          else if (act == 10) { u = -0.24; e = -1.12; f = 1.05; } else if (act == 11) { if (q < 0.0) { u = -0.30; e = -1.30; f = 1.30; } else { u = 0.42; o = 0.14; } }
          else if (act == 12) { if (q < 0.0) { u = -1.42; e = 0.10; o = 0.12; } } else if (act == 13) { u = -0.16; e = -1.38; f = -0.62; o = 0.16 + 0.05 * sin(uTime * 3.0); }
          else if (act == 14) { if (q < 0.0) { u = -0.62; e = -2.02; f = 0.52; } else { u = -0.50; e = -1.10; f = 1.28; } }
          if (toy) { u = act == 4 ? -0.5 : u * 1.3 + e * 0.45; e = f = g = 0.0; o = act == 3 && q < 0.0 ? 2.6 + 0.3 * sin(uTime * 8.0) : act == 7 ? 0.3 : 0.0; }
          p = turnX(p, 1.12, e * k); n = turnX(n, 0.0, e * k); fold(p, n, el, f * k, q); lift(p, n, vec2(el.x, 1.12), g * k, q); a += u * into; lift(p, n, vec2(el.x - 0.045 * q, 1.385), o * into, q);
        } p = turnX(p, 1.385, a); n = turnX(n, 0.0, a);
      }
    }
    else if (sit && !toy && p.y < 0.95) {                                 // a skirt or coat lies over the knees
      float k = 1.42 * into * smoothstep(0.55, 0.43, p.y); p = turnX(p, 0.49, k); float h = -1.42 * into * smoothstep(1.0, 0.84, p.y); p = turnX(p, 0.9, h); n = turnX(n, 0.0, h * 0.7); }
    if (act == 1 || act == 6 || act == 10 || act == 11 || sit) { float k = (sit ? 0.06 : act == 1 ? 0.2 : act == 11 ? 0.72 : act == 10 ? 0.05 + 0.035 * sin(uTime * 13.0) : 0.1) * into * smoothstep(0.86, 1.05, aPos.y); p = turnX(p, 0.9, k); }
    if (sit) p.y -= (toy ? 0.08 : 0.36) * into; if (act == 1 || act == 5 || act == 7) p.x += sin(own * 0.31) * 0.03 * p.y;
    if (made) { float still = sit ? 1.0 - into : 1.0, leg = mix(1.0, uLimb.x, still); p.z += uMore.y * still * smoothstep(0.95, 1.5, aPos.y) * (aPos.y - 0.9) * 1.3 + uMore.z * aPos.y; p.y -= uMore.y * still * 0.25 * smoothstep(1.1, 1.5, aPos.y);   // a bent back; pride leans away
      p.y = p.y < 0.9 ? p.y * leg : p.y - 0.9 * (1.0 - leg); }   // long legs or short ones
    p.y += abs(cos(uAnim.x)) * 0.035 * uAnim.y + sin(uTime * 1.7 + uAnim.x) * 0.006 * p.y;
    p.z += uAnim.y * 0.07 * p.y;                                   // leans into the walk
    if (drawn) { p.y *= pixel ? 0.87 : 1.02; if (pixel) p.xz *= 1.1; }
  } else if ((aMat > 8.5 && aMat < 9.5) || (aMat > 15.5 && aMat < 16.5)) {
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
out vec3 vPos, vNor, vCol, vLoc, vLon; out vec2 vUv; out vec4 vLight; flat out float vMat;
void main() {
  vec3 n = aNor; vec4 w = uModel * vec4(pose(aPos, n), 1.0);
  vPos = w.xyz; vNor = normalize(mat3(uModel) * n); vCol = aCol; vUv = uAnim.z > 1.5 ? vec2(9.4, 0.0) : aUv; vMat = aMat; vLoc = aPos; vLon = aNor;
  if (aMat > 19.5) { vCol = aMat < 20.5 ? uCloth : aMat < 21.5 ? uHair : aMat < 22.5 ? uSkin : uAnim.w < -0.5 ? uCloth * 0.7 : mix(uCloth, uCloth.zxy, 0.8) * 0.62; vCol *= aCol / vec3(0.922, 0.867, 0.753); vMat = aMat > 22.5 ? 20.0 : aMat; }   // hair and skin may be shaded; a cloak in another colour than the coat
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
/** Which of 16 steps this pixel takes when a colour lies between two: the old chequered pattern. */
float bayer(vec2 p) { ivec2 i = ivec2(p) & 3; int k = i.x ^ i.y; return float(((k & 1) << 3) | ((i.y & 1) << 2) | (k & 2) | ((i.y & 2) >> 1)) / 16.0 + 0.03; }
uniform float uHdr;                                                // 1: light as it is, the last step makes a picture of it
vec4 out4(vec3 c, float a) { return vec4(uHdr > 0.5 ? min(c, vec3(24.0)) : tone(c), a); }
"""

    /** How many pixels the longer side has in pixel art. */
    const val DOTS = 384
    /** The texture layers of [BAKE_F], and how many metres one of them covers. */
    const val LAYERS = 14
    const val TEXELS = 512

    const val BAKE_V = """#version 300 es
precision highp float;
out vec2 vUv;
void main() { vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2)); vUv = p; gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0); }
"""
    /** First texture: colour (1 = half) and height. Second: slope in x and y, roughness, how open to the light. Everything repeats without a seam. */
    const val BAKE_F = """#version 300 es
precision highp float;
in vec2 vUv; uniform float uLayer; layout(location=0) out vec4 oCol; layout(location=1) out vec4 oNor;
float hash(vec2 p) { p = fract(p * vec2(123.34, 345.45) + 0.137); p += dot(p, p + 34.345); return fract(p.x * p.y); }
float n2(vec2 p, vec2 per) { vec2 i = floor(p), f = fract(p); f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0); vec2 a = mod(i, per), b = mod(i + 1.0, per); return mix(mix(hash(a), hash(vec2(b.x, a.y)), f.x), mix(hash(vec2(a.x, b.y)), hash(b), f.x), f.y); }
float fb(vec2 uv, vec2 per) { float s = 0.0, a = 0.5; for (int i = 0; i < 5; i++) { s += a * n2(uv * per + float(i) * 7.0, per); per *= 2.0; a *= 0.5; } return s / 0.97; }
float rid(vec2 uv, vec2 per) { float s = 0.0, a = 0.5; for (int i = 0; i < 5; i++) { s += a * (1.0 - abs(n2(uv * per + float(i) * 3.0, per) * 2.0 - 1.0)); per *= 2.0; a *= 0.5; } return s / 0.97; }
vec3 vor(vec2 p, float per, float wild) { vec2 i = floor(p), f = fract(p); float a = 9.0, b = 9.0, id = 0.0; for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) { vec2 g = vec2(x, y); vec2 q = mod(i + g, per); vec2 r = g + 0.5 + wild * (vec2(hash(q), hash(q + 17.0)) - 0.5) - f; float d = dot(r, r); if (d < a) { b = a; a = d; id = hash(q + 5.0); } else if (d < b) b = d; } return vec3(sqrt(a), sqrt(b) - sqrt(a), id); }
// Height 0..1 in x; roughness in y; colour in c.
vec2 surface(vec2 uv, out vec3 c) {
  uv = fract(uv); int m = int(uLayer + 0.5); c = vec3(1.0); float h = 0.5, r = 0.8;
  if (m == 1) {                                                    // clay tiles with a round lower edge, row over row
    vec2 g = uv * vec2(8.0, 8.0); float row = floor(g.y); g.x += mod(row, 2.0) * 0.5; vec2 f = fract(g); vec2 id = vec2(mod(floor(g.x), 8.0), row); float lip = 0.26 * pow(abs(f.x * 2.0 - 1.0), 2.6);
    if (f.y < lip) { g.y -= 1.0; row = mod(row - 1.0, 8.0); g.x += 0.5; f = vec2(fract(g.x), 1.0 + f.y); id = vec2(mod(floor(g.x), 8.0), row); }
    float side = min(f.x, 1.0 - f.x); h = 0.95 - 0.62 * f.y - 0.1 * smoothstep(0.06, 0.0, side) + 0.06 * hash(id) + 0.09 * (1.0 - pow(abs(f.x * 2.0 - 1.0), 2.0)); h += 0.06 * (fb(uv, vec2(24.0)) - 0.5);
    float k = hash(id + 3.0); c = mix(vec3(0.78, 0.74, 0.74), vec3(1.2, 1.1, 1.02), k) * (0.8 + 0.4 * fb(uv, vec2(12.0))); c = mix(c, vec3(0.42, 0.62, 0.34), smoothstep(0.6, 0.78, fb(uv + 0.3, vec2(5.0))) * 0.55 * smoothstep(0.3, 1.0, f.y)); r = 0.72 + 0.2 * k;
  } else if (m == 2) {                                             // lime plaster, put on with a trowel
    float a = fb(uv, vec2(5.0)), b = fb(uv + 0.4, vec2(9.0, 22.0)); h = 0.5 + 0.35 * (a - 0.5) + 0.3 * (b - 0.5); vec3 v = vor(uv * 5.0 + 0.35 * (vec2(fb(uv, vec2(8.0)), fb(uv + 0.5, vec2(8.0))) - 0.5), 5.0, 0.9); float crack = smoothstep(0.022, 0.0, v.y) * smoothstep(0.52, 0.7, fb(uv + 0.17, vec2(3.0))); h -= crack * 0.3;
    c = vec3(0.86 + 0.28 * a) * mix(vec3(1.0), vec3(0.94, 0.9, 0.82), smoothstep(0.5, 0.75, fb(uv + 0.7, vec2(3.0)))); c *= 1.0 - crack * 0.4; r = 0.9;
  } else if (m == 3) {                                             // hewn blocks in mortar
    vec2 g = uv * vec2(4.0, 8.0); float row = floor(g.y); g.x += mod(row, 2.0) * 0.5 + 0.0; vec2 f = fract(g); vec2 id = vec2(mod(floor(g.x), 4.0), row); vec2 w = (vec2(fb(uv, vec2(14.0)), fb(uv + 0.5, vec2(14.0))) - 0.5) * 0.045; vec2 e = min(f, 1.0 - f) * vec2(0.78, 0.42) + w; float d = min(e.x, e.y); float up = smoothstep(0.008, 0.05, d);
    float k = hash(id); h = 0.18 + up * (0.62 + 0.14 * k + 0.3 * (fb(uv, vec2(20.0)) - 0.5) + 0.12 * (rid(uv + k, vec2(9.0)) - 0.5)); c = mix(vec3(0.68, 0.66, 0.62), mix(vec3(0.82, 0.84, 0.9), vec3(1.16, 1.1, 0.98), k) * (0.82 + 0.36 * fb(uv + k * 0.3, vec2(10.0))), up); r = mix(0.96, 0.74, up);
    c = mix(c, vec3(0.5, 0.62, 0.38), (1.0 - up) * smoothstep(0.5, 0.7, fb(uv + 0.2, vec2(4.0))) * 0.6);
  } else if (m == 4 || m == 11) {                                  // boards, or one piece of timber
    float n = m == 4 ? 8.0 : 1.0; float q = uv.x * n; float id = floor(q); float f = fract(q); float k = hash(vec2(id, 3.0)); float y = fract(uv.y + k); vec2 g = vec2(uv.x + 0.02 * n2(vec2(uv.y * 5.0, id), vec2(5.0, 64.0)), uv.y);
    float ring = fb(g + k, vec2(m == 4 ? 72.0 : 26.0, 3.0)), fine = n2(g * vec2(220.0, 9.0), vec2(220.0, 9.0)); vec3 v = vor(vec2(uv.x * 8.0, uv.y * 4.0), 4.0, 0.9); float knot = smoothstep(0.17, 0.02, v.x) * step(0.72, v.z);
    float gap = m == 4 ? smoothstep(0.0, 0.05, min(f, 1.0 - f)) * smoothstep(0.0, 0.006, min(y, 1.0 - y)) : 1.0; float nail = m == 4 ? smoothstep(0.05, 0.03, length(vec2(min(abs(f - 0.22), abs(f - 0.78)), (min(y, 1.0 - y) - 0.02) * 16.0))) : 0.0;
    h = gap * (0.62 + 0.12 * k + 0.24 * (ring - 0.5) + 0.12 * (fine - 0.5)) + nail * 0.06; c = mix(vec3(0.74, 0.7, 0.66), vec3(1.2, 1.12, 1.02), 0.45 * k + 0.75 * ring - 0.1) * (0.9 + 0.2 * fine); c *= mix(0.32, 1.0, gap) * (1.0 - 0.5 * knot) * (1.0 - 0.6 * nail); r = 0.62 + 0.22 * ring - 0.25 * nail;
  } else if (m == 5) {                                             // turf: many blades lying over each other
    float t = 0.0; h = 0.0; for (int i = 0; i < 5; i++) { float a = float(i) * 1.257 + 0.4; vec2 per = i % 2 == 0 ? vec2(64.0, 14.0) : vec2(14.0, 64.0); vec2 q = uv * per + vec2(n2(uv * 8.0 + a, vec2(8.0)), n2(uv * 8.0 - a, vec2(8.0))) * 3.0 * (i % 2 == 0 ? vec2(1.0, 0.0) : vec2(0.0, 1.0)); float b = n2(q, per) * (0.7 + 0.3 * hash(vec2(a))); if (b > h) { h = b; t = float(i) / 5.0; } }
    float big = fb(uv, vec2(4.0)); c = mix(vec3(0.52, 0.6, 0.46), vec3(1.26, 1.2, 0.92), h * h * 1.1) * (0.84 + 0.34 * big) * mix(vec3(1.0), vec3(1.12, 1.02, 0.74), t * 0.6); r = 0.88;
  } else if (m == 6) {                                             // cobbles, worn round
    vec2 q = uv * 12.0 + 0.22 * (vec2(n2(uv * 24.0, vec2(24.0)), n2(uv * 24.0 + 9.0, vec2(24.0))) - 0.5); vec3 v = vor(q, 12.0, 0.7); float up = smoothstep(0.02, 0.34, v.y); h = 0.12 + 0.7 * sqrt(up) + 0.1 * v.z * up + 0.1 * (fb(uv, vec2(30.0)) - 0.5); float k = smoothstep(0.02, 0.13, v.y);
    c = mix(vec3(0.5, 0.46, 0.4), mix(vec3(0.8, 0.82, 0.86), vec3(1.14, 1.08, 1.0), v.z) * (0.84 + 0.32 * fb(uv + v.z, vec2(16.0))), k); r = mix(0.95, 0.6 + 0.16 * v.z, k);
  } else if (m == 7) {                                             // linen, over and under
    vec2 q = uv * 32.0; vec2 f = fract(q) - 0.5; float o = mod(floor(q.x) + floor(q.y), 2.0); float a = sqrt(max(0.0, 1.0 - 3.6 * f.x * f.x)) * (0.75 + 0.25 * cos(f.y * 6.28)), b = sqrt(max(0.0, 1.0 - 3.6 * f.y * f.y)) * (0.75 + 0.25 * cos(f.x * 6.28)); h = o > 0.5 ? max(a, b * 0.72) : max(b, a * 0.72); c = vec3(0.8 + 0.24 * h) * (0.92 + 0.16 * fb(uv, vec2(6.0))); r = 0.92;
  } else if (m == 8) {                                             // leaves, each with a rib
    float best = -1.0; for (int i = 0; i < 3; i++) { vec2 q = uv * 9.0 + float(i) * 3.37; vec2 id = mod(floor(q), 9.0); vec2 f = fract(q) - 0.5; float a = hash(id + float(i) * 11.0) * 6.28; f = mat2(cos(a), sin(a), -sin(a), cos(a)) * f; float w = 0.27 * (1.0 - pow(abs(f.y) * 2.1, 2.0)); float in1 = smoothstep(0.0, 0.05, w - abs(f.x)); float z = in1 * (0.45 + 0.25 * float(i) + 0.2 * hash(id + 2.0) - abs(f.x) * 0.5 - 0.1 * smoothstep(0.02, 0.0, abs(f.x))); if (z > best) { best = z; c = mix(vec3(0.72, 0.8, 0.62), vec3(1.2, 1.16, 0.96), hash(id + 7.0)) * (0.45 + 0.65 * smoothstep(0.0, 0.7, z)) * (1.0 + 0.2 * smoothstep(0.025, 0.0, abs(f.x)) * in1); } } h = best; r = 0.56;
  } else if (m == 9) { float a = rid(uv, vec2(4.0)), b = fb(uv, vec2(10.0)); vec3 v = vor(uv * 6.0 + 0.5 * vec2(fb(uv, vec2(6.0)), b), 6.0, 0.95); h = 0.45 * a + 0.3 * b + 0.25 * smoothstep(0.0, 0.2, v.y); c = vec3(0.7 + 0.5 * a * b + 0.16 * v.z); r = 0.86; }
  else if (m == 10) { float a = n2(uv * vec2(110.0, 10.0) + vec2(n2(uv * 6.0, vec2(6.0)) * 5.0, 0.0), vec2(110.0, 10.0)), b = n2(uv * vec2(58.0, 7.0), vec2(58.0, 7.0)); float row = fract(uv.y * 3.0 + 0.04 * n2(uv * vec2(30.0, 1.0), vec2(30.0, 1.0))); h = 0.4 * a + 0.3 * b + 0.3 * (1.0 - row); c = mix(vec3(0.6, 0.54, 0.44), vec3(1.26, 1.18, 1.0), 0.6 * a + 0.4 * b) * (0.74 + 0.3 * smoothstep(0.0, 0.16, row)); r = 0.93; }
  else if (m == 12) { vec3 v = vor(uv * 14.0, 14.0, 0.8); h = 0.5 + 0.3 * v.x + 0.06 * n2(uv * vec2(300.0, 20.0), vec2(300.0, 20.0)); float rust = smoothstep(0.55, 0.75, fb(uv, vec2(6.0))); c = mix(vec3(1.0), vec3(1.05, 0.8, 0.66), rust * 0.5) * (0.88 + 0.2 * fb(uv + 0.3, vec2(20.0))); r = 0.34 + 0.2 * fb(uv, vec2(16.0)) + 0.25 * rust; }
  else if (m == 13) { c = vec3(fb(uv, vec2(3.0)), fb(uv + 0.37, vec2(6.0)), fb(uv + 0.71, vec2(14.0))); h = n2(uv * 32.0, vec2(32.0)); r = 0.5; }
  else { float a = fb(uv, vec2(8.0)); h = 0.5 + 0.4 * (a - 0.5) + 0.12 * (n2(uv * 90.0, vec2(90.0)) - 0.5); c = vec3(0.9 + 0.2 * a); r = 0.7 + 0.2 * a; }
  return vec2(h, r);
}
void main() {
  vec3 c, x; vec2 e = vec2(1.0 / 512.0, 0.0); vec2 s = surface(vUv, c); float a = surface(vUv + e, x).x - surface(vUv - e, x).x, b = surface(vUv + e.yx, x).x - surface(vUv - e.yx, x).x;
  float round4 = 0.0; for (int i = 0; i < 8; i++) { float t = float(i) * 0.7854; round4 += surface(vUv + vec2(cos(t), sin(t)) * (i % 2 == 0 ? 7.0 : 14.0) / 512.0, x).x; }
  oCol = vec4(uLayer > 12.5 ? c : c * 0.5, s.x); oNor = vec4(clamp(vec2(a, b) * 2.2 + 0.5, 0.0, 1.0), s.y, clamp(1.0 - 1.5 * max(0.0, round4 / 8.0 - s.x), 0.25, 1.0));
}
"""

    const val TOWN_F = """#version 300 es
precision highp float; precision highp sampler2DShadow; precision highp sampler2DArray;
in vec3 vPos, vNor, vCol, vLoc, vLon; in vec2 vUv; in vec4 vLight; flat in float vMat;
uniform vec3 uEye, uAmbient, uBounce; uniform float uTime, uFog;
uniform sampler2DShadow uShadow; uniform sampler2DArray uSkinA, uSkinB; uniform sampler2D uMirror;
uniform float uStyle, uMirrorY, uInside, uWet, uPass, uFall; uniform vec4 uSize, uSky;   // uPass 1: this is the world in the mirror · uSize: 1 / picture, 1 if there is a mirror
uniform vec4 uLampPos[10]; uniform vec3 uLampCol[10]; uniform vec3 uCloth, uHair; uniform vec4 uAnim, uPose, uLimb, uMore;
out vec4 frag;
""" + NOISE + SKY_FN + """
float shadow(float ndl) {
  vec3 p = vLight.xyz / vLight.w * 0.5 + 0.5; if (p.x < 0.01 || p.y < 0.01 || p.x > 0.99 || p.y > 0.99 || p.z > 1.0) return 1.0;
  float s = 0.0; float px = 1.0 / 2048.0; float bias = 0.0007 + 0.0016 * (1.0 - ndl); if (uPass > 0.5) return texture(uShadow, vec3(p.xy, p.z - bias));
  for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) s += texture(uShadow, vec3(p.xy + vec2(x, y) * px * 1.3, p.z - bias));
  s /= 9.0; float edge = max(abs(p.x - 0.5), abs(p.y - 0.5)) * 2.0; return mix(s, 1.0, smoothstep(0.86, 0.98, edge));
}
vec2 flat2(vec3 p, vec3 n) { vec3 a = abs(n); return a.y > a.x && a.y > a.z ? p.xz : a.x > a.z ? p.zy : p.xy; }
float disc(vec2 p, vec2 r) { return length(p / r) - 1.0; }
float ink(float d) { float w = max(fwidth(d), 1e-4); return smoothstep(w * 0.7, -w * 0.7, d); }
/** A drawn face. [q]: across and up, in metres of a head at its natural size. [who]: 1 a woman, 2 old, 3 both. */
vec3 face(vec3 c, vec2 q, float who, bool pixel) {
  float own = uTime + uAnim.x * 7.0, k = fract(own / 3.7), shut = step(k, 0.04); bool old = who > 1.5, her = mod(who, 2.0) > 0.5; float side = q.x < 0.0 ? -1.0 : 1.0; vec2 e = vec2(abs(q.x) - 0.043, q.y - 1.603);
  bool talks = uPose.w < -0.5 || uPose.x > 4.5 && uPose.x < 5.5; float mien = floor(uPose.z), felt = fract(uPose.z) / 0.9; bool glad = mien > 0.5 && mien < 1.5, sad = mien > 1.5 && mien < 2.5, cross_ = mien > 2.5 && mien < 3.5, wow = mien > 3.5; float mouth = talks ? 0.5 + 0.5 * sin(uTime * 9.0) : 0.0; vec3 hair = pow(uHair, vec3(2.2)), line = vec3(0.045, 0.022, 0.03);
  if (pixel) {                                                     // a few squares say it all
    vec2 b = abs(vec2(abs(q.x) - 0.066, q.y - 1.563)); if (b.x < 0.013 && b.y < 0.0065) c *= vec3(1.12, 0.74, 0.68);
    if (abs(e.x) < 0.0145 && abs(e.y) < mix(0.024, 0.004, step(0.5, shut)) * (old ? 0.7 : 1.0)) c = shut < 0.5 && q.x > side * 0.043 - 0.0145 && q.x < side * 0.043 - 0.001 && e.y > 0.006 ? vec3(0.95) : line;
    if (abs(q.x) < (mouth > 0.5 ? 0.008 : 0.013) && abs(q.y - 1.541 - (mouth < 0.5 && felt > 0.5 && abs(q.x) > 0.0065 ? glad ? 0.006 : sad || cross_ ? -0.006 : 0.0 : 0.0)) < (mouth > 0.5 ? 0.008 : 0.0035)) c = vec3(0.30, 0.07, 0.07); return c;
  }
  // Narrow eyes, the lid over the upper part of the iris, a straight brow, a hint of a nose.
  e = vec2(abs(q.x) - 0.0375, q.y - 1.600); float wide = 0.0215, high = old ? 0.0078 : her ? 0.0182 : 0.0134; float x = e.x / wide, tilt = e.x * (her ? 0.10 : 0.07); float arc = max(0.0, 1.0 - x * x);
  float top = tilt + high * pow(arc, 0.62) * (1.0 - 0.16 * x), low = tilt - high * 0.62 * pow(arc, 0.8); float in1 = shut > 0.5 ? 0.0 : ink(max(max(e.y - top, low - e.y), abs(e.x) - wide) * 60.0);
  float hash1 = fract(dot(uCloth + uHair, vec3(7.31, 3.17, 5.71))); vec3 iris = hash1 < 0.25 ? vec3(0.09, 0.25, 0.44) : hash1 < 0.5 ? vec3(0.11, 0.30, 0.17) : hash1 < 0.8 ? vec3(0.33, 0.15, 0.05) : vec3(0.25, 0.20, 0.36);
  vec2 i = vec2(q.x - side * 0.0368, e.y - high * 0.16); vec2 iw = vec2(0.0112, her ? 0.0158 : 0.0135); vec3 eye = vec3(0.80, 0.80, 0.82); vec3 col = mix(iris * 1.7, iris * 0.55, smoothstep(-0.5, 0.35, i.y / iw.y)); col = mix(col, iris * 0.22, ink(-disc(i, iw * 0.84))); col = mix(col, vec3(0.02), ink(disc(i, iw * 0.40))); eye = mix(eye, col, ink(disc(i, iw)));
  eye *= mix(vec3(0.52, 0.52, 0.62), vec3(1.0), smoothstep(0.0012, 0.0030, top - e.y)); eye = mix(eye, vec3(0.95), ink(disc(i - vec2(-0.0040, 0.0044), vec2(0.0026, 0.0032)))); c = mix(c, eye, in1);
  float thick = (her ? 0.0032 : 0.0025) * (0.55 + 0.45 * smoothstep(-1.0, 0.7, x)); float lid = shut > 0.5 ? abs(e.y - tilt + high * 0.35 * arc) - 0.0011 : abs(e.y - top) - thick * 0.75; c = mix(c, line, ink(max(lid, abs(e.x - 0.0008) - wide - (her ? 0.0022 : 0.0008)) * 60.0));
  if (shut < 0.5) c = mix(c, c * 0.42, ink(max(abs(e.y - low) - 0.0006, max(0.002 - e.x, e.x - wide)) * 60.0)); c = mix(c, c * vec3(0.74, 0.62, 0.62), 0.8 * ink(max(abs(e.y - top - 0.0052) - 0.0005, abs(e.x) - wide * 0.8) * 60.0));   // the crease above
  float bx = e.x + 0.003, by = (her ? 0.0300 : 0.0245) + bx * 0.17 - max(0.0, bx - 0.010) * 0.62; by += felt * (glad ? 0.0022 : sad ? 0.0010 - bx * 0.34 : cross_ ? -0.0050 + bx * 0.24 : wow ? 0.0075 : 0.0); c = mix(c, hair * 0.32 + 0.004, ink(max(abs(e.y - by) - (her ? 0.0013 : 0.0027) * (1.0 - smoothstep(0.0, 0.026, bx) * 0.65), abs(bx) - 0.0235) * 60.0));
  c = mix(c, c * vec3(0.70, 0.56, 0.55), ink(max(abs(q.x - 0.0035 - (1.586 - q.y) * 0.25) - 0.0022 * smoothstep(1.596, 1.574, q.y), abs(q.y - 1.583) - 0.0125) * 60.0) * step(0.0, q.x));
  if (wow && felt > 0.5) mouth = max(mouth, 0.7); float curl = 5.0 + felt * (glad ? 13.0 : sad ? -15.0 : cross_ ? -10.0 : 0.0);
  if (mouth > 0.3) c = mix(c, vec3(0.20, 0.04, 0.045), ink(disc(vec2(q.x, q.y - 1.5405), vec2(0.0125, 0.0015 + 0.0062 * mouth))));
  else { c = mix(c, vec3(0.20, 0.07, 0.07), ink(max(abs(q.y - 1.5425 - q.x * q.x * curl) - 0.0009 * (1.0 - abs(q.x) * 30.0), abs(q.x) - 0.0165) * 60.0)); c = mix(c, c * (her ? vec3(0.90, 0.60, 0.58) : vec3(0.82, 0.72, 0.70)), 0.75 * ink(max(abs(q.y - 1.5345) - 0.0013, abs(q.x) - 0.0065) * 60.0)); }
  if (old) c = mix(c, c * vec3(0.72, 0.60, 0.58), ink(max(abs(abs(q.x) - 0.027 - (1.572 - q.y) * 0.45) - 0.0007, abs(q.y - 1.562) - 0.013) * 60.0));
  return c;
}
/** Hand-set pixels: how many steps lighter or darker than its colour a spot of the surface is. [t]: which spot, 16 to the metre. */
float dots(int m, vec2 t) {
  if (m == 1) { float row = floor(t.y / 6.0); float x = mod(t.x + mod(row, 2.0) * 4.0, 8.0), y = mod(t.y, 6.0); float id = hash(vec2(floor((t.x + mod(row, 2.0) * 4.0) / 8.0), row)); bool lip = y < 1.0 || (y < 2.0 && (x < 1.0 || x > 6.0)); return lip ? -2.0 : y > 4.0 && x > 1.0 && x < 6.0 ? 1.0 : x < 1.0 ? -1.0 : id > 0.8 ? 0.5 : id < 0.15 ? -0.6 : 0.0; }
  if (m == 2) { vec2 q = floor(t / vec2(4.0, 2.0)); float h = hash(q); float r = mod(t.x + mod(q.y, 2.0) * 2.0, 4.0); return h > 0.965 ? -0.7 : h < 0.03 && r > 0.5 ? 0.6 : 0.0; }
  if (m == 3) { float row = floor(t.y / 6.0); float o = t.x + mod(row, 2.0) * 6.0; float x = mod(o, 12.0), y = mod(t.y, 6.0); float id = hash(vec2(floor(o / 12.0), row)); if (y < 1.0 || x < 1.0) return -1.8; return (y > 4.5 ? 0.9 : x > 10.5 || y < 2.0 ? -0.6 : hash(t) > 0.94 ? -0.5 : 0.0) + (id > 0.7 ? 0.45 : id < 0.25 ? -0.5 : 0.0); }
  if (m == 4 || m == 17) { float w = m == 4 ? 5.0 : 4.0; float b = floor(t.x / w), x = mod(t.x, w); float y = t.y + floor(hash(vec2(b, 4.0)) * 40.0); if (m == 4 && (x < 1.0 || mod(y, 30.0) < 1.0)) return -1.8; float grain = hash(vec2(t.x, floor(y / 7.0))); return (x > w - 1.5 && m == 4 ? 0.7 : 0.0) + (grain > 0.8 ? -0.7 : grain < 0.12 ? 0.5 : 0.0) + (hash(vec2(b, floor(y / 30.0) + 9.0)) - 0.5) * 0.8 - (m == 4 && x > 1.5 && x < 2.5 && mod(y, 30.0) < 3.0 && mod(y, 30.0) > 1.5 ? 1.4 : 0.0); }
  if (m == 5) { vec2 q = floor(t / vec2(7.0, 6.0)); vec2 f = mod(t, vec2(7.0, 6.0)); float h = hash(q); float patch1 = noise(q * 0.45); float base = patch1 > 0.62 ? 0.7 : patch1 < 0.34 ? -0.7 : 0.0; if (h > 0.45) { vec2 a = f - floor(vec2(hash(q + 3.0) * 3.0, hash(q + 5.0) * 2.0)); if ((a.x == 0.0 || a.x == 2.0 || a.x == 4.0) && a.y >= 1.0 && a.y <= 2.0) return base + 1.2; if ((a.x == 1.0 || a.x == 3.0) && a.y >= 0.0 && a.y < 2.0) return base - 1.2; } return base; }
  if (m == 6) { float row = floor(t.y / 5.0); float w = 6.0 + floor(hash(vec2(row, 6.0)) * 4.0); float o = t.x + floor(hash(vec2(row, 2.0)) * 9.0); float x = mod(o, w), y = mod(t.y, 5.0); float id = hash(vec2(floor(o / w), row)); bool corner = (x < 2.0 || x > w - 2.0) && (y < 2.0 || y > 3.5); if (y < 1.0 || x < 1.0 || corner && id > 0.3) return -0.95; return (y < 2.0 ? 0.45 : y > 3.5 ? -0.3 : 0.0) + (id > 0.72 ? 0.5 : id < 0.22 ? -0.45 : 0.0); }
  if (m == 9 || m == 16) { float a = noise(t * 0.26), b = noise(t * 0.55 + 9.0); float k = a * 0.6 + b * 0.4; return k > 0.62 ? 1.2 : k > 0.46 ? 0.0 : k > 0.34 ? -1.0 : -2.0; }
  if (m == 12) { float k = noise(t * vec2(0.12, 0.3)); return k > 0.66 ? 0.9 : k < 0.32 ? -1.0 : 0.0; }
  if (m == 13) { float y = mod(t.y, 9.0); float h = hash(vec2(t.x, floor((t.y + hash(vec2(t.x, 1.0)) * 5.0) / 5.0))); return y < 1.0 ? -1.6 : h > 0.7 ? 0.8 : h < 0.3 ? -0.8 : 0.0; }
  if (m == 21) { float h = hash(vec2(t.x, 3.0)); return h > 0.7 ? 0.7 : h < 0.3 ? -0.7 : 0.0; }
  return 0.0;
}
vec3 shade(vec3 c, float l) { return c * pow(1.34, l) * (l < 0.0 ? mix(vec3(1.0), vec3(0.88, 0.92, 1.18), min(1.0, -l * 0.6)) : mix(vec3(1.0), vec3(1.05, 1.02, 0.86), min(1.0, l * 0.6))); }
/** What a glossy thing sees round it. */
vec3 around(vec3 r, float rough) { vec3 soft = mix(uBounce, uAmbient, r.y * 0.5 + 0.5) * 1.3; if (uInside > 0.5) return soft; vec3 sharp = r.y > 0.0 ? heaven(r) : mix(uHorizon * 0.5, uBounce, min(1.0, -r.y * 3.0)); return mix(sharp, soft, clamp(rough * 1.25, 0.0, 1.0)); }
void main() {
  if (uPass > 0.5 && vPos.y < uMirrorY + 0.03) discard;
  vec3 n = normalize(vNor); vec3 toEye = uEye - vPos; float dist = length(toEye); vec3 v = toEye / dist; int m = int(vMat + 0.5);
  if (dot(n, v) < 0.0 && (m == 9 || m == 16)) n = -n;
  vec3 c = pow(vCol, vec3(2.2)), glow = vec3(0.0), f0 = vec3(0.04); float rough = 0.8, open = 1.0, wall = 0.0, metal = 0.0, mirror = 0.0, through = 0.0; vec3 g = n;
  bool pixel = uStyle > 2.5, anime = uStyle > 1.5 && !pixel;
  if (m == 16) { float a = atan(vUv.x, vUv.y), l = length(vUv); if (l > 0.62 + 0.38 * abs(sin(a * 2.5 + vCol.g * 40.0))) discard; }
  // ---- the surface: which texture, how large, how deep
  int layer = 0; float size = 2.0, deep = 0.5; vec2 uv = vUv;
  if (m == 1) { layer = 1; uv /= vec2(2.4, 2.72); deep = 1.0; } else if (m == 2) { layer = 2; uv /= 3.0; deep = 0.5; wall = 1.0; } else if (m == 3) { layer = 3; uv /= vec2(3.12, 3.36); deep = 0.95; wall = 1.0; }
  else if (m == 4) { layer = 4; uv /= vec2(1.92, 3.84); deep = 0.6; wall = 1.0; } else if (m == 5) { layer = 5; uv = vPos.xz / 1.7; deep = 0.9; } else if (m == 6) { layer = 6; uv = vPos.xz / 2.75; deep = 1.1; }
  else if (m == 9 || m == 16) { layer = 8; uv = vec2(vLoc.x + vLoc.z * 0.6, vLoc.y + vLoc.z * 0.35) / 2.3; deep = 0.6; } else if (m == 12) { layer = 9; uv = flat2(vLoc, vLon) / (dist > 60.0 ? 40.0 : 2.2); deep = 1.0; } else if (m == 13) { layer = 10; uv /= 2.0; deep = 0.9; }
  else if (m == 14) { layer = 12; uv = flat2(vLoc, vLon) / 0.8; deep = 0.25; } else if (m == 15) { layer = 12; uv = flat2(vLoc, vLon) / 0.7; deep = 0.4; } else if (m == 17) { layer = 11; vec3 a = abs(vLon); uv = (a.y > 0.7 ? vLoc.xz : a.x > a.z ? vLoc.zy : vLoc.xy) / vec2(0.5, 1.6); deep = 0.5; }
  else if (m == 20) { layer = 7; uv = flat2(vLoc, vLon) / 0.075; deep = 0.24 * smoothstep(9.0, 2.0, dist); } else if (m == 21) { layer = 10; uv = vec2(atan(vLoc.x, vLoc.z + 0.01) * 0.25, vLoc.y * 0.7 + 0.44); deep = 0.4; } else { uv = flat2(vLoc, vLon) / 1.2; deep = 0.25; }
  vec2 metre = m == 9 || m == 16 ? uv * 2.3 : m == 12 ? uv * (dist > 60.0 ? 9.0 : 2.2) : m == 17 ? uv * vec2(0.5, 1.6) : m == 21 ? uv * vec2(0.9, 1.0) : m == 5 || m == 6 ? vPos.xz : vUv;
  vec4 A = texture(uSkinA, vec3(uv, float(layer))), B = texture(uSkinB, vec3(uv, float(layer))); vec3 big = texture(uSkinA, vec3(vPos.xz * 0.021 + vPos.y * 0.013, 13.0)).rgb;
  bool window = m == 7 || m == 8, plain = m == 10 || m == 11 || m == 22;
  if (!window && !plain) {
    c *= A.rgb * 2.0; rough = B.z; open = B.w;
    if (uPass < 0.5 && dist < 45.0) {                              // tilt the normal along the slopes of the texture
      vec3 dx = dFdx(vPos), dy = dFdy(vPos); vec2 ux = dFdx(uv), uy = dFdy(uv); vec3 px = cross(dy, n), py = cross(n, dx); vec3 T = px * ux.x + py * uy.x, U = px * ux.y + py * uy.y; float k = max(dot(T, T), dot(U, U));
      if (k > 1e-16) { k = inversesqrt(k); vec2 s = (B.xy - 0.5) * 2.0 * deep * smoothstep(45.0, 12.0, dist); g = normalize(n - (T * s.x + U * s.y) * k * 1.5); }
    }
  }
  bool toy = uStyle > 0.5 && uStyle < 1.5, drawn = uStyle > 1.5; float by = bayer(gl_FragCoord.xy) - 0.5; vec3 paint = pow(vCol, vec3(2.2));
  if ((toy || drawn) && !window && !plain) { g = n; open = mix(open, 1.0, 0.6); c = mix(c, pow(vCol, vec3(2.2)), toy ? 0.4 : 1.0); rough = toy ? 0.36 : 0.9; }
  bool clay = uAnim.z > 1.5; if (clay) { g = n; open = 1.0; c = pow(vCol, vec3(2.2)); paint = c; rough = 0.7; }   // painted figures
  if (drawn && !window) {                                          // no photograph of a surface but what a brush, or a single dot, makes of it
    float y = dot(paint, vec3(0.3, 0.59, 0.11)); paint = max(mix(vec3(y), paint, m == 11 ? 0.9 : pixel ? 1.22 : m >= 20 ? 1.02 : 0.84), 0.0); c = paint;
    if (pixel) { float w = max(length(dFdx(metre)), length(dFdy(metre))) * 16.0; bool flat1 = m == 5 || m == 6; float far = flat1 || m == 12 ? 1.0 : exp2(clamp(floor(log2(max(w, 1.0)) + 0.35), 0.0, 3.0)); float l = dots(m, floor(metre * 16.0 / far)) * (m == 12 ? 1.0 : flat1 ? smoothstep(3.4, 1.2, w) : 1.0 - 0.25 * log2(far)); c = shade(c, l * (m == 17 ? 0.4 : 0.72)); }
    else if (m == 5) { c = mix(c, vec3(0.12, 0.21, 0.09) * (y * 5.5), 0.5); float a = noise(vPos.xz * (dist > 60.0 ? 0.05 : 0.55)) + 0.35 * step(dist, 60.0) * (noise(vPos.xz * vec2(5.0, 9.0)) - 0.5), k = smoothstep(18.0, 5.0, dist); c *= mix(vec3(0.68, 0.86, 0.78), vec3(1.0), smoothstep(0.36, 0.42, a)); c = mix(c, c * vec3(1.20, 1.12, 0.92), smoothstep(0.60, 0.66, a)); c *= 1.0 + 0.22 * k * (smoothstep(0.52, 0.6, A.a) - 0.5 * smoothstep(0.34, 0.26, A.a)); }
    else if (m == 6) { float gap = smoothstep(0.40, 0.26, A.a), some = 0.35 + 0.65 * smoothstep(0.38, 0.62, big.g); c *= mix(vec3(1.0), vec3(0.76, 0.73, 0.78), gap * some * smoothstep(24.0, 7.0, dist)); c *= 0.93 + 0.14 * smoothstep(0.45, 0.55, noise(vPos.xz * 0.9)); }
    else if (m == 9 || m == 16) { float k = noise(metre * 5.0) * 0.6 + noise(metre * 11.0) * 0.4; c *= mix(vec3(0.66, 0.84, 0.86), vec3(1.0), smoothstep(0.38, 0.44, k)); c = mix(c, c * vec3(1.30, 1.20, 0.95), smoothstep(0.58, 0.63, k)); }
    else if (m == 1 || m == 3 || m == 4) { float gap = smoothstep(0.34, 0.2, A.a), some = 0.25 + 0.75 * smoothstep(0.4, 0.6, noise(metre * 1.3 + 4.0)); c *= mix(vec3(1.0), vec3(0.62, 0.55, 0.66), gap * some * smoothstep(40.0, 10.0, dist)); c *= 0.94 + 0.12 * smoothstep(0.45, 0.55, noise(metre * vec2(1.1, 2.3))); }
    else if (m == 2) c *= mix(vec3(0.93, 0.92, 0.98), vec3(1.0), smoothstep(0.38, 0.5, noise(metre * 1.4) * 0.7 + noise(metre * 6.0) * 0.3)); else if (m == 13 || m == 17) c *= 0.86 + 0.28 * smoothstep(0.4, 0.55, A.a); else if (m == 12) c *= mix(vec3(0.78, 0.84, 0.98), vec3(1.0), smoothstep(0.42, 0.5, noise(metre * vec2(0.8, 1.6))));
    if (m == 21 && !pixel && !clay) { float a = atan(vLoc.x, vLoc.z), strand = noise(vec2(a * 14.0, 2.0)); c *= 0.86 + 0.2 * strand; float y1 = 1.735 + 0.012 * noise(vec2(a * 22.0, 5.0)); float tip = noise(vec2(a * 40.0, 8.0)); float band = smoothstep(0.022, 0.018, abs(vLoc.y - y1 - 0.02 * tip) / (0.2 + 1.1 * strand * tip)); c = mix(c, c * 1.35 + 0.012, band * 0.7) * mix(1.0, 0.72, smoothstep(0.72, 0.8, tip)); }   // light on some strands, dark between others
    if (m == 22 && vUv.x > 15.5 && vUv.x < 16.5 && vLon.z > 0.0) { float who = floor(vUv.y / 10.0), size1 = vUv.y - who * 10.0; c = face(c, vec2(vLoc.x / size1, 1.47 + (vLoc.y - 1.47) / size1), who, pixel); }
  }
  if (drawn && m != 12 && m != 14 && m != 15) { if (m == 5) through = 0.12; }
  else if (m == 5) { c *= vec3(0.5, 0.52, 0.5) + 0.5 * big.r; c = mix(c, c * vec3(1.3, 1.08, 0.66), smoothstep(0.5, 0.72, big.g) * 0.45); through = 0.12; }
  else if (m == 1) c *= 0.82 + 0.36 * big.g; else if (m == 2 || m == 3) c *= 0.88 + 0.24 * big.b; else if (m == 9 || m == 16) { c *= 0.85 + 0.35 * big.g; through = 0.45; }
  else if (m == 12) { c *= 0.85 + 0.4 * big.b; c = mix(c, vec3(0.78, 0.83, 0.9), smoothstep(24.0, 36.0, vPos.y + 14.0 * (big.b - 0.5)) * step(0.3, n.y)); }
  else if (m == 14) { metal = 1.0; rough = 0.2 + 0.3 * B.z; } else if (m == 15) { metal = 0.85; c = c * 1.7 + 0.035; }
  else if (m == 20) through = 0.05; else if (m == 21) { rough = 0.56; } else if (m == 22) { rough = 0.52; f0 = vec3(0.03); }
  else if (m == 0) rough = clay ? 0.6 : mix(0.45, 0.8, B.z);
  if (uAnim.z > 0.5 && uLimb.y > 0.1) {                            // woven, not poured: stripes, checks, an embroidered hem, patches; and darker towards the feet, so that the face carries
    if (m == 20 && uMore.x > 0.5) { float a = atan(vLoc.x, vLoc.z), y = vLoc.y, near = smoothstep(16.0, 7.0, dist); vec3 other = mix(uHair, uCloth.zxy, 0.35); other = pow(mix(other, vec3(0.92, 0.80, 0.55), 0.45), vec3(2.2)); float body = step(vUv.x, 0.5);
      if (uMore.x < 1.5) c *= mix(1.0, 0.66, body * near * smoothstep(0.36, 0.40, abs(fract(a * 3.82) - 0.5)));
      else if (uMore.x < 2.5) { float s = step(0.5, fract(a * 3.18)), t = step(0.5, fract(y * 9.0)); c *= 1.0 - near * (0.20 * s + 0.20 * t); c = mix(c, other, 0.5 * near * (1.0 - smoothstep(0.03, 0.05, abs(fract(y * 9.0 + 0.25) - 0.5))) ); }
      else if (uMore.x < 4.0) { float base = y - fract(uMore.x) - 0.045; float u = fract(a * 6.37), z = abs(u - 0.5) * 2.0; float in1 = step(0.0, base) * step(base, 0.075) * body, w = base / 0.075; float dia = step(abs(w - 0.5) * 2.0 + z, 0.8) - step(abs(w - 0.5) * 2.0 + z, 0.4); c = mix(c, other * 1.25, in1 * near * max(dia, step(0.9, abs(w - 0.5) * 2.0))); }
      else { vec2 q = vec2(a * 0.19, y); vec2 i = floor(q / 0.17); vec2 f = (fract(q / 0.17) - 0.5) * 0.17; float has = step(0.72, hash(i + uCloth.xy * 40.0)) * body; float r = max(abs(f.x), abs(f.y)); c = mix(c, mix(c * 0.6, other, 0.4), has * near * step(r, 0.052)); c = mix(c, vec3(0.75, 0.66, 0.5), has * near * step(r, 0.058) * step(0.050, r) * step(0.5, fract((f.x + f.y) * 60.0))); } }
    float up = smoothstep(0.05, 1.35, vLoc.y); c *= m == 22 ? vec3(1.0) : mix(vec3(0.60, 0.58, 0.68), vec3(1.08, 1.05, 1.0), up); }
  if (uStyle < 0.5 && uAnim.z > 0.5) { c /= 1.0 + 0.34 * c;           // linen in the sun keeps its folds
    if (m == 22 && uAnim.w > 1.5) { vec2 g = vec2(atan(vLoc.x, vLoc.z + 0.03) * 13.0, vLoc.y * 95.0); g.x += 0.5 * mod(floor(g.y), 2.0); c *= 0.66 + 0.42 * smoothstep(0.62, 0.25, length(fract(g) - vec2(0.5, 0.62))); }   // scales
    if (m == 22 && c.r > c.g * 1.08 && c.g > c.b * 0.95) { float y = dot(c, vec3(0.3, 0.59, 0.11)); c = mix(vec3(1.42, 0.92, 0.66) * y * 1.12, c * vec3(1.0, 0.93, 0.87), smoothstep(0.08, 0.40, y)); }   // dark skin is brown, not red
    if (m == 22 && vUv.x > 14.5 && vUv.x < 15.5) { vec2 q = vec2(abs(vLoc.x), vLoc.y); float red = 0.75 * smoothstep(0.034, 0.004, length((q - vec2(0.047, 1.578)) * vec2(1.0, 1.25))) + 0.8 * smoothstep(0.022, 0.004, length(q - vec2(0.0, 1.58))) + 0.6 * smoothstep(0.078, 0.09, q.x); c *= mix(vec3(1.0), vec3(1.06, 0.70, 0.64), min(red, 1.0) * 0.72); c *= 1.0 - 0.16 * smoothstep(0.024, 0.008, length((q - vec2(0.036, 1.612)) * vec2(0.8, 1.0))); } }
  if (m == 6 && !drawn) { c *= 0.8 + 0.4 * big.b;                            // rain stands in the hollows
    float low = smoothstep(0.62, 0.42, A.a) * 0.5 + smoothstep(0.5, 0.62, big.g + 0.1 * (big.b - 0.5)); float pool = clamp(low * smoothstep(0.02, 0.4, uWet) , 0.0, 1.0) * smoothstep(0.9, 0.99, n.y); pool *= smoothstep(0.42, 0.56, big.g + uWet * 0.12);
    c *= mix(1.0, 0.45, pool); rough = mix(rough * (1.0 - 0.45 * uWet), 0.05, pool); g = normalize(mix(g, n, pool * 0.96)); open = mix(open, 1.0, pool); mirror = pool; }
  if (m == 4 && !drawn && uInside > 0.5 && n.y > 0.9 && vPos.y < 0.1) { rough = 0.2 + 0.3 * B.z; mirror = 0.75; g = normalize(mix(g, n, 0.5)); }   // a waxed floor
  if (window) {                                                    // bars, and light behind them when someone is in
    vec2 f = fract(vUv * vec2(2.0, 3.0)); float bar = step(min(min(f.x, 1.0 - f.x) * 0.5, min(f.y, 1.0 - f.y) * 0.34), 0.035); vec3 warp = vec3(noise(vPos.xy * 5.0 + vPos.z * 5.0) - 0.5, noise(vPos.zy * 5.0 + 4.0) - 0.5, 0.0) * 0.05 * (1.0 - bar);
    if (m == 7) { float warm = 0.55 + 0.45 * noise(vUv * vec2(2.5, 2.0) + floor(vPos.xz)); warm *= 0.75 + 0.5 * smoothstep(0.0, 0.8, vUv.y); glow = c * c * warm * 3.4 * smoothstep(0.12, 0.7, uNight) * (1.0 - bar); }
    c = mix(vec3(0.03, 0.045, 0.06), vec3(0.10, 0.07, 0.045), bar); rough = mix(0.05, 0.7, bar); f0 = vec3(mix(0.09, 0.04, bar)); g = normalize(n + warp);
  } else if (m == 10) {                                            // water: small waves, what is above it, a path of light
    vec2 q = vPos.xz; float t = uTime; vec2 w = vec2(noise(q * 1.3 + vec2(t * 0.35, t * 0.2)) - noise(q * 1.3 + vec2(-t * 0.25, t * 0.3) + 5.0), noise(q * 2.1 + vec2(t * 0.3, -t * 0.4)) - noise(q * 2.1 - vec2(t * 0.2, t * 0.1) + 9.0)); w += 0.4 * vec2(noise(q * 6.0 + t) - 0.5, noise(q * 6.3 - t * 0.9) - 0.5);
    if (n.y > 0.5) { g = normalize(vec3(w.x * 0.13, 1.0, w.y * 0.13)); mirror = 1.0; } rough = 0.06; c *= 0.55; f0 = vec3(0.05); }
  else if (m == 11) glow = c * (0.5 + 5.0 * uNight);
  if (toy || drawn) { if (m == 21 || m == 22 || m == 20) rough = toy ? 0.3 : 0.9; if (m == 6) mirror *= 0.5; }
  if (uInside < 0.5 && uAnim.z < 0.5 && m < 20 && !window && m != 10 && m != 11) {   // the season lies on everything
    if (uSky.w > 0.0 && (m == 9 || m == 5)) { float l = dot(c, vec3(0.3, 0.59, 0.11)), k = noise(vPos.xz * 0.16 + 3.0), warm = smoothstep(0.9, 1.7, vCol.g / max(vCol.b, 0.02)); vec3 leaf = mix(vec3(2.3, 0.62, 0.16), vec3(1.95, 1.12, 0.20), smoothstep(0.35, 0.65, k)); c = mix(c, l * (m == 9 ? leaf : vec3(1.35, 1.08, 0.42)), uSky.w * (m == 9 ? 0.92 * warm : 0.45)); }
    if (uSky.y > 0.0) c *= 1.0 - 0.22 * uSky.y * smoothstep(-0.2, 0.6, n.y);
    float some = noise(vPos.xz * 1.1) * 0.6 + noise(vPos.xz * 3.7) * 0.4, lie = uSky.x * smoothstep(0.50, 0.66, n.y + (some - 0.5) * 0.5 * smoothstep(0.5, 0.75, n.y)); if (m == 6) lie *= 0.10 + 0.90 * smoothstep(0.44, 0.78, noise(vPos.xz * 0.45 + 9.0) * 0.72 + noise(vPos.xz * 1.9 + 2.0) * 0.30 + (0.42 - A.a) * 0.45);   // trodden away where people walk
    if (drawn) lie = smoothstep(0.45, 0.55, lie) * uSky.x;
    if (lie > 0.0) { c = mix(c, vec3(0.74, 0.79, 0.88) * (0.95 + 0.1 * some), lie); g = normalize(mix(g, n, lie * 0.75)); rough = mix(rough, 0.75, lie); metal *= 1.0 - lie; mirror *= 1.0 - lie; open = mix(open, 1.0, lie * 0.6); } }
  // ---- the light
  f0 = mix(f0, c, metal); vec3 dif = c * (1.0 - metal); float a2 = max(rough * rough, 0.004); a2 *= a2; float nv = max(dot(g, v), 0.02);
  float raw = dot(g, uSunDir), ndl = max(raw, 0.0), back = max(-dot(n, uSunDir), 0.0); float sh = (ndl > 0.0 && dot(n, uSunDir) > -0.1) || through > 0.0 ? shadow(max(ndl, 0.2)) : 0.0;
  float low = wall > 0.5 && n.y < 0.5 ? mix(0.6, 1.0, smoothstep(0.0, 1.3, vPos.y)) : 1.0;   // darker where a wall meets the ground
  vec3 light = uSunCol * (ndl + through * (back + 0.25 * pow(max(dot(-v, uSunDir), 0.0), 3.0))) * sh + mix(uBounce, uAmbient, g.y * 0.5 + 0.5) * open * low, spec = vec3(0.0); if (m == 22 && !drawn) light += uSunCol * mix(vec3(0.07, 0.05, 0.04), vec3(0.20, 0.07, 0.04), smoothstep(0.06, 0.3, dif.g)) * smoothstep(-0.35, 0.1, raw) * smoothstep(0.55, 0.1, raw);   // light that goes a little way into the skin
 
  if (drawn && m != 10) {                                         // painted: light, shade and nothing between
    float bump = m == 9 || m == 16 ? (noise(metre * 4.0) - 0.5) * 0.7 : 0.0; float on = pixel ? clamp(floor((raw + bump * 0.6) * sh * 2.4 + 0.45 + by * 0.04) / 2.0, 0.0, 1.0) : smoothstep(0.12, 0.17, (raw + bump) * sh); on = mix(on, 0.42, 0.75 * clamp(max(uSky.y, uSky.z * 0.75) * 1.2, 0.0, 1.0)); if (m >= 20 && !pixel) {                                       // the edge of the shade follows the hand, and is hatched
      float edge = raw * sh + (noise(vLoc.xy * 26.0 + vLoc.z * 9.0) - 0.5) * 0.13; on = smoothstep(0.03, 0.06, edge); float fine = smoothstep(9.0, 4.0, dist);
      float hatch = smoothstep(0.30, 0.20, abs(fract((vLoc.x * 0.8 + vLoc.z * 0.5 + vLoc.y) * 62.0 + noise(vLoc.xy * 20.0) * 0.8) - 0.5)); on *= 1.0 - 0.55 * hatch * fine * smoothstep(0.26, 0.12, edge) * step(vUv.x, 15.5);
    }
    vec3 cool = mix(uBounce, uAmbient, pixel ? 0.65 + 0.35 * floor(g.y * 1.5 + 0.5) / 1.5 : 0.75); light = uSunCol * on * 0.72 + cool * low * mix(pixel ? vec3(0.92, 0.94, 1.16) : vec3(0.98, 0.94, 1.12), vec3(1.0), on) * 1.2; if (anime) light = mix(light, vec3(dot(light, vec3(0.3, 0.59, 0.11))), on * 0.45); if (anime) light += uSunCol * 0.22 * smoothstep(0.72, 0.78, 1.0 - nv) * (m >= 20 ? 1.0 : 0.0) * (0.35 + 0.65 * on); ndl = on; }
  float vk = rough * 0.5 + 0.02; vec3 hv = normalize(uSunDir + v); float nh = max(dot(g, hv), 0.0); float dd = nh * nh * (a2 - 1.0) + 1.0; float fr = pow(1.0 - max(dot(hv, v), 0.0), 5.0);
  if (uPass < 0.5) spec += uSunCol * sh * ndl * min(a2 / (dd * dd), 60.0) * 0.25 / ((nv * (1.0 - vk) + vk) * (ndl * (1.0 - vk) + vk)) * (f0 + (1.0 - f0) * fr);
  for (int i = 0; i < 10; i++) { vec3 l = uLampPos[i].xyz - vPos; float d2 = dot(l, l); float r = uLampPos[i].w; if (d2 < r * r) { float k = 1.0 - d2 / (r * r); l *= inversesqrt(d2); vec3 e = uLampCol[i] * k * k / (1.0 + d2 * 0.09); float nl = max(dot(g, l), 0.0); if (drawn) { nl = 0.35 + 0.65 * smoothstep(0.2, 0.27, nl); if (pixel) e = uLampCol[i] * floor(k * k / (1.0 + d2 * 0.09) * 7.0 + 0.5 + by * 0.3) / 7.0; } light += e * (0.3 + 0.7 * nl) * mix(open, 1.0, 0.5);
    if (uPass < 0.5) { float q = max(dot(g, normalize(l + v)), 0.0); float t = q * q * (a2 - 1.0) + 1.0; spec += e * nl * min(a2 / (t * t), 24.0) * 0.25 / (nv * (1.0 - vk) + vk) * f0 * 1.6; } } }
  vec3 r = reflect(-v, g); vec2 ab = vec2(-1.04, 1.04) * (min((1.0 - rough) * (1.0 - rough), exp2(-9.28 * nv)) * (1.0 - rough) + 0.0425 - 0.0275 * rough) + vec2(rough * -0.572 + 1.022, rough * 0.022 - 0.04); ab = max(ab, 0.0);
  if (drawn && m != 10 && !window) { spec *= 0.0; ab *= 0.3; }
  vec3 seen = around(r, rough) * mix(open * low, 1.0, 0.3);
  if (mirror > 0.0 && uSize.z > 0.5 && abs(vPos.y - uMirrorY) < 0.14) {
    vec2 q = gl_FragCoord.xy * uSize.xy + g.xz * vec2(0.55, 0.35) * (m == 10 ? 0.45 : 0.16); float s = rough * 0.045; vec4 p = texture(uMirror, q) * 0.4 + 0.15 * (texture(uMirror, q + vec2(s, s * 0.4)) + texture(uMirror, q - vec2(s, s * 0.4)) + texture(uMirror, q + vec2(-s * 0.3, s * 1.4)) + texture(uMirror, q - vec2(-s * 0.3, s * 1.4)));
    seen = mix(seen, seen * (1.0 - p.a) + p.rgb, mirror); }
  if (pixel && m == 10) { vec2 q = floor(vPos.xz * vec2(5.0, 12.0)); float a = hash(vec2(floor(q.x / 5.0 + hash(vec2(q.y, 1.0)) * 5.0 + floor(uTime * 3.0) * 0.2), q.y)); dif = shade(dif, a > 0.93 ? 2.6 : a > 0.8 ? 0.9 : a < 0.2 ? -0.7 : 0.0); spec *= 0.0; }
  float gloss = m == 10 ? 0.1 + 0.9 * pow(1.0 - nv, 4.0) : 0.0;
  vec3 col = m == 10 ? mix(dif * light, seen, gloss) + min(spec, vec3(14.0)) : dif * light + spec + seen * (f0 * ab.x + ab.y + (mirror > 0.5 ? (1.0 - f0) * pow(1.0 - nv, 5.0) * 0.5 + 0.05 : vec3(0.0))); col += glow;
  float fog = 1.0 - exp(-pow(dist * uFog, 1.6)); vec3 dir = -v; dir.y = max(dir.y, 0.02); col = mix(col, heaven(normalize(dir)), fog * 0.92);
  float id = 1.0; if (anime && uPass < 0.5) { id = m >= 20 || uAnim.z > 0.5 ? 0.10 + 0.40 * hash(vec2(floor(min(vUv.x, 10.0) + 0.5) + 1.0, float(m) + (m >= 20 ? 0.0 : floor(dot(vCol, vec3(5.0, 9.0, 3.0)))))) : 0.60 + 0.38 * hash(vec2(float(m) + 3.0, (m == 9 || m == 16 || m == 5 ? 0.0 : dot(floor(n * 1.5 + 0.5), vec3(1.0, 5.0, 11.0))) + (m == 9 || m == 11 ? 0.0 : floor(dot(vCol, vec3(4.0, 7.0, 3.0)))))); }   // what belongs together, for the ink
  frag = out4(col, id);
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
in vec3 vDir; uniform float uTime, uStyle; uniform vec4 uSky; out vec4 frag;
""" + NOISE + SKY_FN + """
float ring(vec2 p, float per) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f); vec2 a = vec2(mod(i.x, per), i.y), b = vec2(mod(i.x + 1.0, per), i.y); return mix(mix(hash(a), hash(b), f.x), mix(hash(a + vec2(0, 1)), hash(b + vec2(0, 1)), f.x), f.y); }
/** Round lumps, 1 in the middle of one; the direction to its middle in yz. */
vec3 lump(vec2 p, float per) { vec2 i = floor(p), f = fract(p); float best = 0.0; vec2 to = vec2(0.0); for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) { vec2 g = vec2(x, y), c = vec2(mod(i.x + g.x, per), i.y + g.y); vec2 d = g + 0.5 + 0.7 * (vec2(hash(c), hash(c + 31.0)) - 0.5) - f; float k = 1.0 - length(d) / (0.62 + 0.4 * hash(c + 7.0)); if (k > best) { best = k; to = d; } } return vec3(best, to); }
/** Banks of cloud, one behind the other, heaped up from a flat foot: how much, and how much light in y. */
vec2 heap(vec3 d) {
  float az = atan(d.x, d.z) / 6.2832 + 0.5 + uTime * 0.0004, el = d.y; vec2 o = vec2(0.0);
  for (int i = 0; i < 2; i++) { float k = float(i), per = 9.0 - k * 2.0, foot = 0.05 + k * 0.27; float x = fract(az + k * 0.37) * per; float h = smoothstep(0.50, 0.92, ring(vec2(x, k * 7.0 + 2.0), per)) * (0.34 - 0.05 * k);
    bool band = i > 0; vec3 a = lump(band ? vec2(x * 4.0, el * 24.0) : vec2(x * 9.0, el * 13.0), per * (band ? 4.0 : 9.0)), b = lump(band ? vec2(x * 9.0, el * 60.0) : vec2(x * 22.0, el * 32.0), per * (band ? 9.0 : 22.0)); if (band) h *= 0.62;   // heaps below, flat bands above
     float up = (el - foot) / max(h * 1.3, 0.05); float edge = h * (0.45 + 0.85 * a.x + 0.3 * b.x) - (el - foot); float in1 = smoothstep(0.0, uStyle > 2.5 ? 0.002 : 0.007, edge) * smoothstep(-0.012, 0.0, el - foot + 0.02 * (a.x - 0.5)) * smoothstep(0.0, 0.03, h);
    float lit = clamp((band ? 0.30 : 0.10) + up * 0.62 + (band ? 0.12 : 0.55) * smoothstep(0.0, 0.7, a.x) + 0.18 * (b.x - 0.4), 0.0, 1.0); o = mix(o, vec2(1.0, lit), in1 * (o.x > 0.5 ? 0.0 : 1.0)); }
  return o;
}
void main() {
  vec3 d = normalize(vDir); vec3 c = heaven(d); float s = dot(d, uSunDir);
  float open = 1.0 - clamp(max(uSky.y, uSky.z) * 1.6, 0.0, 1.0);
  if (uNight > 0.3 && d.y > 0.0 && open > 0.0) { vec2 g = d.xz / (d.y + 0.35) * 46.0; vec2 i = floor(g); float h = hash(i); vec2 o = fract(g) - 0.5 - (vec2(hash(i + 3.0), hash(i + 9.0)) - 0.5) * 0.7; c += step(0.93, h) * smoothstep(0.09, 0.0, length(o)) * (0.5 + 0.5 * sin(uTime * 2.0 + h * 90.0)) * smoothstep(0.3, 0.9, uNight) * smoothstep(0.0, 0.25, d.y) * open; }
  if (open <= 0.0) ; else if (uNight < 0.6) c += uSunCol * smoothstep(0.9990, 0.9996, s) * 7.0;
  else { float r = smoothstep(0.9985, 0.9988, s); c = mix(c, vec3(0.9, 0.93, 0.98) * (0.72 + 0.3 * noise(d.xy * 90.0)), r); }
  if (uStyle > 1.5) {                                             // a painted sky: deeper above, clear clouds
    bool px = uStyle > 2.5; float day = 1.0 - smoothstep(0.35, 0.8, uNight), by = bayer(gl_FragCoord.xy) - 0.5; float h = clamp(d.y, 0.0, 1.0); if (px) h = clamp(floor(h * 13.0 + 0.5 + by) / 13.0, 0.0, 1.0);
    vec3 top = uZenith * mix(vec3(1.0), px ? vec3(0.42, 0.8, 1.35) : vec3(0.58, 0.86, 1.12), day); vec3 base = mix(uHorizon * mix(vec3(1.0), vec3(0.86, 1.02, 1.12), day), top, pow(h, 0.62)); vec3 extra = max(c - heaven(d), 0.0); c = base + extra + uSunCol * pow(max(s, 0.0), 40.0) * 0.12;
    vec2 k = heap(d); float l = px ? floor(k.y * 3.0 + 0.5 + by * 0.7) / 3.0 : mix(smoothstep(0.30, 0.42, k.y) * 0.5 + smoothstep(0.62, 0.72, k.y) * 0.5, k.y, 0.35);
    vec3 dark = mix(uZenith, uHorizon, 0.62) * mix(vec3(0.8), vec3(0.95, 0.98, 1.12), day), light = mix(uHorizon * 1.15 + uSunCol * 0.12, vec3(1.02, 1.0, 0.98) * 1.05, day * 0.75); c = mix(c, mix(dark, light, l), k.x * 0.97);
  } else if (d.y > 0.01) { vec2 q = d.xz / (d.y + 0.14) * 1.15 + uTime * 0.006; float k = smoothstep(0.52, 0.78, fbm(q)) * smoothstep(0.01, 0.2, d.y); float lit = smoothstep(0.3, 0.8, fbm(q + uSunDir.xz * 0.16)); vec3 cl = mix(uHorizon * 0.9 + uSunCol * 0.24, uHorizon * 0.62 + uZenith * 0.2, lit); c = mix(c, cl, k * 0.85); }
  if (uStyle > 1.5) { float l = 0.5 + 0.5 * noise(d.xz / (max(d.y, 0.0) + 0.25) * 2.2 + uTime * 0.01); if (uStyle > 2.5) l = floor(l * 6.0 + 0.5) / 6.0; else l = mix(l, smoothstep(0.70, 0.76, l), 0.5); c = mix(c, heaven(d) * mix(0.84, 1.12, l), (1.0 - open) * 0.92); }   // drawn clouds close up when it rains
  frag = out4(c, 1.0);
}
"""

    /** Lantern halos, chimney smoke, flames, fireflies: small squares that always face you. */
    const val SPRITE_V = """#version 300 es
precision highp float;
layout(location=0) in vec3 aPos; layout(location=1) in vec3 aNor; layout(location=2) in vec3 aCol; layout(location=3) in vec2 aUv; layout(location=4) in float aMat;
uniform mat4 uVP; uniform vec4 uRight, uUp, uSky; uniform vec3 uEye; uniform float uTime, uNight, uStyle, uFall;
out vec2 vUv; out vec4 vCol; flat out float vKind;
void main() {
  if (aMat > 3.5) {                                                // what falls from the sky: a box of it goes along with the camera
    bool rain = aMat < 4.5; float some = rain ? uSky.y : uSky.z; vUv = aUv; vKind = aMat; if (aNor.x > some) { gl_Position = vec4(2.0, 2.0, 2.0, 1.0); vCol = vec4(0.0); return; }
    vec3 box = vec3(15.0, 9.0, 15.0), way = rain ? vec3(1.6, -15.0 - 4.0 * aNor.y, 0.6) : vec3(0.35, (uFall > 0.5 ? -0.45 : -1.0) - 0.5 * aNor.y, 0.2); vec3 q = aPos * box + way * uTime; if (!rain) q += vec3(sin(uTime * 0.9 + aNor.x * 60.0), 0.0, cos(uTime * 0.7 + aNor.x * 90.0)) * 0.35;
    q = mod(q - uEye + box * 0.5, box) - box * 0.5 + uEye; float d = distance(q, uEye), dot1 = uStyle > 2.5 ? 2.6 : 1.0; float a = smoothstep(0.7, 2.0, d) * smoothstep(7.5, 6.0, d);
    q += rain ? uRight.xyz * aUv.x * 0.0055 * dot1 * (0.6 + 0.16 * d) + normalize(way) * aUv.y * 0.34 : (uRight.xyz * aUv.x + uUp.xyz * aUv.y) * (0.016 + 0.024 * aNor.y) * mix(1.0, dot1, 0.6);
    float dark = mix(1.0, 0.30, uNight); vCol = vec4((rain ? vec3(0.62, 0.70, 0.80) : uFall > 0.5 ? vec3(0.34, 0.31, 0.29) : vec3(0.95, 0.97, 1.0)) * dark, a * (rain ? (uStyle > 1.5 ? 0.75 : 0.42) : 0.95)); gl_Position = uVP * vec4(q, 1.0); return; }
  float seed = aNor.x, size = aNor.y; vec3 p = aPos; float a = 1.0;
  if (aMat < 0.5) a = 0.3 * smoothstep(0.15, 0.8, uNight) * (0.94 + 0.06 * sin(uTime * 9.0 + seed * 40.0));
  else if (aMat < 1.5) { float q = fract(uTime * 0.09 + seed); p += vec3(sin(q * 5.0 + seed * 9.0) * 0.4 + q * 1.6, q * 6.0, q * 0.5); size *= 0.35 + q * 1.5; a = 0.34 * smoothstep(0.0, 0.12, q) * (1.0 - q); }
  else if (aMat < 2.5) { size *= 0.85 + 0.25 * sin(uTime * 11.0 + seed * 30.0); p.x += sin(uTime * 7.0 + seed * 20.0) * 0.04; }
  else if (aMat < 2.9) {                                           // a rocket: up, then a ball of sparks that sinks and goes out
    float t = uTime * 0.21 + aNor.z, q = fract(t), b = (q - 0.22) / 0.62, turn = fract(floor(t) * 0.37); a = smoothstep(0.35, 0.75, uNight);
    if (b < 0.0) { p.y -= 18.0 * pow(1.0 - q / 0.22, 2.0) + seed * 1.8; a *= 0.5 * step(seed, 0.12); size *= 0.8; }
    else { float w = seed * 91.0 + turn * 6.0, y = fract(seed * 37.0) * 2.0 - 1.0; vec3 way = vec3(cos(w) * sqrt(1.0 - y * y), y, sin(w) * sqrt(1.0 - y * y)); p += way * 11.0 * (0.8 + 0.4 * turn) * (0.4 + 0.6 * sqrt(fract(seed * 57.0))) * (1.0 - exp(-5.0 * b)); p.y -= 5.0 * b * b; a *= b > 1.0 ? 0.0 : min(1.0, 0.12 + b * 6.0) * pow(1.0 - b, 1.2) * (0.7 + 0.3 * sin(uTime * 18.0 + seed * 200.0)); size *= 1.15 - 0.6 * b; } }
  else { p += vec3(sin(uTime * 0.5 + seed * 40.0) * 1.8, sin(uTime * 0.8 + seed * 70.0) * 0.6, cos(uTime * 0.4 + seed * 55.0) * 1.8); a = smoothstep(0.45, 0.9, uNight) * max(0.0, sin(uTime * 1.6 + seed * 80.0)); }
  p += (uRight.xyz * aUv.x + uUp.xyz * aUv.y) * size; vUv = aUv; vCol = vec4(aCol, a); vKind = aMat; gl_Position = uVP * vec4(p, 1.0);
}
"""
    const val SPRITE_F = """#version 300 es
precision highp float;
in vec2 vUv; in vec4 vCol; flat in float vKind; uniform float uNight, uHdr; out vec4 frag;
void main() {
  if (vCol.a < 0.004) discard; if (vKind > 3.5) { float s = vKind < 4.5 ? (1.0 - abs(vUv.x)) * (1.0 - vUv.y * vUv.y) : smoothstep(1.0, 0.55, length(vUv)); s *= vCol.a; frag = vec4(vCol.rgb * s, s); return; }
  float r = length(vUv); if (r > 1.0) discard; float k = 1.0 - r;
  if (vKind > 0.5 && vKind < 1.5) { float a = vCol.a * k * k * (1.6 - 0.7 * sin(vUv.x * 5.0 + vCol.a * 30.0) * sin(vUv.y * 4.0)); a = clamp(a, 0.0, 1.0); frag = vec4(vCol.rgb * mix(1.0, 0.22, uNight) * a, a); }
  else if (vKind > 1.5 && vKind < 2.5) { float w = 0.62 - vUv.y * 0.42; float f = smoothstep(w, w * 0.2, abs(vUv.x)) * smoothstep(1.0, 0.1, r); frag = vec4(mix(vCol.rgb, vec3(1.0, 0.92, 0.6), f) * f * (uHdr > 0.5 ? vec3(4.2, 3.0, 1.7) : vec3(1.0)), f * 0.6); }
  else frag = vec4(vCol.rgb * k * k * vCol.a * (uHdr > 0.5 && vKind > 2.5 ? 6.0 : 1.0), 0.0);
}
"""

    /** Light in the air, at half the size: mist and dust that the sun and the lanterns shine through, thinned by what stands in the light. Alpha: how much of the scene is left, darker in corners. */
    const val AIR_F = """#version 300 es
precision highp float; precision highp sampler2DShadow;
in vec2 vUv; uniform highp sampler2D uDepth; uniform sampler2DShadow uShadow; uniform mat4 uLightVP; uniform vec3 uEye; uniform vec4 uRight, uUp, uFront, uMist, uSize; uniform float uTime, uInside;
uniform vec4 uLampPos[10]; uniform vec3 uLampCol[10]; out vec4 frag;
""" + NOISE + SKY_FN + """
float deep(vec2 uv) { float d = texture(uDepth, uv).r * 2.0 - 1.0; return 259.2 / (720.18 - d * 719.82); }
vec3 ray(vec2 uv) { vec2 p = uv * 2.0 - 1.0; return uFront.xyz + uRight.xyz * p.x * uRight.w + uUp.xyz * p.y * uUp.w; }
/** The middle of the depth pixel nearest to uv: depth and direction must belong to the same point, or flat ground gets stripes. */
vec2 mid(vec2 uv) { vec2 s = vec2(textureSize(uDepth, 0)); return (floor(uv * s + 0.001) + 0.5) / s; }
void main() {
  vec2 here = mid(vUv); float z = deep(here); vec3 d = ray(here); float l = length(d); vec3 w = d / l; float grain = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))); float end = min(z * l, uMist.z);
  // Corners: how much of the neighbourhood is in front of this point.
  float ao = 0.0; if (z < 60.0) { vec3 P = uEye + d * z; vec3 N = normalize(cross(dFdx(P), dFdy(P))); if (dot(N, w) > 0.0) N = -N; float r = 0.55 / z * 0.8;
    for (int i = 0; i < 10; i++) { float a = (float(i) + grain) * 2.4, q = (float(i) + 0.5) / 10.0; vec2 o = mid(here + vec2(cos(a) * uSize.x / uSize.y, sin(a)) * r * q); vec3 S = uEye + ray(o) * deep(o) - P; float t = length(S); ao += max(0.0, dot(S, N) / (t + 0.02) - 0.12) * smoothstep(1.1, 0.25, t); } ao = clamp(ao * 0.17, 0.0, 0.62); }
  float s = max(dot(w, uSunDir), 0.0); float phase = 0.10 + 0.55 * pow(s, 6.0) + 1.6 * pow(s, 40.0); vec3 sum = vec3(0.0); float left = 1.0; const float N = 16.0; float step1 = end / N; vec3 sky = mix(uHorizon, uZenith, 0.3) * (uInside > 0.5 ? 0.12 : 0.3);
  for (float i = 0.0; i < N; i++) { float t = (i + grain) * step1; vec3 p = uEye + w * t; float k = uMist.x * exp(-max(p.y, 0.0) * uMist.y) * (0.55 + 0.9 * noise(p.xz * 0.16 + vec2(uTime * 0.05, p.y * 0.3 - uTime * 0.02)));
    vec3 q = (uLightVP * vec4(p, 1.0)).xyz * 0.5 + 0.5; float sun = q.x < 0.01 || q.y < 0.01 || q.x > 0.99 || q.y > 0.99 ? (uInside > 0.5 ? 0.0 : 1.0) : texture(uShadow, vec3(q.xy, q.z - 0.0006)); float cut = exp(-k * step1); sum += left * (1.0 - cut) * (uSunCol * sun * phase * uMist.w + sky); left *= cut; }
  for (int i = 0; i < 10; i++) { vec3 o = uEye - uLampPos[i].xyz; float b = dot(w, o), c = sqrt(max(dot(o, o) - b * b, 0.02)); float I = (atan((min(z * l, 80.0) + b) / c) - atan(b / c)) / c; sum += uLampCol[i] * I * uMist.x * 0.55 * smoothstep(3.0, 0.0, c * 0.8) * smoothstep(0.1, 0.6, uNight + uInside); }
  frag = vec4(sum, left * (1.0 - ao));
}
"""
    /** Halves a picture; the first time ([uFirst]) only what is brighter than white stays. */
    const val DOWN_F = """#version 300 es
precision highp float;
in vec2 vUv; uniform sampler2D uTex; uniform vec4 uSize; uniform float uFirst; out vec4 frag;
vec3 get(vec2 o) { vec3 c = texture(uTex, vUv + o * uSize.xy).rgb; if (uFirst > 0.5) { float b = max(c.r, max(c.g, c.b)); c *= smoothstep(1.25, 3.2, b); c = min(c, vec3(9.0)); c /= 1.0 + 0.08 * b; } return c; }
void main() { frag = vec4(get(vec2(0.0)) * 0.25 + 0.125 * (get(vec2(1.0, 1.0)) + get(vec2(-1.0, 1.0)) + get(vec2(1.0, -1.0)) + get(vec2(-1.0, -1.0))) + 0.0625 * (get(vec2(2.0, 0.0)) + get(vec2(-2.0, 0.0)) + get(vec2(0.0, 2.0)) + get(vec2(0.0, -2.0))), 1.0); }
"""
    const val UP_F = """#version 300 es
precision highp float;
in vec2 vUv; uniform sampler2D uTex; uniform vec4 uSize; out vec4 frag;
void main() { vec2 o = uSize.xy; vec3 c = texture(uTex, vUv).rgb * 4.0; for (int i = 0; i < 4; i++) { vec2 q = i == 0 ? vec2(1.0, 0.0) : i == 1 ? vec2(-1.0, 0.0) : i == 2 ? vec2(0.0, 1.0) : vec2(0.0, -1.0); c += texture(uTex, vUv + q * o).rgb * 2.0; c += texture(uTex, vUv + vec2(q.x - q.y, q.x + q.y) * o).rgb; } frag = vec4(c / 16.0, 1.0); }
"""
    /** Puts it together: the air over the scene, the glow, exposure, then the colours of the hour: [uShade] tints the shadows, [uShine] the lights, [uMood] is saturation, contrast, dark edges, glow. */
    const val FINAL_F = """#version 300 es
precision highp float;
in vec2 vUv; uniform highp sampler2D uDepth; uniform sampler2D uTex, uAir, uGlow; uniform float uStyle, uTime; uniform vec4 uSize, uMood; uniform vec3 uShade, uShine; out vec4 frag;
""" + NOISE + """
/** The background as a brush lays it down: of four neighbourhoods the calmest one. */
vec3 brush(vec2 uv, vec2 o, float a) {
  vec3 best = vec3(0.0); float calm = 1e9; float c = cos(a), s = sin(a); for (int k = 0; k < 4; k++) { vec2 d = k == 0 ? vec2(1.0, 0.45) : k == 1 ? vec2(-0.45, 1.0) : k == 2 ? vec2(-1.0, -0.45) : vec2(0.45, -1.0); d = vec2(c * d.x - s * d.y, s * d.x + c * d.y); vec2 q = vec2(-d.y, d.x) * 0.5; vec3 m = vec3(0.0), n = vec3(0.0);
    for (int i = 0; i < 5; i++) { vec2 p = i == 0 ? d * 0.15 : i == 1 ? d * 0.6 + q : i == 2 ? d * 0.6 - q : i == 3 ? d * 1.1 : d * 1.1 + q; vec3 t = min(texture(uTex, uv + p * o).rgb, vec3(3.0)); m += t; n += t * t; } m /= 5.0; n = abs(n / 5.0 - m * m); float v = n.r + n.g + n.b; if (v < calm) { calm = v; best = m; } }
  return best;
}
float deep(vec2 uv) { float d = texture(uDepth, uv).r * 2.0 - 1.0; return 259.2 / (720.18 - d * 719.82); }
/** 1 where something ends in front of what lies further back, on the nearer side. */
float line(vec2 uv, vec2 o, float a, float b) { float d = deep(uv); float m = max(max(deep(uv - vec2(o.x, 0.0)), deep(uv + vec2(o.x, 0.0))), max(deep(uv + vec2(0.0, o.y)), deep(uv - vec2(0.0, o.y)))); return smoothstep(a, b, (m - d) / d) * smoothstep(75.0, 20.0, d); }
void main() {
  vec2 vUv = vUv; bool drawn = uStyle > 1.5 && uStyle < 2.5, pixels = uStyle > 2.5; vec2 size = vec2(textureSize(uTex, 0)), cell = floor(vUv * size); if (pixels) vUv = (cell + 0.5) / size;
  vec4 t0 = texture(uTex, vUv); vec3 c = t0.rgb; vec4 a = vec4(0.0); float px = size.y / 1000.0, beat = floor(uTime * 6.0); vec2 hand = vec2(0.0);
  if (drawn) { vec2 g = vUv * size / px; hand = (vec2(noise(g / 17.0 + beat * 3.7), noise(g / 17.0 + 40.0 + beat * 2.3)) - 0.5) * 2.4 * px / size; bool person = t0.a < 0.55; vec2 loose = hand * (person ? 0.25 : 1.0);   // paint does not keep quite to the line
    if (person) c = texture(uTex, vUv + loose).rgb; else c = brush(vUv + loose, vec2(3.4 * px) / size, noise(g / 46.0) * 6.28); }
   if (pixels) { a = texture(uAir, vUv); a.a = 1.0; a.rgb *= 0.7; } else { for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) a += texture(uAir, vUv + (vec2(x, y) - 1.5) * uSize.xy * 1.0); a /= 16.0; if (drawn) a.a = mix(a.a, 1.0, 0.65); }
  c = c * a.a + a.rgb + texture(uGlow, vUv).rgb * uMood.w * (pixels ? 0.55 : 1.0);
  if (drawn || pixels) { c = min(c * 0.92, vec3(2.5)); c = c / (1.0 + 0.16 * c * c); } else { c *= 0.86; c = (c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14); }
  c = pow(clamp(c, 0.0, 1.0), vec3(1.0 / 2.2)); float y = dot(c, vec3(0.3, 0.59, 0.11));
  c = mix(vec3(y), c, uMood.x); c += (uShade - 0.5) * 0.3 * (1.0 - smoothstep(0.0, 0.55, y)) + (uShine - 0.5) * 0.24 * smoothstep(0.35, 1.0, y); c = mix(c, c * c * (3.0 - 2.0 * c), uMood.y);
  if (drawn) {                                                     // ink, drawn anew six times a second: thicker, thinner, now and then lifted
    vec2 g = vUv * size / px, w = vUv + hand; float press = noise(g / 38.0 + 11.0), d = deep(w); vec2 o = (0.65 + 1.15 * press) * max(px, 0.8) / size; float far = smoothstep(40.0, 9.0, d);
    float k = 0.5 * (line(w + o * 0.3, o, 0.05, 0.12) + line(w - o * 0.3, o, 0.05, 0.12)); float b = texture(uTex, w).a; vec2 q = o * 0.8; float m = max(max(abs(texture(uTex, w + vec2(q.x, 0.0)).a - b), abs(texture(uTex, w - vec2(q.x, 0.0)).a - b)), max(abs(texture(uTex, w + vec2(0.0, q.y)).a - b), abs(texture(uTex, w - vec2(0.0, q.y)).a - b)));
    k = max(k, smoothstep(0.012, 0.05, m) * far * (b < 0.55 ? 0.85 : 0.62)); k *= smoothstep(0.12, 0.30, press) * 0.35 + 0.65; k *= 0.80 + 0.35 * noise(g * 0.9);
    float wash = noise(g / 90.0) * 0.6 + noise(g / 31.0) * 0.4, grain = noise(g * 0.55) * 0.6 + hash(floor(g * 1.1)) * 0.4; float world = b < 0.55 ? 0.35 : 1.0;
    c = clamp(mix(vec3(dot(c, vec3(0.3, 0.59, 0.11))), c, 0.99) * 0.955 + vec3(0.030, 0.027, 0.026), 0.0, 1.0); c *= 1.0 + world * 0.11 * (wash - 0.5) + 0.055 * (grain - 0.5); c = mix(c, c * c * vec3(0.30, 0.24, 0.27) + vec3(0.03, 0.02, 0.03), clamp(k, 0.0, 1.0) * 0.92); }
  if (pixels) { c = mix(c, c * c * vec3(0.62, 0.50, 0.72), line(vUv, 1.0 / size, 0.05, 0.09) * 0.88); ivec2 i = ivec2(cell) & 3; int k = i.x ^ i.y; float bayer = float(((k & 1) << 3) | ((i.y & 1) << 2) | (k & 2) | ((i.y & 2) >> 1)) / 16.0 - 0.47; float l = dot(c, vec3(0.3, 0.59, 0.11)); c = mix(vec3(l), c, 1.12); c *= (floor(l * 20.0 + 0.5 + bayer * 0.04) / 20.0 + 0.004) / max(l, 0.02); }
  vec2 q = vUv - 0.5; c *= 1.0 - uMood.z * (drawn || pixels ? 0.5 : 1.0) * smoothstep(0.32, 0.86, length(q * vec2(0.9, 1.0))); if (!pixels) c += (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 170.0;
  frag = vec4(c, 1.0);
}
"""
    /** Everything there is to compile, by name. */
    val ALL = mapOf("shadow" to (SHADOW_V to SHADOW_F), "town" to (TOWN_V to TOWN_F), "sky" to (SKY_V to SKY_F), "sprite" to (SPRITE_V to SPRITE_F), "bake" to (BAKE_V to BAKE_F), "air" to (BAKE_V to AIR_F), "down" to (BAKE_V to DOWN_F), "up" to (BAKE_V to UP_F), "final" to (BAKE_V to FINAL_F))
}
