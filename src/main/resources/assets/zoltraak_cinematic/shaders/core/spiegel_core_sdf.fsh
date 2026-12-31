#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Full Raymarched SDF Core Shader v3 (Studio MADHOUSE / MC 26.4-Ready Contract) for Spiegel.
// Architecture:
//   - Two-Layer Depth-True Split Quad controlled by QuadUp.w (passMode, uniform per draw -> 0 divergence):
//     * Pass A (passMode < 0.5): O(1) Analytic 3-Depth Parallax Sunburst Spike Aura + Blindspot Ripple + Deflect Slashes
//     * Pass B (passMode >= 0.5): Tight-Quad Raymarched Octahedron Core + Tangent-Space Gothic Filigree +
//       Analytic Snell Amethyst Refraction (IOR 1.544) & 8-Plane Back-Face Absorption + Suspended Water-Mirror Heart +
//       3D Seal Rings + Orbiting Mirror-Clone Shards (1..4) + Exposed Cracks + 8-Octant Shatter Cleave
// Strictly Veil GLSL AST-recompiler safe, atan2Safe, smoothstep-safe, and <= 112B push-constant compliant.

uniform vec4 ColorModulator;
uniform vec4 SpiegelTime;   // x = timeSec, y = spinRad, z = bobOffset, w = scale
uniform vec4 SpiegelState;  // x = exposed01, y = blindspot01, z = deflectFlash01, w = shatter01
uniform vec4 CameraLocal;   // xyz = camera origin in entity-local space, w = boxHalfExtent
uniform vec4 SpiegelParams; // x = auraIntensity, y = spikeCount, z = flashSeed, w = alphaScale
uniform vec4 QuadRight;     // xyz = screenRight * quadHalf, w = quadOffset
uniform vec4 QuadUp;        // xyz = screenUp * quadHalf, w = passMode (0.0 = Aura, 1.0 = Core + 3D Orbitals)
uniform vec4 SpiegelAux;    // x = activeCloneCount (0..4), y = sealRingEnergy (0..1), z = crackIntensity (0..1), w = refractionStrength (0..1)

in vec2 vUv;
in vec4 vColor;
in vec3 vLocalPos;

out vec4 fragColor;

const float PI = 3.14159265;
const float TWO_PI = 6.28318530;

// 4-fold symmetric elongated diamond crystal half-axes (matches SpiegelVisualMath)
const vec3 CORE_AXES = vec3(0.50, 0.88, 0.50);

// Precomputed per-frame Pass B transforms (hoisted once before the 56-step raymarch + 4-tap normal)
mat2 gSpinXZ;
mat2 gTiltYZ;
mat2 gInvSpinXZ;
mat2 gInvTiltYZ;

mat2 gRing1XZ;
mat2 gRing1XY;
mat2 gRing2XZ;
mat2 gRing2YZ;
float gRing1R;
float gRing2R;
float gRingThick;

int gSatCount;
float gSatScale;
vec3 gSatCenter[4];
mat2 gSatRotXZ[4];

float gShatterScale;
vec3 gOctOffset[8];
mat3 gOctSpin[8];

float atan2Safe(float y, float x) {
    if (x > 0.0) {
        return atan(y / x);
    } else if (x == 0.0) {
        if (y > 0.0) return PI * 0.5;
        if (y < 0.0) return -PI * 0.5;
        return 0.0;
    } else {
        if (y >= 0.0) return atan(y / x) + PI;
        return atan(y / x) - PI;
    }
}

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

mat2 rot2(float a) {
    float c = cos(a);
    float s = sin(a);
    return mat2(c, -s, s, c);
}

mat3 rotAxisAngle(vec3 axis, float angle) {
    float c = cos(angle);
    float s = sin(angle);
    float ic = 1.0 - c;
    return mat3(
        ic * axis.x * axis.x + c,          ic * axis.x * axis.y - axis.z * s, ic * axis.x * axis.z + axis.y * s,
        ic * axis.y * axis.x + axis.z * s, ic * axis.y * axis.y + c,          ic * axis.y * axis.z - axis.x * s,
        ic * axis.z * axis.x - axis.y * s, ic * axis.z * axis.y + axis.x * s, ic * axis.z * axis.z + c
    );
}

// Forward and exact inverse crystal-local coordinate transforms using hoisted per-frame matrices
vec3 toCrystalLocal(vec3 p) {
    vec3 lp = p;
    lp.xz = gSpinXZ * lp.xz;
    lp.yz = gTiltYZ * lp.yz;
    return lp;
}

vec3 fromCrystalLocalDir(vec3 d) {
    vec3 wd = d;
    wd.yz = gInvTiltYZ * wd.yz;
    wd.xz = gInvSpinXZ * wd.xz;
    return wd;
}

void initPassBSceneData(
    float timeSec,
    float spinRad,
    float scale,
    float blindspot01,
    float shatter01,
    float cloneCount,
    float sealRingEnergy
) {
    float tiltAng = sin(spinRad * 0.5) * 0.06;
    gSpinXZ = rot2(spinRad);
    gTiltYZ = rot2(tiltAng);
    gInvSpinXZ = mat2(gSpinXZ[0][0], gSpinXZ[1][0], gSpinXZ[0][1], gSpinXZ[1][1]);
    gInvTiltYZ = mat2(gTiltYZ[0][0], gTiltYZ[1][0], gTiltYZ[0][1], gTiltYZ[1][1]);

    if (shatter01 > 0.005) {
        float s = clamp(shatter01, 0.0, 1.0);
        float ease = 1.0 - pow(max(1.0 - s, 1.0e-4), 2.3);
        gShatterScale = scale * (1.0 - 0.10 * ease);
        for (int i = 0; i < 8; i++) {
            float sx = mod(float(i), 2.0) < 0.5 ? -1.0 : 1.0;
            float sy = mod(floor(float(i) * 0.5), 2.0) < 0.5 ? -1.0 : 1.0;
            float sz = float(i) < 4.0 ? -1.0 : 1.0;

            vec3 octDir = normalize(vec3(sx * 0.85, sy * 1.08, sz * 0.85));
            vec3 spinAxis = normalize(vec3(sz * 0.72, sx * 0.48, -sy * 0.65));
            float hSpeed = 0.92 + 0.42 * hash11(float(i) * 3.7 + 1.9);
            float spinSign = mod(float(i), 2.0) < 0.5 ? 1.0 : -1.0;
            float angSpeed = spinSign * (2.3 + 1.1 * hash11(float(i) * 5.1));

            gOctOffset[i] = octDir * (ease * hSpeed * 1.38 * scale);
            gOctSpin[i] = rotAxisAngle(spinAxis, ease * angSpeed);
        }
    }

    if (sealRingEnergy > 0.02) {
        float ringScale = mix(1.0, 1.24, blindspot01);
        gRingThick = mix(0.020, 0.026, blindspot01) * sealRingEnergy * scale;
        gRing1R = 1.06 * ringScale * scale;
        gRing2R = 1.22 * ringScale * scale;
        gRing1XZ = rot2(timeSec * 0.62);
        gRing1XY = rot2(0.46);
        gRing2XZ = rot2(-timeSec * 0.48 + 1.1);
        gRing2YZ = rot2(-0.54);
    }

    gSatCount = 0;
    if (cloneCount > 0.5 && shatter01 < 0.35) {
        float orbitR = mix(1.34, 1.48, blindspot01) * scale;
        gSatScale = 0.145 * scale * (1.0 - shatter01 * 2.5);
        gSatCount = int(clamp(floor(cloneCount + 0.5), 0.0, 4.0));
        float invSatCount = 1.0 / max(float(gSatCount), 1.0);
        for (int c = 0; c < 4; c++) {
            if (c >= gSatCount) break;
            float ang = timeSec * 0.85 + float(c) * TWO_PI * invSatCount;
            float yBob = sin(timeSec * 2.4 + float(c) * 1.7) * 0.24 * scale;
            gSatCenter[c] = vec3(cos(ang) * orbitR, yBob, sin(ang) * orbitR);
            gSatRotXZ[c] = rot2(-ang * 2.0);
        }
    }
}

