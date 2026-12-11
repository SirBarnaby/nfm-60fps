package nfm.lit.gpu;

import java.util.List;

/**
 * The renderer's HLSL shaders. They are compiled to Direct3D bytecode when
 * the game is built ({@link ShaderBaker}) and packed into madness.jar; a
 * shader whose baked copy is missing or was compiled from other source is
 * compiled when the game starts instead ({@link HlslCompiler}). This class
 * holds only strings, so baking needs neither bgfx nor a graphics card.
 */
final class Shaders {

    private Shaders() {
    }

    /** A shader: its name, its HLSL (entry point main) and the profile it is compiled for. */
    record Source(String name, String hlsl, String target) {
    }

    static final String PICTURE_VS = """
            struct In { float2 pos : POSITION; float2 uv : TEXCOORD0; };
            struct Out { float4 pos : SV_POSITION; float2 uv : TEXCOORD0; };
            Out main(In i) { Out o; o.pos = float4(i.pos, 0.0, 1.0); o.uv = i.uv; return o; }
            """;
    /**
     * The picture's colour at {@code uv}: sampled, or, while u_down[1].z is
     * on, the exact average of the texels under the window's pixel, for a
     * scene drawn larger than it is shown (supersampling). u_down[0] is the
     * texture's size in texels (xy) and how many texels across and down one
     * pixel covers (zw); u_down[1].xy is the part of the texture the scene
     * was drawn in. Each texel counts by how much of it the pixel covers, so
     * 1.41 or 2.83 texels a pixel are averaged as cleanly as 2.
     */
    private static final String FETCH = """
            float4 fetch(float2 uv)
            {
                if (u_down[1].z <= 0.0)
                {
                    return s_pictureTexture.Sample(s_pictureSampler, uv);
                }
                float2 centre = uv * u_down[0].xy;
                float2 lo = centre - 0.5 * u_down[0].zw;
                float2 hi = centre + 0.5 * u_down[0].zw;
                int2 first = max(int2(floor(lo)), int2(0, 0));
                int2 last = min(int2(ceil(hi)) - 1, int2(u_down[1].xy) - 1);
                float4 sum = 0.0;
                float total = 0.0;
                [loop] for (int y = first.y; y <= min(last.y, first.y + 7); y++)
                {
                    float wy = min(y + 1.0, hi.y) - max((float) y, lo.y);
                    [loop] for (int x = first.x; x <= min(last.x, first.x + 7); x++)
                    {
                        float w = wy * (min(x + 1.0, hi.x) - max((float) x, lo.x));
                        sum += s_pictureTexture.Load(int3(x, y, 0)) * w;
                        total += w;
                    }
                }
                return total > 0.0 ? sum / total : s_pictureTexture.Sample(s_pictureSampler, uv);
            }
            """;
    static final String PICTURE_FS = """
            Texture2D s_pictureTexture : register(t0);
            SamplerState s_pictureSampler : register(s0);
            cbuffer Uniforms : register(b0) { float4 u_down[2]; };
            """ + FETCH + """
            float4 main(float4 pos : SV_POSITION, float2 uv : TEXCOORD0) : SV_TARGET
            {
                return float4(fetch(uv).rgb, 1.0);
            }
            """;
    /**
     * Shows the picture on an scRGB swap chain, whose 1.0 is 80 nits: its
     * sRGB colours made linear and scaled to paper white (u_hdr.x), and the
     * glow in its alpha brightened by up to u_hdr.y more. When the brightest
     * glow would pass the display's peak (u_hdr.z nits, 0 for unknown), the
     * highlights roll off into it along the BT.2390 curve, in PQ, on the
     * brightest of the three channels so the hue stays; nothing at or below
     * paper white changes.
     */
    static final String HDR_FS = """
            Texture2D s_pictureTexture : register(t0);
            SamplerState s_pictureSampler : register(s0);
            cbuffer Uniforms : register(b0) { float4 u_hdr; float4 u_down[2]; };
            """ + FETCH + """
            float3 toLinear(float3 c)
            {
                return c <= 0.04045 ? c / 12.92 : pow(max((c + 0.055) / 1.055, 0.0), 2.4);
            }
            float pq(float nits)
            {
                float y = pow(max(nits, 0.0) / 10000.0, 0.1593017578125);
                return pow((0.8359375 + 18.8515625 * y) / (1.0 + 18.6875 * y), 78.84375);
            }
            float pqNits(float e)
            {
                float p = pow(max(e, 0.0), 1.0 / 78.84375);
                return 10000.0 * pow(max(p - 0.8359375, 0.0) / (18.8515625 - 18.6875 * p), 1.0 / 0.1593017578125);
            }
            float4 main(float4 pos : SV_POSITION, float2 uv : TEXCOORD0) : SV_TARGET
            {
                float4 c = fetch(uv);
                float3 rgb = toLinear(c.rgb) * u_hdr.x * (1.0 + c.a * u_hdr.y);
                float brightest = u_hdr.x * 80.0 * (1.0 + u_hdr.y);
                float m = max(rgb.r, max(rgb.g, rgb.b)) * 80.0;
                if (u_hdr.z > 0.0 && brightest > u_hdr.z && m > u_hdr.x * 80.0)
                {
                    float source = pq(brightest);
                    float e = pq(m) / source;
                    float top = pq(u_hdr.z) / source;
                    float knee = clamp(1.5 * top - 0.5, pq(u_hdr.x * 80.0) / source, top);
                    if (e > knee)
                    {
                        float t = (e - knee) / (1.0 - knee);
                        float t2 = t * t;
                        float t3 = t2 * t;
                        float p = (2.0 * t3 - 3.0 * t2 + 1.0) * knee + (t3 - 2.0 * t2 + t) * (1.0 - knee)
                                + (3.0 * t2 - 2.0 * t3) * top;
                        rgb *= pqNits(min(p, top) * source) / m;
                    }
                }
                return float4(rgb, 1.0);
            }
            """;
    static final String OVERLAY_FS = """
            Texture2D s_pictureTexture : register(t0);
            SamplerState s_pictureSampler : register(s0);
            float4 main(float4 pos : SV_POSITION, float2 uv : TEXCOORD0) : SV_TARGET
            {
                return s_pictureTexture.Sample(s_pictureSampler, uv);
            }
            """;
    static final String COLOR_VS = """
            struct In { float2 pos : POSITION; float4 col : COLOR0; float2 edge : TEXCOORD0; };
            struct Out { float4 pos : SV_POSITION; float4 col : COLOR0; float2 edge : TEXCOORD0; };
            Out main(In i)
            {
                Out o; o.pos = float4(i.pos, 0.0, 1.0); o.col = i.col; o.edge = i.edge; return o;
            }
            """;
    /**
     * Solid colour; on an antialiased line, edge.x runs -1 to 1 across it and
     * edge.y is its half width in pixels, so a pixel at distance d from its
     * middle is covered by half width - d. The colour's alpha is how much of
     * the polygon's pixels it covers (SceneList.DITHER): below 1 only the
     * pixels whose place in a 4x4 ordered (Bayer) pattern is under it are
     * drawn, so an extra's see-through smoke keeps the scene opaque.
     */
    static final String COLOR_FS = """
            static const float BAYER[16] = { 0.0, 8.0, 2.0, 10.0, 12.0, 4.0, 14.0, 6.0,
                                             3.0, 11.0, 1.0, 9.0, 15.0, 7.0, 13.0, 5.0 };
            float4 main(float4 pos : SV_POSITION, float4 col : COLOR0, float2 edge : TEXCOORD0) : SV_TARGET
            {
                if (col.a < 0.999) {
                    uint2 cell = uint2(pos.xy) & 3u;
                    if (col.a * 16.0 <= BAYER[cell.y * 4u + cell.x] + 0.5) {
                        discard;
                    }
                }
                return float4(col.rgb, saturate(edge.y * (1.0 - abs(edge.x))));
            }
            """;