// Analytic ray-AABB intersection returning (tEnter, tExit)
vec2 intersectBox(vec3 ro, vec3 rd, float halfExt) {
    float rdx = rd.x;
    if (abs(rdx) < 1.0e-5) rdx = rdx < 0.0 ? -1.0e-5 : 1.0e-5;
    float rdy = rd.y;
    if (abs(rdy) < 1.0e-5) rdy = rdy < 0.0 ? -1.0e-5 : 1.0e-5;
    float rdz = rd.z;
    if (abs(rdz) < 1.0e-5) rdz = rdz < 0.0 ? -1.0e-5 : 1.0e-5;

    vec3 invRd = 1.0 / vec3(rdx, rdy, rdz);
    vec3 t0 = (-halfExt - ro) * invRd;
    vec3 t1 = ( halfExt - ro) * invRd;
    vec3 tMin = min(t0, t1);
    vec3 tMax = max(t0, t1);
    float tEnter = max(max(tMin.x, tMin.y), tMin.z);
    float tExit = min(min(tMax.x, tMax.y), tMax.z);
    return vec2(tEnter, tExit);
}

// Exact octahedron SDF (Inigo Quilez)
float sdOctahedronExact(vec3 p, float s) {
    p = abs(p);
    float m = p.x + p.y + p.z - s;
    vec3 q;
    if (3.0 * p.x < m) {
        q = p.xyz;
    } else if (3.0 * p.y < m) {
        q = p.yzx;
    } else if (3.0 * p.z < m) {
        q = p.zxy;
    } else {
        return m * 0.57735027;
    }
    float k = clamp(0.5 * (q.z - q.y + s), 0.0, s);
    return length(vec3(q.x, q.y - s + k, q.z - k));
}

float sdTorus(vec3 p, vec2 t) {
    vec2 q = vec2(length(p.xz) - t.x, p.y);
    return length(q) - t.y;
}

// 2D SDF helpers for crisp Gothic filigree scrollwork
float sdSegment2D(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1.0e-5), 0.0, 1.0);
    return length(pa - ba * h);
}

float sdArc2D(vec2 p, vec2 c, float r, float midA, float halfSpan, float th) {
    vec2 d = p - c;
    d = rot2(-midA) * d;
    d.x = abs(d.x);
    vec2 sc = vec2(sin(halfSpan), cos(halfSpan));
    float dist;
    if (sc.y * d.x > sc.x * d.y) {
        dist = length(d - sc * r);
    } else {
        dist = abs(length(d) - r);
    }
    return dist - th;
}

// Evaluates razor-sharp Gothic/Baroque metallic filigree on all 8 triangular octahedron faces.
// Returns vec3(metalMask [0..1], bevelHighlight [0..1], inkBorderMask [0..1])
vec3 evalOctantFiligree(vec3 lpNorm, float aa) {
    vec3 a = abs(lpNorm);
    float sumA = max(a.x + a.y + a.z, 1.0e-4);
    vec3 bary = a / sumA;

    float u = min(bary.x, bary.z);
    float v = bary.y;

    float frameDist = min(min(bary.x, bary.z), bary.y * 1.08);
    float outerFrameD = frameDist - 0.044;
    float innerGrooveD = abs(frameDist - 0.072) - 0.007;

    float starFlare = sqrt(max(u * v, 0.0)) * 0.42;
    float centerStarD = (u * 1.05 + v * 0.88 - starFlare) - 0.118;
    float apexD = (1.0 - v) - 0.135;

    vec2 p2 = vec2(u, v);
    float scrollLow = sdArc2D(p2, vec2(0.185, 0.195), 0.115, 2.35, 2.05, 0.0145);
    float curlLow = sdArc2D(p2, vec2(0.245, 0.175), 0.042, 0.45, 1.95, 0.012);
    float scrollMid = sdArc2D(p2, vec2(0.145, 0.435), 0.102, -0.55, 2.05, 0.014);
    float curlMid = sdArc2D(p2, vec2(0.195, 0.485), 0.038, 2.55, 1.85, 0.0115);
    float scrollTop = sdArc2D(p2, vec2(0.088, 0.655), 0.064, -0.85, 1.90, 0.012);
    float stemA = sdSegment2D(p2, vec2(0.04, 0.12), vec2(0.095, 0.36)) - 0.013;
    float stemB = sdSegment2D(p2, vec2(0.095, 0.36), vec2(0.045, 0.62)) - 0.012;
    float leafSpur = sdSegment2D(p2, vec2(0.085, 0.31), vec2(0.24, 0.27)) - 0.011;
    float horizCurl = sdArc2D(p2, vec2(0.325, 0.125), 0.058, 1.65, 1.75, 0.012);

    float scrollsD = min(min(scrollLow, curlLow), min(scrollMid, curlMid));
    scrollsD = min(scrollsD, min(scrollTop, horizCurl));
    scrollsD = min(scrollsD, min(min(stemA, stemB), leafSpur));
    scrollsD = max(scrollsD, -(frameDist - 0.030));

    float metalD = min(outerFrameD, min(centerStarD, apexD));
    metalD = min(metalD, min(innerGrooveD, scrollsD));

    float metalMask = 1.0 - smoothstep(-aa, aa, metalD);
    float bevelCrest = (1.0 - smoothstep(0.0, 0.018 + aa, abs(metalD + 0.009))) * metalMask;
    float ridgeGlow = 1.0 - smoothstep(0.0, 0.022 + aa, frameDist);
    float bevelHi = clamp(bevelCrest * 0.85 + ridgeGlow * 0.65, 0.0, 1.0);
    float inkMask = (1.0 - smoothstep(0.0, 0.016 + aa, abs(metalD - 0.005))) * (1.0 - metalMask * 0.45);

    return vec3(metalMask, bevelHi, clamp(inkMask, 0.0, 1.0));
}

// Procedural jagged fracture veins across the crystal glass for EXPOSED / DEFLECT_FLASH / SHATTER
float evalExposedCracks(vec3 lpNorm, float timeSec) {
    vec2 p = vec2(lpNorm.x + lpNorm.z * 0.73, lpNorm.y * 1.15) * 4.2;
    vec2 cell = floor(p);
    vec2 local = fract(p);
    float d1 = 8.0;
    float d2 = 8.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 g = vec2(float(x), float(y));
            vec2 o = vec2(
                hash21(cell + g),
                hash21(cell + g + vec2(17.3, 41.7))
            );
            vec2 r = g + o - local;
            float d = dot(r, r);
            if (d < d1) {
                d2 = d1;
                d1 = d;
            } else if (d < d2) {
                d2 = d;
            }
        }
    }
    float edge = sqrt(d2) - sqrt(d1);
    float pulse = 0.88 + 0.12 * sin(timeSec * 8.5 + lpNorm.y * 5.0);
    float crack = 1.0 - smoothstep(0.012, 0.068, edge);
    return crack * pulse;
}

// Clean elongated octahedron SDF
float sdCrystalShape(vec3 p, float scale) {
    vec3 q = p / (CORE_AXES * max(scale, 0.1));
    return (sdOctahedronExact(q, 1.0) * 0.50 - 0.004) * scale;
}

// Analytic O(1) 8-plane exit intersection inside the normalized octahedron |x|+|y|+|z| <= 1.012
// Returns vec4(backNormalCrystalSpace.xyz, opticalThickness)
vec4 intersectOctahedronBackFace(vec3 roLocal, vec3 rdLocal, float scale) {
    vec3 invAxes = 1.0 / (CORE_AXES * max(scale, 0.1));
    vec3 oN = roLocal * invAxes;
    vec3 dN = rdLocal * invAxes;

    float minT = 1.0e5;
    vec3 bestN = vec3(0.0, 1.0, 0.0);

    for (int i = 0; i < 8; i++) {
        float sx = mod(float(i), 2.0) < 0.5 ? -1.0 : 1.0;
        float sy = mod(floor(float(i) * 0.5), 2.0) < 0.5 ? -1.0 : 1.0;
        float sz = float(i) < 4.0 ? -1.0 : 1.0;
        vec3 pn = vec3(sx, sy, sz);
        float denom = dot(dN, pn);
        if (denom > 1.0e-4) {
            float t = (1.012 - dot(oN, pn)) / denom;
            if (t > -0.006 && t < minT) {
                minT = t;
                bestN = pn;
            }
        }
    }

    float thick = minT < 1.0e4 ? max(minT, 0.004) / max(scale, 0.1) : 0.65;
    vec3 worldN = normalize(bestN * invAxes);
    return vec4(worldN, thick);
}

// Analytic O(1) Cyrus-Beck ray intersection with the intact crystal octahedron |x|+|y|+|z| <= 1.008.
// Used to composite translucent 3D Seal Rings cleanly over the crystal core with zero X-ray holes.
// Returns vec4(frontNormalCrystalSpace.xyz, tEnter) with tEnter < 0.0 on miss.
vec4 intersectOctahedronFrontFace(vec3 roLocal, vec3 rdLocal, float scale) {
    vec3 invAxes = 1.0 / (CORE_AXES * max(scale, 0.1));
    vec3 oN = roLocal * invAxes;
    vec3 dN = rdLocal * invAxes;

    float tNear = -1.0e5;
    float tFar = 1.0e5;
    vec3 enterN = vec3(0.0, 1.0, 0.0);

    for (int i = 0; i < 8; i++) {
        float sx = mod(float(i), 2.0) < 0.5 ? -1.0 : 1.0;
        float sy = mod(floor(float(i) * 0.5), 2.0) < 0.5 ? -1.0 : 1.0;
        float sz = float(i) < 4.0 ? -1.0 : 1.0;
        vec3 pn = vec3(sx, sy, sz);
        float denom = dot(dN, pn);
        float dist = 1.008 - dot(oN, pn);
        if (abs(denom) < 1.0e-5) {
            if (dist < 0.0) {
                return vec4(0.0, 1.0, 0.0, -1.0);
            }
        } else {
            float tPlane = dist / denom;
            if (denom < 0.0) {
                if (tPlane > tNear) {
                    tNear = tPlane;
                    enterN = pn;
                }
            } else {
                tFar = min(tFar, tPlane);
            }
        }
    }

    if (tNear > tFar || tFar <= 0.0) {
        return vec4(0.0, 1.0, 0.0, -1.0);
    }
    vec3 localN = normalize(enterN * invAxes);
    return vec4(localN, max(tNear, 0.0));
}

// Evaluates the suspended counter-rotating water-mirror luminous heart inside the crystal
float evalInnerHeartGlow(vec3 roLocal, vec3 rdLocal, float timeSec, float spinRad, float scale) {
    // Closest point on refracted ray to the crystal origin
    float tClosest = clamp(-dot(roLocal, rdLocal), 0.02, 1.4 * scale);
    vec3 pHeart = roLocal + rdLocal * tClosest;
    // Counter-rotate inner heart so it floats mysteriously inside the amethyst shell
    pHeart.xz = rot2(-spinRad * 1.75 - timeSec * 0.55) * pHeart.xz;
    pHeart.xy = rot2(sin(timeSec * 1.3) * 0.18) * pHeart.xy;
    float dHeart = sdOctahedronExact(pHeart / (CORE_AXES * 0.34 * scale), 1.0) * 0.17 * scale;
    float coreSolid = 1.0 - smoothstep(-0.02, 0.11 * scale, dHeart);
    float ripple = 0.55 + 0.45 * sin(length(pHeart) * 18.0 - timeSec * 5.2 + pHeart.y * 9.0);
    return clamp(coreSolid * (0.78 + 0.32 * ripple) + exp(-max(dHeart, 0.0) * 9.5) * 0.45, 0.0, 1.25);
}

// Pass B Scene SDF: Crystal Core + 8-Octant Shatter Shards + 3D Seal Rings + Orbiting Mirror-Clone Shards
// Returns vec2(distance, materialId):
//   0.0 = outer crystal/filigree, 1.0 = shatter cut interior, 2.0 = 3D seal rings, 3.0 = clone satellite shards
vec2 mapScenePassB(
    vec3 p,
    float scale,
    float shatter01,
    float sealRingEnergy
) {
    vec3 lp = toCrystalLocal(p);
    float bestD = 100.0;
    float bestMat = 0.0;

    // 1. Primary Crystal Core or 8-Octant Analytic Shatter Cleave (Image 3)
    if (shatter01 <= 0.005) {
        bestD = sdCrystalShape(lp, scale);
        bestMat = 0.0;
    } else {
        float clipPad = 0.015 * scale;
        for (int i = 0; i < 8; i++) {
            float sx = mod(float(i), 2.0) < 0.5 ? -1.0 : 1.0;
            float sy = mod(floor(float(i) * 0.5), 2.0) < 0.5 ? -1.0 : 1.0;
            float sz = float(i) < 4.0 ? -1.0 : 1.0;

            vec3 sp = gOctSpin[i] * (lp - gOctOffset[i]);
            float coreD = sdCrystalShape(sp, gShatterScale);
            // Clip cleanly to this octant's true crystal cleavage planes
            float cutX = -sp.x * sx - clipPad;
            float cutY = -sp.y * sy - clipPad;
            float cutZ = -sp.z * sz - clipPad;
            float octClip = max(cutX, max(cutY, cutZ));
            float shardD = max(coreD, octClip);

            if (shardD < bestD) {
                bestD = shardD;
                bestMat = step(coreD + 0.002, octClip);
            }
        }
    }

    // 2. Two Counter-Tilted 3D Water-Mirror Seal Rings (visible in SEALED & expanding ice-cyan in BLINDSPOT)
    if (sealRingEnergy > 0.02) {
        vec3 r1 = p;
        r1.xz = gRing1XZ * r1.xz;
        r1.xy = gRing1XY * r1.xy;
        float dRing1 = sdTorus(r1, vec2(gRing1R, gRingThick));

        vec3 r2 = p;
        r2.xz = gRing2XZ * r2.xz;
        r2.yz = gRing2YZ * r2.yz;
        float dRing2 = sdTorus(r2, vec2(gRing2R, gRingThick * 0.85));

        float dRings = min(dRing1, dRing2);
        if (dRings < bestD) {
            bestD = dRings;
            bestMat = 2.0;
        }
    }

    // 3. Orbiting 3D Mirror-Clone Satellite Crystal Shards (1..4 driven by SpiegelAux.x)
    if (gSatCount > 0) {
        for (int c = 0; c < 4; c++) {
            if (c >= gSatCount) break;
            vec3 sp = p - gSatCenter[c];
            sp.xz = gSatRotXZ[c] * sp.xz;
            float dSat = sdOctahedronExact(vec3(sp.x * 1.35, sp.y * 0.72, sp.z * 1.35), gSatScale) * 0.68;
            if (dSat < bestD) {
                bestD = dSat;
                bestMat = 3.0;
            }
        }
    }

    return vec2(bestD, bestMat);
}