    /**
     * A kept scene's vertex, placed for the frame on the card (see
     * SceneGeometry#buildProjected): refs names the points its x and y come
     * from (refs.xy; refs.zw is a line's other end), role says what it is.
     * Each point is three texels of s_points (its kind and its recorded
     * values), placed as RetainedScene places it: turned and projected by
     * the camera in u_cam, or moved with car slot s by u_car[4s..4s+3].
     * u_cam: [cx, cy, cz, focus], [sin, cos yaw, sin, cos pitch], [camera
     * move, trail share], [top, bottom, 2 / width, 2 / height], [pixel scale,
     * where the scene's top left is in the picture: a split-screen pane's
     * corner, 0, 0 for the whole picture].
     */
    static final String PROJECTED_VS = """
            Texture2D<float4> s_pointsTexture : register(t0);
            cbuffer Uniforms : register(b0) { float4 u_cam[5]; float4 u_car[204]; };
            struct In { float2 pos : POSITION; float4 col : COLOR0; float4 refs : TEXCOORD0; float role : TEXCOORD1; };
            struct Out { float4 pos : SV_POSITION; float4 col : COLOR0; float2 edge : TEXCOORD0; float2 depth : TEXCOORD1; };

            float4 texel(uint id, uint t)
            {
                uint i = id * 3u + t;
                return s_pointsTexture.Load(int3(i % 3072u, i / 3072u, 0));
            }

            float3 project(float3 p, float nearZ)
            {
                precise float cx = u_cam[0].x, cy = u_cam[0].y, cz = u_cam[0].z, focus = u_cam[0].w;
                precise float dx = p.x - cx;
                precise float dz = p.z - cz;
                precise float x = cx + dx * u_cam[1].y - dz * u_cam[1].x;
                precise float z = cz + dx * u_cam[1].x + dz * u_cam[1].y;
                precise float dy = p.y - cy;
                dz = z - cz;
                precise float y = cy + dy * u_cam[1].w - dz * u_cam[1].z;
                z = cz + dy * u_cam[1].z + dz * u_cam[1].w;
                precise float zx = max(z, cz);
                precise float zy = max(z, nearZ);
                return float3((zx - focus) * (cx - x) / zx + x, (zy - focus) * (cy - y) / zy + y, z);
            }

            float3 placeBasic(uint id, float4 a, float4 b)
            {
                int kind = (int) a.x;
                float cz = u_cam[0].z;
                if (kind == 0) {
                    return project(a.yzw + u_cam[2].xyz * b.x, b.y);
                }
                if (kind == 1 || kind == 2) {
                    uint s = (uint) a.y * 4u;
                    float4 t03 = u_car[s + 1u];
                    float4 t47 = u_car[s + 2u];
                    float4 t89 = u_car[s + 3u];
                    precise float x = a.z, y = a.w, z = b.x;
                    if (kind == 1) {
                        precise float wx = b.y, wy = b.z, wz = b.w;
                        if (wy == 1.0e9 && wx == 0.0 && wz == 0.0) {
                            // a body corner on its springs (RetainedScene.carBody): rolled, pitched about the axles, lowered
                            float axle = texel(id, 2u).x;
                            float4 pose = float4(u_car[s].w, u_car[s + 3u].zw, 0.0);
                            float sp, cp, sr, cr;
                            sincos(pose.x, sp, cp);
                            sincos(pose.y, sr, cr);
                            precise float py = y - axle;
                            precise float rx = x * cr - py * sr;
                            precise float ry = x * sr + py * cr;
                            x = rx;
                            y = ry * cp - z * sp + axle + pose.z;
                            z = ry * sp + z * cp;
                        }
                        if (wz != 0.0) {
                            precise float da = y - wy, db = z - wz;
                            y = wy + da * t89.y - db * t89.x;
                            z = wz + da * t89.x + db * t89.y;
                        }
                        if (wx != 0.0) {
                            precise float da = x - wx, db = z - wz;
                            x = wx + da * t47.w - db * t47.z;
                            z = wz + da * t47.z + db * t47.w;
                        }
                    }
                    precise float x1 = x * t03.y - y * t03.x;
                    precise float y1 = x * t03.x + y * t03.y;
                    precise float y2 = y1 * t03.w - z * t03.z;
                    precise float z2 = y1 * t03.z + z * t03.w;
                    precise float x3 = x1 * t47.y - z2 * t47.x;
                    precise float z3 = x1 * t47.x + z2 * t47.y;
                    float3 car = u_car[s].xyz;
                    if (kind == 1) {
                        return project(float3(x3, y2, z3) + car, cz);
                    }
                    return project(float3(x3 + car.x, b.y + u_cam[2].y, z3 + car.z), cz);
                }
                if (kind == 3) {
                    precise float cy = u_cam[0].y;
                    precise float height = a.y + (a.w != 0.0 ? u_cam[2].y : 0.0);
                    precise float dy = height - cy;
                    precise float dz = a.z - cz;
                    precise float y = cy + dy * u_cam[1].w - dz * u_cam[1].z;
                    precise float z = cz + dy * u_cam[1].z + dz * u_cam[1].w;
                    precise float zy = max(z, 10.0);
                    precise float screen = (zy - u_cam[0].w) * (cy - y) / zy + y;
                    return float3(0.0, clamp(screen, u_cam[3].x, u_cam[3].y), z);
                }
                if (kind == 8) {
                    // an offset from a car's middle that does not turn with it (RetainedScene.CAR_AT)
                    return project(float3(a.z, a.w, b.x) + u_car[(uint) a.y * 4u].xyz, cz);
                }
                if (kind == 7) {
                    // an extra's particle: where it is at the frame's moment, from the last real tick
                    precise float s = u_cam[2].w - b.w;
                    return project(a.yzw + b.xyz * s + u_cam[2].xyz, cz);
                }
                if (kind == 9) {
                    // a corner of a tumbling piece (RetainedScene.TURNING): moved with the piece's middle, a point
                    // of kind 7, and turned about it by the frame's share of the piece's turn in a tick
                    uint m = (uint) a.y;
                    float4 ma = texel(m, 0u);
                    float4 mb = texel(m, 1u);
                    precise float s = u_cam[2].w - mb.w;
                    precise float3 p = float3(a.z, a.w, b.x) + mb.xyz * s + u_cam[2].xyz;
                    precise float3 w = b.yzw * s;
                    precise float angle = sqrt(w.x * w.x + w.y * w.y + w.z * w.z);
                    if (s != 0.0 && angle != 0.0) {
                        precise float3 k = w / angle;
                        precise float3 r = float3(a.z, a.w, b.x) - ma.yzw;
                        float sn, cs;
                        sincos(angle, sn, cs);
                        precise float along = k.x * r.x + k.y * r.y + k.z * r.z;
                        p += sn * cross(k, r) + (1.0 - cs) * (k * along - r);
                    }
                    return project(p, cz);
                }
                return float3(a.y, a.z, 0.0); // a value the game worked out itself
            }

            float3 place(uint id)
            {
                float4 a = texel(id, 0u);
                float4 b = texel(id, 1u);
                int kind = (int) a.x;
                if (kind != 4 && kind != 5) {
                    return placeBasic(id, a, b);
                }
                precise float x = a.z, y = a.w;
                if (kind == 5) {
                    float4 c = texel(id, 2u);
                    x = b.w + (x - b.w) * u_cam[2].w;
                    y = c.x + (y - c.x) * u_cam[2].w;
                }
                uint anchor = (uint) a.y;
                float4 anchorA = texel(anchor, 0u);
                float4 anchorB = texel(anchor, 1u);
                float3 at = placeBasic(anchor, anchorA, anchorB);
                // its depth: as near as what it belongs to reaches (RetainedScene.reach), kept by an anchor in the
                // world or by a car's middle
                int anchorKind = (int) anchorA.x;
                float depth = at.z - (anchorKind == 0 || anchorKind == 8 ? anchorB.w : 0.0);
                float cz = u_cam[0].z;
                if (b.z < 10.0 || at.z < 10.0) {
                    return float3(x, y, depth); // behind the camera: left where it was
                }
                precise float scale = max(b.z, cz) / max(at.z, cz);
                return float3(at.x + (x - b.x) * scale, at.y + (y - b.y) * scale, depth);
            }

            // a corner: x from point refX, y from point refY, and its depth from refX, or from refY where refX is a value
            // the game worked out on screen (RetainedScene.writeDepths)
            float3 corner(float refX, float refY)
            {
                float3 p = place((uint) refX);
                if (refY == refX) {
                    return p;
                }
                float3 q = place((uint) refY);
                return float3(p.x, q.y, (int) texel((uint) refX, 0u).x == 6 ? q.z : p.z);
            }

            // how near a depth is, 1 at the nearest the game projects at (cz) and less farther off: as 1 / depth, it
            // runs evenly across a flat polygon's picture
            float nearness(float z)
            {
                return u_cam[0].z / max(z, u_cam[0].z);
            }

            Out main(In i)
            {
                int role = (int) (i.role + 0.5);
                // a polygon on the lens (role + 100: a corner kept as a value) and a rectangle fixed in the picture
                // are drawn over what is there; a mark laid on a surface (role + 200: a car's shadow) is tested as
                // anything is, but writes no depth (SceneList.MARK); a sky or ground band (role + 300) lies behind
                // everything: drawn only where nothing with a depth is, and writes none
                bool depthless = role / 100 == 1 || role == 1;
                bool mark = role / 100 == 2;
                bool far = role / 100 == 3;
                role = role % 100;
                float cz = u_cam[0].z;
                float2 p = i.pos;
                float2 edge = float2(0.0, 1.0);
                float near = 1.0; // how near the vertex is (nearness)
                bool clamped = false; // a corner nearer than the game projects at: no perspective there
                if (role == 0) {
                    float3 c = corner(i.refs.x, i.refs.y);
                    p = c.xy + 0.25;
                    near = nearness(c.z);
                    clamped = c.z < cz;
                } else if (role == 2) {
                    // a share of the way along the edge between two corners (a polygon cut in bands)
                    float3 a = corner(i.refs.x, i.refs.y);
                    float3 b = corner(i.refs.z, i.refs.w);
                    precise float2 d = b.xy - a.xy;
                    p = a.xy + d * i.pos.x + 0.25;
                    near = lerp(nearness(a.z), nearness(b.z), i.pos.x);
                    clamped = min(a.z, b.z) < cz;
                } else if (role == 3) {
                    // where edges a-b and c-d cross now (a polygon cut in bands): the bands either side meet there
                    float3 a3 = corner(i.refs.x, i.refs.x);
                    float3 b3 = corner(i.refs.y, i.refs.y);
                    float3 c3 = corner(i.refs.z, i.refs.z);
                    float3 d3 = corner(i.refs.w, i.refs.w);
                    float2 a = a3.xy;
                    float2 b = b3.xy;
                    float2 c = c3.xy;
                    float2 d = d3.xy;
                    precise float2 ab = b - a;
                    precise float2 cd = d - c;
                    precise float2 ac = c - a;
                    precise float den = ab.x * cd.y - ab.y * cd.x;
                    // kept between where a-b meets the cuts either side (pos), so the bands cannot fold
                    precise float share = den != 0.0 ? clamp((ac.x * cd.y - ac.y * cd.x) / den, i.pos.x, i.pos.y)
                            : (i.pos.x + i.pos.y) * 0.5;
                    p = a + ab * share + 0.25;
                    near = lerp(nearness(a3.z), nearness(b3.z), share);
                    clamped = min(min(a3.z, b3.z), min(c3.z, d3.z)) < cz;
                } else if (role >= 10) {
                    int k = role % 10;
                    float3 a3 = corner(i.refs.x, i.refs.y);
                    float3 b3 = corner(i.refs.z, i.refs.w);
                    float2 a = a3.xy;
                    float2 b = b3.xy;
                    near = nearness(k == 0 || k == 3 ? a3.z : b3.z);
                    precise float2 d = b - a;
                    float len = sqrt(d.x * d.x + d.y * d.y);
                    if (role >= 20 && len != 0.0) {
                        // antialiased: half a pixel past each end, fading over a pixel either side
                        float2 u = d / len;
                        float2 s = a + 0.5 - u * 0.5;
                        float2 t = b + 0.5 + u * 0.5;
                        float ps = u_cam[4].x;
                        float halfWidth = ps / 2.0 + 0.5;
                        float2 n = float2(-u.y, u.x) * (halfWidth / ps);
                        p = (k == 0 ? s - n : k == 1 ? t - n : k == 2 ? t + n : s + n);
                        edge = float2(k < 2 ? -1.0 : 1.0, halfWidth);
                    } else if (d.x == 0.0 && d.y == 0.0) {
                        p = a + float2(k == 1 || k == 2 ? 1.0 : 0.0, k >= 2 ? 1.0 : 0.0);
                    } else {
                        bool wide = abs(d.x) >= abs(d.y);
                        precise float e = 0.5 / (wide ? abs(d.x) : abs(d.y));
                        float2 s = a + 0.5 - d * e;
                        float2 t = b + 0.5 + d * e;
                        float2 from = k == 0 || k == 3 ? s : t;
                        float side = k < 2 ? -0.5 : 0.5;
                        p = from + (wide ? float2(0.0, side) : float2(side, 0.0));
                    }
                }
                Out o;
                p += u_cam[4].yz;
                // the depth test (DEPTH_FS, then this colour pass tested against it): how near the vertex is, 1 for a
                // polygon on the lens, which nothing hides, 0 for a band behind everything; only a polygon's own
                // corners all placed in perspective hide what lies behind (depth.x 1), not a line, a mark or a band,
                // and depth.y carries cz to the depth pass
                o.pos = float4(p.x * u_cam[3].z - 1.0, 1.0 - p.y * u_cam[3].w, far ? 0.0 : depthless ? 1.0 : near, 1.0);
                o.col = i.col;
                o.edge = edge;
                o.depth = float2(far || depthless || mark || clamped || role >= 10 ? 0.0 : 1.0, cz);
                return o;
            }
            """;