vec3 calcNormalPassB(
    vec3 p,
    float scale,
    float shatter01,
    float sealRingEnergy
) {
    vec2 k = vec2(1.0, -1.0);
    float eps = 0.0025 * scale;
    vec3 grad =
        k.xyy * mapScenePassB(p + k.xyy * eps, scale, shatter01, sealRingEnergy).x +
        k.yxy * mapScenePassB(p + k.yxy * eps, scale, shatter01, sealRingEnergy).x +
        k.yyx * mapScenePassB(p + k.yyx * eps, scale, shatter01, sealRingEnergy).x +
        k.xxx * mapScenePassB(p + k.xxx * eps, scale, shatter01, sealRingEnergy).x;
    float gradLen = length(grad);
    if (gradLen > 1.0e-6) {
        return grad / gradLen;
    }
    return normalize(p + vec3(0.0, 1.0e-4, 0.0));
}

// Evaluates a dense, organically clustered ring of faceted crystalline sunburst shards around polar (r, ang).
vec3 evalDaggerSpikeRing(
    float r,
    float ang,
    float count,
    float innerR,
    float minLen,
    float maxLen,
    float baseWidth,
    float timeSec,
    float seed
) {
    float sectorSpace = (ang + PI) * count / TWO_PI;
    float baseId = floor(sectorSpace);
    float invCountTwoPi = TWO_PI / count;
    float aaW = clamp(0.052 / max(r, 0.35), 0.016, 0.085);
    float maxLateralBound = baseWidth * 1.285 + aaW;
    float bestMask = 0.0;
    float bestRn = 1.0;
    float bestVein = 0.0;

    for (int off = -2; off <= 2; off++) {
        float id = baseId + float(off);
        float wrappedId = mod(id + count, count);
        float h3 = hash11(wrappedId * 4.73 + seed + 7.1);
        float angJitter = (h3 - 0.5) * 0.55;
        float f = sectorSpace - (id + 0.5 + angJitter);
        float absF = abs(f);
        if (absF >= maxLateralBound) {
            continue;
        }

        float h1 = hash11(wrappedId * 1.37 + seed);
        float h2 = hash11(wrappedId * 2.91 + seed + 19.3);

        float secAng = wrappedId * invCountTwoPi;
        float cluster = 0.5 + 0.5 * sin(secAng * 5.0 + seed * 1.7 + sin(secAng * 3.0 - seed) * 1.2);
        float breath = 0.5 + 0.5 * sin(timeSec * (1.6 + h2 * 2.4) + h1 * TWO_PI);

        float randLen = h1 * 0.58 + h2 * 0.24 + cluster * 0.18 + (breath - 0.5) * 0.14;
        float spearBoost = smoothstep(0.76, 0.98, h1) * 0.24;
        float lenVar = mix(minLen, maxLen, clamp(randLen + spearBoost, 0.0, 1.0));
        float tipR = innerR + lenVar;

        float rn = (r - innerR) / max(tipR - innerR, 0.04);
        if (rn >= -0.18 && rn <= 1.04) {
            float rnClamped = clamp(rn, 0.0, 1.0);
            float widthJitter = baseWidth * (0.72 + 0.56 * h2);
            float halfW = widthJitter * pow(max(1.0 - rnClamped, 1.0e-4), 0.72);
            float lateral = 1.0 - smoothstep(halfW - aaW, halfW + aaW, absF);
            float tipCut = 1.0 - smoothstep(0.90, 1.01, rn);
            float baseFade = smoothstep(-0.14, 0.05, rn);
            float m = lateral * tipCut * baseFade;

            if (m > bestMask) {
                float veinW = max(halfW * 0.28, 0.025);
                float vein = (1.0 - smoothstep(0.0, veinW, absF)) * (1.0 - smoothstep(0.15, 0.82, rnClamped));
                bestMask = m;
                bestRn = rnClamped;
                bestVein = vein * m;
            }
        }
    }
    return vec3(bestMask, bestRn, bestVein);
}