    /**
     * The depth pass of a kept scene placed on the card, before its colours
     * (the owner, 2026-12-06: "Snow holes, then a depth test"): each pixel a
     * polygon covers keeps the nearest depth drawn there, pushed back by 1%
     * and a unit, as the draw-order probe (test/order.py) tells what lies
     * behind what; the colour pass then draws only what is no farther off
     * than that, in the game's order, so nothing far is drawn over what is
     * near it and what lies together keeps the game's order. Depths are as
     * near as they are, 1 / depth (nearness): the pushed back one, cz / (1.01
     * depth + 1), is cz n / (1.01 cz + n) for nearness n, never nearer than
     * the polygon. A pixel the colour pass leaves out (COLOR_FS's pattern),
     * a polygon on the lens, a sky or ground band, a line, a mark laid on a surface (a car's
     * shadow, SceneList.MARK) and a polygon with a corner nearer than the
     * game projects at keep nothing: depth 0, which never passes, so a
     * polygon filled with the stencil still clears it there. Its position is
     * read at the centroid of the pixel's covered samples: Direct3D 11 takes
     * a pixel shader that writes a depth no farther than the polygon's
     * (SV_DepthLessEqual) only so, unless it runs once a sample.
     */
    static final String DEPTH_FS = """
            static const float BAYER[16] = { 0.0, 8.0, 2.0, 10.0, 12.0, 4.0, 14.0, 6.0,
                                             3.0, 11.0, 1.0, 9.0, 15.0, 7.0, 13.0, 5.0 };
            float main(noperspective centroid float4 pos : SV_POSITION, float4 col : COLOR0, float2 edge : TEXCOORD0,
                       float2 depth : TEXCOORD1) : SV_DepthLessEqual
            {
                if (depth.x < 0.9999) {
                    return 0.0;
                }
                if (col.a < 0.999) {
                    uint2 cell = uint2(pos.xy) & 3u;
                    if (col.a * 16.0 <= BAYER[cell.y * 4u + cell.x] + 0.5) {
                        return 0.0;
                    }
                }
                return depth.y * pos.z / (1.01 * depth.y + pos.z);
            }
            """;

    /**
     * The helmet cam's darkened edges (see GpuDisplay#setVignette), drawn
     * with COLOR_VS over one area of the scene: edge runs -1 to 1 across it
     * each way, the colour's alpha is how dark it gets at most. Clear in the
     * middle, darkening from VIGNETTE_CLEAR of the way out to the corners, so
     * the edges' middles take part of it and the corners all of it.
     */
    static final String VIGNETTE_FS = """
            static const float VIGNETTE_CLEAR = 0.55;
            static const float VIGNETTE_DARK = 1.4;
            float4 main(float4 pos : SV_POSITION, float4 col : COLOR0, float2 edge : TEXCOORD0) : SV_TARGET
            {
                float outward = smoothstep(VIGNETTE_CLEAR, VIGNETTE_DARK, length(edge));
                return float4(0.0, 0.0, 0.0, col.a * outward);
            }
            """;

    static final Source PICTURE_VERTEX = new Source("picture_vs", PICTURE_VS, "vs_5_0");
    static final Source PICTURE_FRAGMENT = new Source("picture_fs", PICTURE_FS, "ps_5_0");
    static final Source OVERLAY_FRAGMENT = new Source("overlay_fs", OVERLAY_FS, "ps_5_0");
    static final Source COLOR_VERTEX = new Source("color_vs", COLOR_VS, "vs_5_0");
    static final Source COLOR_FRAGMENT = new Source("color_fs", COLOR_FS, "ps_5_0");
    static final Source HDR_FRAGMENT = new Source("hdr_fs", HDR_FS, "ps_5_0");
    static final Source PROJECTED_VERTEX = new Source("projected_vs", PROJECTED_VS, "vs_5_0");
    static final Source DEPTH_FRAGMENT = new Source("depth_fs", DEPTH_FS, "ps_5_0");
    static final Source VIGNETTE_FRAGMENT = new Source("vignette_fs", VIGNETTE_FS, "ps_5_0");

    /** Every shader, for baking. */
    static final List<Source> ALL = List.of(PICTURE_VERTEX, PICTURE_FRAGMENT, OVERLAY_FRAGMENT, COLOR_VERTEX,
            COLOR_FRAGMENT, HDR_FRAGMENT, PROJECTED_VERTEX, VIGNETTE_FRAGMENT, DEPTH_FRAGMENT);
}