// Evaluates the 3-layer Studio MADHOUSE anime sunburst spike aura (O(1) analytic polar, strictly r <= 2.86)
vec4 evalSunburstAura(
    vec2 q,
    float timeSec,
    float spikeCount,
    float exposed01,
    float blindspot01,
    float shatter01,
    float auraIntensity,
    float planeSeed
) {
    float r = length(q);
    if (r > 2.86) {
        return vec4(0.0);
    }

    float ang = atan2Safe(q.y, q.x);
    float sEase = 1.0 - pow(max(1.0 - clamp(shatter01, 0.0, 1.0), 1.0e-4), 2.2);

    float innerR = mix(0.48, 1.18, sEase);
    float stateBoost = 1.0 + 0.14 * exposed01;

    float outerN = floor(spikeCount * 0.82);
    vec3 outerSpikes = evalDaggerSpikeRing(
        r, ang + timeSec * 0.035 + planeSeed, outerN,
        innerR + 0.14, 1.12 * stateBoost, min(1.88 * stateBoost, 2.70 - innerR),
        0.88, timeSec * 0.85, 3.7 + planeSeed
    );

    float midN = floor(spikeCount * 1.12);
    vec3 midSpikes = evalDaggerSpikeRing(
        r, ang - timeSec * 0.055 + 0.21 + planeSeed * 1.7, midN,
        innerR, 0.82 * stateBoost, min(1.52 * stateBoost, 2.34 - innerR),
        0.82, timeSec * 1.15, 17.1 + planeSeed
    );

    float innerN = floor(spikeCount * 1.48);
    vec3 innerSpikes = evalDaggerSpikeRing(
        r, ang + timeSec * 0.085 + 0.47, innerN,
        innerR - 0.06, 0.52, 1.16,
        0.74, timeSec * 1.55, 41.3 + planeSeed
    );

    vec3 cWhite      = vec3(1.00, 0.97, 1.00);
    vec3 cLilacPink  = mix(vec3(0.98, 0.64, 1.00), vec3(1.00, 0.44, 0.68), exposed01);
    vec3 cNeonViolet = mix(vec3(0.54, 0.12, 0.96), vec3(0.24, 0.72, 1.00), blindspot01);
    cNeonViolet      = mix(cNeonViolet, vec3(0.92, 0.16, 0.46), exposed01 * 0.68);
    vec3 cDeepPurple = mix(vec3(0.20, 0.03, 0.42), vec3(0.08, 0.18, 0.46), blindspot01);
    vec3 cTipBlack   = mix(vec3(0.07, 0.01, 0.14), vec3(0.03, 0.06, 0.18), blindspot01);
    cNeonViolet      = mix(cNeonViolet, vec3(0.28, 0.05, 0.48), sEase * 0.68);
    cDeepPurple      = mix(cDeepPurple, vec3(0.09, 0.02, 0.16), sEase * 0.72);
    vec3 cHollowRim  = vec3(1.00, 0.84, 0.72);

    vec3 colOuter = mix(cNeonViolet, cDeepPurple, smoothstep(0.06, 0.48, outerSpikes.y));
    colOuter = mix(colOuter, cTipBlack, smoothstep(0.42, 0.90, outerSpikes.y));
    colOuter += cLilacPink * outerSpikes.z * 0.36;

    vec3 colMid = mix(cLilacPink, cNeonViolet, smoothstep(0.08, 0.56, midSpikes.y));
    colMid = mix(colMid, cDeepPurple, smoothstep(0.52, 0.95, midSpikes.y));
    colMid += cWhite * midSpikes.z * 0.42;

    vec3 colInner = mix(cWhite * 1.15, cLilacPink, smoothstep(0.20, 0.86, innerSpikes.y));
    colInner += cWhite * innerSpikes.z * 0.25;

    vec3 col = vec3(0.0);
    float alpha = 0.0;

    float aO = outerSpikes.x * 0.96;
    col = colOuter * aO;
    alpha = aO;

    float aM = midSpikes.x * 0.90;
    col = col * (1.0 - aM) + colMid * aM;
    alpha = alpha + aM * (1.0 - alpha);

    float aI = innerSpikes.x * (1.0 - sEase * 0.68) * 0.94;
    col = col * (1.0 - aI) + colInner * aI;
    alpha = alpha + aI * (1.0 - alpha);

    float coreHalo = (1.0 - sEase) * exp(-max(r - 0.52, 0.0) * 3.1) * smoothstep(0.22, 0.46, r);
    float shatterHalo = sEase * exp(-abs(r - innerR) * 4.8);
    float haloA = clamp(coreHalo * 0.88 + shatterHalo * 0.74, 0.0, 1.0);
    vec3 haloCol = mix(cWhite * 1.12, cHollowRim * 1.08, sEase);
    col = col * (1.0 - haloA) + haloCol * haloA;
    alpha = alpha * (1.0 - haloA) + haloA;

    // Blindspot Harmonic Warning Ripple Ring (crisp ice-cyan concentric pulse)
    if (blindspot01 > 0.01 && sEase < 0.2) {
        float waveR = 0.95 + fract(timeSec * 0.95) * 1.45;
        float ringBand = exp(-abs(r - waveR) * 14.0) * (1.0 - smoothstep(1.9, 2.55, waveR));
        float ringA = clamp(ringBand * 0.82 * blindspot01, 0.0, 1.0);
        vec3 cyanCol = vec3(0.52, 0.94, 1.00) * 1.25;
        col = col * (1.0 - ringA) + cyanCol * ringA;
        alpha = alpha * (1.0 - ringA) + ringA;
    }

    if (alpha > 1.0e-4) {
        col /= alpha;
    }

    float safeEdge = 1.0 - smoothstep(2.60, 2.86, r);
    float shatterFade = 1.0 - smoothstep(0.82, 1.0, clamp(shatter01, 0.0, 1.0));
    alpha *= safeEdge * shatterFade * clamp(auraIntensity, 0.0, 1.30);

    return vec4(col, clamp(alpha, 0.0, 1.0));
}

// Evaluates the Image 2 Deflect / Impact Flash diagonal cross-slashes & hexagonal mirror ripple
vec4 evalImpactSlash(vec2 q, float flash01, float seed) {
    float f = clamp(flash01, 0.0, 1.0);
    if (f <= 0.01) return vec4(0.0);

    vec2 p1 = rot2(0.52 + seed * 0.15) * q;
    vec2 p2 = rot2(-0.68 - seed * 0.12) * q;
    vec2 p3 = rot2(1.22) * q;

    float s1 = exp(-abs(p1.y) * 18.0) * (1.0 - smoothstep(0.15, 2.4, abs(p1.x)));
    float s2 = exp(-abs(p2.y) * 22.0) * (1.0 - smoothstep(0.12, 2.1, abs(p2.x)));
    float s3 = exp(-abs(p3.y) * 28.0) * (1.0 - smoothstep(0.10, 1.8, abs(p3.x)));

    float diamondRing = abs(abs(q.x) / CORE_AXES.x + abs(q.y) / CORE_AXES.y - 1.05);
    float ringGlow = exp(-diamondRing * 18.0);

    // Expanding hexagonal water-mirror deflection wave
    vec2 aq = abs(q);
    float hexD = max(aq.x * 0.8660254 + aq.y * 0.5, aq.y);
    float hexWaveR = 0.72 + (1.0 - f) * 1.15;
    float hexRing = exp(-abs(hexD - hexWaveR) * 24.0) * 0.85;

    float intensity = clamp((s1 + s2 * 0.85 + s3 * 0.65) * 0.95 + ringGlow * 1.25 + hexRing, 0.0, 1.0);
    vec3 col = mix(vec3(0.54, 0.42, 1.00), vec3(1.00, 0.92, 1.00), clamp(intensity * 1.15, 0.0, 1.0));
    return vec4(col * (1.0 + 0.45 * f), intensity * f);
}

// Shades the faceted Amethyst Crystal Core + True Tangent-Space Gothic Filigree + Snell Refraction + Inner Heart
vec3 shadeCrystalSurface(
    vec3 hp,
    vec3 n,
    vec3 rd,
    float hitT,
    float hitMat,
    float timeSec,
    float spinRad,
    float scale,
    float exposed01,
    float blindspot01,
    float deflectFlash01,
    float crackIntensity,
    float refractionStrength,
    vec3 keyDir,
    vec3 rimDir,
    vec3 bounceDir,
    vec3 halfKey
) {
    vec3 viewDir = -rd;
    float ndv = clamp(dot(n, viewDir), 0.0, 1.0);
    float fresnel = pow(max(1.0 - ndv, 1.0e-4), 2.8);

    vec3 lp = toCrystalLocal(hp) / scale;
    vec3 lpNorm = lp / CORE_AXES;
    vec3 nLocal = normalize(toCrystalLocal(n));

    float filAa = clamp(0.0020 * hitT / scale, 0.0025, 0.015);
    vec3 fil = evalOctantFiligree(lpNorm, filAa);
    float metalMask = fil.x;
    float bevelHi = fil.y;
    float inkBorder = fil.z;

    // True orthonormal tangent basis in crystal-local space -> symmetric filigree relief on ALL 8 faces!
    // Skip tangent bump taps on pure crystal glass pixels where metalMask == 0 (100% identical normal).
    vec3 nLocalBumped = nLocal;
    if (metalMask > 0.001) {
        vec3 refUp = vec3(0.0, 1.0, 0.0);
        if (abs(nLocal.y) > 0.92) {
            refUp = vec3(1.0, 0.0, 0.0);
        }
        vec3 tU = normalize(cross(refUp, nLocal));
        vec3 tV = cross(nLocal, tU);
        float epsF = 0.010;
        vec3 stepU = (tU * epsF) / CORE_AXES;
        vec3 stepV = (tV * epsF) / CORE_AXES;
        float fU = evalOctantFiligree(lpNorm + stepU, filAa).x;
        float fV = evalOctantFiligree(lpNorm + stepV, filAa).x;
        nLocalBumped = normalize(nLocal + (tU * (metalMask - fU) + tV * (metalMask - fV)) * (0.34 * metalMask));
    }
    vec3 shadeN = normalize(fromCrystalLocalDir(nLocalBumped));

    float diffKey = clamp(dot(shadeN, keyDir), 0.0, 1.0);
    float diffRim = clamp(dot(shadeN, rimDir), 0.0, 1.0);
    float diffBounce = clamp(dot(shadeN, bounceDir), 0.0, 1.0);
    vec3 halfBounceRaw = bounceDir + viewDir;
    float halfBounceLen = length(halfBounceRaw);
    vec3 halfBounce = n;
    if (halfBounceLen > 1.0e-4) {
        halfBounce = halfBounceRaw / halfBounceLen;
    }
    float specCrystal = pow(max(clamp(dot(n, halfKey), 0.0, 1.0), 1.0e-4), 68.0);
    float specMetal = pow(max(clamp(dot(shadeN, halfKey), 0.0, 1.0), 1.0e-4), 28.0);
    float specBounce = pow(max(clamp(dot(shadeN, halfBounce), 0.0, 1.0), 1.0e-4), 32.0) * 0.45;

    // Deep base amethyst glass + True Analytic Snell Refraction (IOR 1.544) + Suspended Water-Mirror Heart
    vec3 crystalDeep = mix(vec3(0.18, 0.04, 0.46), vec3(0.07, 0.24, 0.56), blindspot01);
    vec3 crystalMid  = mix(vec3(0.46, 0.15, 0.90), vec3(0.24, 0.72, 1.00), blindspot01);
    vec3 crystalGlow = mix(vec3(0.78, 0.46, 1.00), vec3(0.68, 0.96, 1.00), blindspot01);
    crystalMid  = mix(crystalMid, vec3(0.90, 0.16, 0.46), exposed01 * 0.68);
    crystalGlow = mix(crystalGlow, vec3(1.00, 0.48, 0.70), exposed01 * 0.68);

    float facetShade = clamp(smoothstep(0.18, 0.50, diffKey) * 0.75 + diffRim * 0.22 + diffBounce * 0.48, 0.0, 1.0);
    vec3 crystalCol = mix(crystalDeep, crystalMid, facetShade);

    if (metalMask < 0.96 && refractionStrength > 0.05 && hitMat < 0.5) {
        vec3 rdLocal = normalize(toCrystalLocal(rd));
        vec3 rdIn = refract(rdLocal, nLocal, 0.64767);
        if (length(rdIn) < 0.1) {
            rdIn = reflect(rdLocal, nLocal);
        } else {
            rdIn = normalize(rdIn);
        }

        // O(1) Analytic 8-plane back-face intersection + Beer-Lambert optical absorption
        vec4 backHit = intersectOctahedronBackFace(lp * scale, rdIn, scale);
        float tThick = clamp(backHit.w, 0.004, 1.85);
        vec3 absorbRgb = mix(vec3(1.55, 2.35, 0.62), vec3(2.15, 0.75, 0.48), blindspot01);
        absorbRgb = mix(absorbRgb, vec3(0.45, 2.40, 1.25), exposed01 * 0.75);
        vec3 transmittance = exp(-absorbRgb * tThick * 0.85);

        // Back-facet specular glint + subtle prismatic dispersion
        vec3 backNWorld = normalize(fromCrystalLocalDir(backHit.xyz));
        float backGlint = pow(max(clamp(abs(dot(backNWorld, keyDir)), 0.0, 1.0), 1.0e-4), 6.0);
        vec3 prismDisp = vec3(
            pow(max(clamp(dot(backNWorld, normalize(keyDir + vec3( 0.08, 0.0, 0.0))), 0.0, 1.0), 1.0e-4), 10.0),
            pow(max(clamp(dot(backNWorld, keyDir), 0.0, 1.0), 1.0e-4), 10.0),
            pow(max(clamp(dot(backNWorld, normalize(keyDir + vec3(-0.08, 0.0, 0.0))), 0.0, 1.0), 1.0e-4), 10.0)
        );

        // Suspended counter-rotating water-mirror heart floating inside the amethyst shell
        float heart = evalInnerHeartGlow(lp * scale, rdIn, timeSec, spinRad, scale);
        float heartPulse = 0.85 + 0.15 * sin(timeSec * mix(3.2, 10.5, exposed01));
        vec3 heartCol = mix(vec3(0.84, 0.56, 1.00), vec3(0.56, 0.96, 1.00), blindspot01);
        heartCol = mix(heartCol, vec3(1.00, 0.18, 0.48) * 1.45, exposed01);

        vec3 internalCol = crystalMid * transmittance * 0.92
                         + crystalGlow * (backGlint * 0.48)
                         + prismDisp * vec3(0.95, 0.72, 1.00) * 0.42
                         + heartCol * (heart * heartPulse * 0.72);
        crystalCol = mix(crystalCol, internalCol, refractionStrength * 0.82);
    }

    // Blindspot ice-cyan harmonic shimmer sweeping across crystal facets
    if (blindspot01 > 0.01) {
        float shimmer = pow(max(0.5 + 0.5 * sin(lp.y * 16.0 - timeSec * 7.5 + lp.x * 6.0), 1.0e-4), 4.0);
        crystalCol += vec3(0.45, 0.95, 1.00) * (shimmer * 0.38 * blindspot01);
    }

    // Exposed crimson-magenta fracture veins across all 8 faces
    if (crackIntensity > 0.01 && hitMat < 0.5) {
        float crack = evalExposedCracks(lpNorm, timeSec) * crackIntensity;
        vec3 crackCol = mix(vec3(1.00, 0.88, 1.00), vec3(1.00, 0.16, 0.48) * 1.45, exposed01);
        crystalCol = mix(crystalCol, crackCol, clamp(crack * 0.92, 0.0, 1.0));
    }

    crystalCol += crystalGlow * (fresnel * 0.58) + vec3(1.00, 0.93, 1.00) * (specCrystal * 0.88 + specBounce * 0.35);

    // Burnished antique lavender-bronze filigree metalwork with tangent-accurate specular & water-mirror bounce
    vec3 metalDark = vec3(0.20, 0.13, 0.27);
    vec3 metalMid  = vec3(0.60, 0.48, 0.65);
    vec3 metalSpecCol = vec3(1.00, 0.91, 0.97);
    vec3 metalCol = mix(metalDark, metalMid, clamp(0.30 + 0.70 * diffKey + 0.42 * diffBounce, 0.0, 1.0));
    metalCol = mix(metalCol, metalSpecCol, clamp(bevelHi * 0.64 + specMetal * 1.08 + specBounce + fresnel * 0.46, 0.0, 1.0));

    vec3 outShaded = mix(crystalCol, metalCol, metalMask);
    outShaded = mix(outShaded, vec3(0.09, 0.02, 0.16), inkBorder * 0.74);

    // Glowing peach-white & violet fracture interior on 8-octant shatter shards (Image 3)
    vec3 fractureGlow = mix(vec3(0.92, 0.52, 1.00), vec3(1.00, 0.88, 0.76), fresnel * 0.55 + 0.38);
    outShaded = mix(outShaded, fractureGlow * 1.38, hitMat);

    // Grazing-safe dark anime ink silhouette contour (flat bottom octahedron faces stay crisp even from -90 deg pitch)
    float inkOutline = smoothstep(0.012, 0.075, ndv);
    outShaded = mix(vec3(0.10, 0.02, 0.18), outShaded, inkOutline);

    // Sakuga Deflect Impact Frame inversion (Image 2)
    if (deflectFlash01 > 0.01) {
        vec3 flashCore = vec3(0.08, 0.02, 0.15);
        vec3 flashRim = vec3(1.00, 0.92, 1.00) * 1.48;
        vec3 impactCol = mix(flashRim, flashCore, smoothstep(0.10, 0.40, ndv) * (1.0 - metalMask * 0.72));
        outShaded = mix(outShaded, impactCol, deflectFlash01 * 0.92);
    }
    return outShaded;
}

void main() {
    float timeSec = SpiegelTime.x;
    float spinRad = SpiegelTime.y;
    float scale = max(SpiegelTime.w, 0.1);

    float exposed01 = clamp(SpiegelState.x, 0.0, 1.0);
    float blindspot01 = clamp(SpiegelState.y, 0.0, 1.0);
    float deflectFlash01 = clamp(SpiegelState.z, 0.0, 1.0);
    float shatter01 = clamp(SpiegelState.w, 0.0, 1.0);

    float boxHalf = max(CameraLocal.w, 1.0);
    float auraIntensity = max(SpiegelParams.x, 0.0);
    float spikeCount = max(SpiegelParams.y, 32.0);
    float flashSeed = SpiegelParams.z;
    float alphaScale = clamp(SpiegelParams.w, 0.0, 1.0);

    float passMode = QuadUp.w;
    float cloneCount = clamp(SpiegelAux.x, 0.0, 4.0);
    float sealRingEnergy = clamp(SpiegelAux.y, 0.0, 1.0);
    float crackIntensity = clamp(SpiegelAux.z, 0.0, 1.0);
    float refractionStrength = clamp(SpiegelAux.w, 0.0, 1.0);

    vec3 ro = CameraLocal.xyz;
    vec3 rdRaw = vLocalPos - ro;
    float rdLen = length(rdRaw);
    vec3 rd = vec3(0.0, 0.0, -1.0);
    if (rdLen > 1.0e-5) {
        rd = rdRaw / rdLen;
    }

    vec2 boxHit = intersectBox(ro, rd, boxHalf);
    float tStart = max(boxHit.x, 0.02);
    float tEnd = boxHit.y;
    if (tEnd <= tStart) {
        discard;
    }

    // =========================================================================
    // PASS A (passMode < 0.5): O(1) Analytic 3-Depth Parallax Sunburst Aura
    // Zero raymarch loops -> depth-true behind pillars/players!
    // =========================================================================
    if (passMode < 0.5) {
        float toCamLen = length(ro);
        vec3 camForward = vec3(0.0, 0.0, 1.0);
        if (toCamLen > 1.0e-4) {
            camForward = ro / toCamLen;
        }
        // Continuous pole-free minimal chord rotation from camera basis (QuadRight, QuadUp) -> camForward:
        // stays world-locked horizontally (zero yaw-pan twist) AND 100% smooth overhead at +-90 deg pitch!
        float qRightLen = max(length(QuadRight.xyz), 1.0e-5);
        float qUpLen = max(length(QuadUp.xyz), 1.0e-5);
        vec3 sRight = QuadRight.xyz / qRightLen;
        vec3 sUp = QuadUp.xyz / qUpLen;
        vec3 sBack = cross(sRight, sUp);
        float sBackLen = length(sBack);
        if (sBackLen > 1.0e-5) {
            sBack /= sBackLen;
        } else {
            sBack = camForward;
        }
        vec3 hAxis = sBack + camForward;
        float hLen2 = dot(hAxis, hAxis);
        vec3 camRight = -sRight;
        vec3 camUp = sUp;
        if (hLen2 > 1.0e-5) {
            camRight = normalize(sRight - hAxis * (2.0 * dot(sRight, camForward) / hLen2));
            camUp = normalize(cross(camForward, camRight));
        }

        vec4 auraAcc = vec4(0.0);
        float denom0 = dot(rd, camForward);
        if (abs(denom0) > 0.02) {
            // Primary plane at z = 0.0
            float tMid = -dot(ro, camForward) / denom0;
            if (tMid > 0.05 && tMid < tEnd + 0.6) {
                vec3 hp0 = ro + rd * tMid;
                vec2 q0 = vec2(dot(hp0, camRight), dot(hp0, camUp)) / scale;
                auraAcc = evalSunburstAura(q0, timeSec, spikeCount, exposed01, blindspot01, shatter01, auraIntensity, 0.0);

                // Back depth parallax layer (+0.18m behind center)
                vec3 nBack = normalize(camForward + camRight * 0.14 - camUp * 0.09);
                float denomB = dot(rd, nBack);
                if (abs(denomB) > 0.06) {
                    float tBack = -(dot(ro, nBack) + 0.18 * scale) / denomB;
                    if (tBack > 0.05) {
                        vec3 hpB = ro + rd * tBack;
                        vec2 qB = vec2(dot(hpB, camRight), dot(hpB, camUp)) / scale;
                        vec4 aB = evalSunburstAura(qB * 1.04, timeSec * 0.88 + 1.1, spikeCount * 0.72, exposed01, blindspot01, shatter01, auraIntensity * 0.56, 11.4);
                        float backW = aB.a * (1.0 - auraAcc.a);
                        auraAcc.rgb = auraAcc.rgb * auraAcc.a + aB.rgb * backW;
                        auraAcc.a = clamp(auraAcc.a + backW, 0.0, 1.0);
                        if (auraAcc.a > 1.0e-4) {
                            auraAcc.rgb /= auraAcc.a;
                        }
                    }
                }

                // Subtle front parallax shimmer layer (-0.08m in front of center)
                vec3 nFront = normalize(camForward - camRight * 0.10 + camUp * 0.07);
                float denomF = dot(rd, nFront);
                if (abs(denomF) > 0.06) {
                    float tFront = -(dot(ro, nFront) - 0.08 * scale) / denomF;
                    if (tFront > 0.05) {
                        vec3 hpF = ro + rd * tFront;
                        vec2 qF = vec2(dot(hpF, camRight), dot(hpF, camUp)) / scale;
                        float rF = length(qF);
                        if (rF < 1.65) {
                            vec4 aF = evalSunburstAura(qF * 1.18, timeSec * 1.12 - 0.8, spikeCount * 0.60, exposed01, blindspot01, shatter01, auraIntensity * 0.28, 23.7);
                            float frontW = aF.a * 0.35;
                            float newA = clamp(frontW + auraAcc.a * (1.0 - frontW), 0.0, 1.0);
                            if (newA > 1.0e-4) {
                                auraAcc.rgb = (aF.rgb * frontW + auraAcc.rgb * auraAcc.a * (1.0 - frontW)) / newA;
                            }
                            auraAcc.a = newA;
                        }
                    }
                }

                // Deflect / Impact Flash cross-slashes & hexagonal mirror wave
                if (deflectFlash01 > 0.01) {
                    vec4 slash = evalImpactSlash(q0, deflectFlash01, flashSeed);
                    auraAcc.rgb = mix(auraAcc.rgb, slash.rgb, slash.a);
                    auraAcc.a = clamp(auraAcc.a + slash.a * 0.88, 0.0, 1.0);
                }
            }
        }

        auraAcc.a *= alphaScale * vColor.a * ColorModulator.a;
        if (auraAcc.a < 0.015) {
            discard;
        }
        auraAcc.rgb *= vColor.rgb * ColorModulator.rgb;
        fragColor = auraAcc;
        return;
    }

    // =========================================================================
    // PASS B (passMode >= 0.5): Tight-Quad Full Raymarched Core + 3D Orbitals
    // =========================================================================
    float coreBound = mix(1.72, 2.68, clamp(shatter01, 0.0, 1.0)) * scale;
    float bProj = dot(ro, rd);
    float cDist2 = dot(ro, ro) - bProj * bProj;
    if (cDist2 >= coreBound * coreBound) {
        discard;
    }

    initPassBSceneData(timeSec, spinRad, scale, blindspot01, shatter01, cloneCount, sealRingEnergy);

    float halfChord = sqrt(max(coreBound * coreBound - cDist2, 0.0));
    float t = max(tStart, -bProj - halfChord);
    float tMaxCore = min(tEnd, -bProj + halfChord);
    float hitT = -1.0;
    float hitMat = 0.0;
    float hitEps = 0.0022 * scale;
    float minStep = 0.0012 * scale;

    for (int i = 0; i < 56; i++) {
        if (t > tMaxCore) break;
        vec3 p = ro + rd * t;
        vec2 res = mapScenePassB(p, scale, shatter01, sealRingEnergy);
        if (res.x < hitEps) {
            hitT = t;
            hitMat = res.y;
            break;
        }
        t += max(res.x * 0.92, minStep);
    }

    if (hitT < 0.0) {
        discard;
    }

    vec3 hp = ro + rd * hitT;
    vec3 n = calcNormalPassB(hp, scale, shatter01, sealRingEnergy);
    vec3 viewDir = -rd;
    float ndv = clamp(dot(n, viewDir), 0.0, 1.0);
    float fresnel = pow(max(1.0 - ndv, 1.0e-4), 2.8);

    vec3 keyDir = normalize(vec3(0.42, 0.76, 0.54));
    vec3 rimDir = normalize(vec3(-0.68, 0.25, -0.58));
    vec3 bounceDir = normalize(vec3(-0.24, -0.86, 0.45));
    vec3 halfRaw = keyDir + viewDir;
    float halfLen = length(halfRaw);
    vec3 halfKey = halfLen > 1.0e-4 ? (halfRaw / halfLen) : n;

    vec3 shaded;
    float outAlpha = 1.0;

    if (hitMat > 1.5 && hitMat < 2.5) {
        // Material 2.0: 3D Water-Mirror Seal Rings (translucent crystal rings, ice-cyan on BLINDSPOT)
        float ringDiff = clamp(clamp(dot(n, keyDir), 0.0, 1.0) + 0.42 * clamp(dot(n, bounceDir), 0.0, 1.0), 0.0, 1.0);
        float ringSpec = pow(max(clamp(dot(n, halfKey), 0.0, 1.0), 1.0e-4), 36.0);
        vec3 ringBase = mix(vec3(0.56, 0.24, 0.98), vec3(0.45, 0.91, 1.00), blindspot01);
        vec3 ringEdge = mix(vec3(0.95, 0.78, 1.00), vec3(0.86, 0.99, 1.00), blindspot01);
        float pulse = 0.85 + 0.15 * sin(timeSec * 5.0 + hp.y * 8.0);
        vec3 ringShaded = mix(ringBase * (0.55 + 0.45 * ringDiff), ringEdge * 1.25, clamp(fresnel * 0.85 + ringSpec, 0.0, 1.0)) * pulse;
        if (deflectFlash01 > 0.01) {
            ringShaded = mix(ringShaded, vec3(1.00, 0.95, 1.00) * 1.45, deflectFlash01 * 0.75);
        }
        float ringAlpha = clamp(0.76 * sealRingEnergy + fresnel * 0.22, 0.0, 0.96);

        // O(1) analytic check for the intact crystal core behind this translucent seal ring (eliminates X-ray cutouts!)
        shaded = ringShaded;
        outAlpha = ringAlpha;
        if (shatter01 <= 0.005) {
            vec4 behindCore = intersectOctahedronFrontFace(
                toCrystalLocal(ro),
                toCrystalLocal(rd),
                scale
            );
            if (behindCore.w > hitT) {
                vec3 hpCore = ro + rd * behindCore.w;
                vec3 nCore = normalize(fromCrystalLocalDir(behindCore.xyz));
                vec3 coreShaded = shadeCrystalSurface(
                    hpCore, nCore, rd, behindCore.w, 0.0,
                    timeSec, spinRad, scale, exposed01, blindspot01, deflectFlash01,
                    crackIntensity, refractionStrength, keyDir, rimDir, bounceDir, halfKey
                );
                shaded = mix(coreShaded, ringShaded, ringAlpha);
                outAlpha = 1.0;
            }
        }
    } else if (hitMat >= 2.5) {
        // Material 3.0: Orbiting 3D Mirror-Clone Satellite Crystal Shards
        float satDiff = clamp(clamp(dot(n, keyDir), 0.0, 1.0) + 0.42 * clamp(dot(n, bounceDir), 0.0, 1.0), 0.0, 1.0);
        float satSpec = pow(max(clamp(dot(n, halfKey), 0.0, 1.0), 1.0e-4), 48.0);
        vec3 satDark = mix(vec3(0.28, 0.10, 0.62), vec3(0.14, 0.46, 0.78), blindspot01);
        vec3 satBright = mix(vec3(0.88, 0.56, 1.00), vec3(0.68, 0.96, 1.00), blindspot01);
        satBright = mix(satBright, vec3(1.00, 0.38, 0.66), exposed01 * 0.7);
        shaded = mix(satDark, satBright, smoothstep(0.18, 0.55, satDiff)) + vec3(1.0, 0.94, 1.0) * (satSpec * 0.9 + fresnel * 0.55);
        float satInk = smoothstep(0.015, 0.090, ndv);
        shaded = mix(vec3(0.10, 0.02, 0.18), shaded, satInk);
        outAlpha = 0.96;
    } else {
        shaded = shadeCrystalSurface(
            hp, n, rd, hitT, hitMat,
            timeSec, spinRad, scale, exposed01, blindspot01, deflectFlash01,
            crackIntensity, refractionStrength, keyDir, rimDir, bounceDir, halfKey
        );
    }

    float finalAlpha = outAlpha * alphaScale * vColor.a * ColorModulator.a;
    if (finalAlpha < 0.015) {
        discard;
    }

    fragColor = vec4(shaded * vColor.rgb * ColorModulator.rgb, finalAlpha);
}
