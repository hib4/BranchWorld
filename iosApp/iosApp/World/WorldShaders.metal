// BranchWorld's island shading for RealityKit on iOS, ported from the Kool renderer's shaders (renderer/koolMain) so
// the world looks the same on every platform. Every material is unlit: these functions do the lighting themselves,
// reading sun, fill, haze and wind from a 16×1 lighting texture that Kotlin updates when the weather changes
// (renderer/iosMain stage/StageData.kt lightingTexels).

#include <metal_stdlib>
#include <RealityKit/RealityKit.h>

using namespace metal;

namespace {

struct Light {
    float3 sunDirection;
    float strength;
    float3 sunColor;
    float fill;
    float3 fillColor;
    float recharge;    // the watershed's fill, 0..1: rivers rise after rain
    float4 mist;
    float3 fillDirection;
    float meadowWind;
    float3 water;      // sun, twilight, rain
    float canopyWind;
    float3 haze;
    float motion;      // 0 while the player asks for reduced motion
    float3 meadowTint;
    // The clay light (renderer/lighting ClayLight.kt).
    float3 claySun;
    float rimStrength;
    float3 claySky;
    float3 clayGround;
    float3 clayFill;
    float3 clayRim;
    // The air (renderer/lighting Atmosphere.kt); its horizon colour is the haze above.
    float3 zenith;
    float airThickness;
    float3 glow;
    float glowStrength;
};

// The air's thickness is packed as a fraction of this many units (StageData AIR_THICKNESS_SCALE).
constant float AirThicknessScale = 128.0;

float4 texel(texture2d<half> lighting, uint index) {
    return float4(lighting.read(uint2(index, 0)));
}

Light readLight(texture2d<half> lighting) {
    Light light;
    float4 a = texel(lighting, 0);
    light.sunDirection = normalize(a.xyz * 2.0 - 1.0);
    light.strength = a.w * 2.0;
    float4 b = texel(lighting, 1);
    light.sunColor = b.xyz;
    light.fill = b.w;
    float4 c = texel(lighting, 2);
    light.fillColor = c.xyz;
    light.recharge = c.w;
    light.mist = texel(lighting, 3);
    float4 e = texel(lighting, 4);
    light.fillDirection = normalize(e.xyz * 2.0 - 1.0);
    light.meadowWind = e.w / 10.0;
    float4 f = texel(lighting, 5);
    light.water = f.xyz;
    light.canopyWind = f.w / 10.0;
    float4 g = texel(lighting, 6);
    light.haze = g.xyz;
    light.motion = g.w;
    light.meadowTint = texel(lighting, 7).xyz * 1.1;
    float4 h = texel(lighting, 8);
    light.claySun = h.xyz * 2.0;
    light.rimStrength = h.w;
    float4 i = texel(lighting, 9);
    light.claySky = i.xyz;
    light.clayGround = texel(lighting, 10).xyz;
    light.clayFill = texel(lighting, 11).xyz;
    light.clayRim = texel(lighting, 12).xyz;
    float4 m = texel(lighting, 13);
    light.zenith = m.xyz;
    light.airThickness = max(m.w * AirThicknessScale, 1.0);
    float4 n = texel(lighting, 14);
    light.glow = n.xyz;
    light.glowStrength = n.w;
    return light;
}

// The curved far sea (renderer/geometry HorizonBend.kt): the island and the water near it lie flat; past the flat core
// the open sea rolls over the rim of a sphere down to a soft horizon. A JVM test checks these constants against
// HorizonBend.kt and Atmosphere.kt; change them together.
constant float HorizonRadius = 150.0;
constant float HorizonFlatCore = 13.0;
constant float AirClear = 18.0;
constant float AirShell = 12.0;
constant float AirHorizonBand = 0.035;
constant float AirMistHeight = 0.35;
// 1 while far land and sea take haze, 0 while it is off (Atmosphere.kt AIR_HAZE).
constant float AirHaze = 1.0;
constant float AirMinFacing = 0.005;
constant float AirGrazeReach = 16.0;
constant float SkySpan = 1.15;
constant float SunHalo = 6.0;
constant float SunCore = 48.0;

/// Where the camera is, from the world-to-view matrix.
float3 eyeOf(float4x4 worldToView) {
    float3 t = worldToView[3].xyz;
    return -float3(dot(worldToView[0].xyz, t), dot(worldToView[1].xyz, t), dot(worldToView[2].xyz, t));
}

/// Where the flat point p is drawn (HorizonBend.bend). Within the flat core the angle is zero and the reach one.
float3 horizonPoint(float3 p) {
    float d = max(length(p.xz), 0.00001);
    float theta = max(d - HorizonFlatCore, 0.0) / HorizonRadius;
    float reach = (min(d, HorizonFlatCore) + (HorizonRadius + p.y) * sin(theta)) / d;
    float halfTurn = sin(theta * 0.5);
    float drop = 2.0 * HorizonRadius * halfTurn * halfTurn;
    return float3(p.x * reach, p.y * cos(theta) - drop, p.z * reach);
}

/// The unit normal n at the flat point p, turned as the ground there turns (HorizonBend.bendNormal).
float3 horizonNormal(float3 p, float3 n) {
    float d = max(length(p.xz), 0.00001);
    float2 way = p.xz / d;
    float theta = max(d - HorizonFlatCore, 0.0) / HorizonRadius;
    float s = sin(theta);
    float c = cos(theta);
    float along = dot(n.xz, way);
    float shift = along * c + n.y * s - along;
    return float3(n.x + way.x * shift, n.y * c - along * s, n.z + way.y * shift);
}

/// The ground's outward unit normal under the drawn point q (HorizonBend.surfaceNormal).
float3 horizonUp(float3 q) {
    float d = max(length(q.xz), 0.00001);
    if (d <= HorizonFlatCore) return float3(0.0, 1.0, 0.0);
    float3 rim = float3(q.x / d * HorizonFlatCore, -HorizonRadius, q.z / d * HorizonFlatCore);
    return normalize(q - rim);
}

/// How far below the eye's horizontal the sea horizon lies looking along dir (HorizonBend.horizonDip).
float horizonDip(float3 eye, float3 dir) {
    float2 way = normalize(dir.xz + float2(0.00001, 0.0));
    float ahead = HorizonFlatCore - dot(eye.xz, way);
    float drop = HorizonRadius + eye.y;
    float toCenter = sqrt(ahead * ahead + drop * drop);
    return max(atan2(drop, ahead) - asin(clamp(HorizonRadius / toCenter, -1.0, 1.0)), 0.0);
}

/// The air's colour along dir at the horizon (Atmosphere.horizonColor).
float3 horizonColor(float3 dir, Light light) {
    float toward = max(dot(dir, -light.sunDirection), 0.0);
    float scatter = 0.6 * pow(toward, SunHalo) + 0.4 * pow(toward, SunCore);
    return light.haze + light.glow * (scatter * light.glowStrength);
}

/// The sea's horizon mist over the drawn point world seen from eye (Atmosphere.kt seaMist): read at the point's foot on
/// the sea and thinned by its height, so an island's shore melts with the water beside it and its hills stay clear.
float seaMist(float3 world, float3 eye) {
    float d = max(length(world.xz), 0.00001);
    float across = max(d - HorizonFlatCore, 0.0);
    float up = world.y + HorizonRadius;
    float altitude = sqrt(across * across + up * up) - HorizonRadius;
    float flatReach = min(d, HorizonFlatCore) + atan2(across, up) * HorizonRadius;
    float2 way = world.xz / d;
    float3 foot = horizonPoint(float3(way.x * flatReach, 0.0, way.y * flatReach));
    float3 toFoot = foot - eye;
    float distance = max(length(toFoot), 0.0001);
    float3 dir = toFoot / distance;
    // A foot hidden behind the curve of the sea lies past the horizon and takes its full mist.
    float hidden = step(dot(eye - foot, horizonUp(foot)), 0.0);
    float below = (-asin(clamp(dir.y, -1.0, 1.0)) - horizonDip(eye, dir)) * (1.0 - hidden);
    float melt = (1.0 - smoothstep(0.0, AirHorizonBand, abs(below)))
        * smoothstep(AirClear, AirClear + AirGrazeReach, distance);
    return melt * exp(-max(altitude, 0.0) / AirMistHeight);
}

/// A drawn point's colour veiled by the air between it and the eye (Atmosphere.aerial): the air along the view, then
/// the sea's horizon mist (seaMist). Land, plants and water all take it alike.
float3 aerial(float3 color, float3 world, float3 eye, Light light) {
    if (AirHaze < 0.5) return color;
    float3 toPoint = world - eye;
    float distance = max(length(toPoint), 0.0001);
    float3 dir = toPoint / distance;
    float facing = clamp(-dot(dir, horizonUp(world)), AirMinFacing, 1.0);
    float path = min(distance, AirShell / facing);
    float haze = 1.0 - exp(-max(path - AirClear, 0.0) / light.airThickness);
    float mist = seaMist(world, eye);
    return mix(color, horizonColor(dir, light), 1.0 - (1.0 - haze) * (1.0 - mist));
}

// The matte clay light every solid surface takes (Kool ClayShader, renderer/lighting ClayLight.kt): a sun that wraps
// past the terminator, a sky-to-ground ambient, a cool fill and a faint warm rim, in display colours. A JVM test checks
// these three constants against ClayLight.kt; change them together.
constant float ClayWrap = 0.6;
constant float ClayRimPower = 3.0;
constant float ClayShoulder = 0.8;

float3 clay(float3 base, float3 normal, float3 toEye, Light light) {
    float up = normal.y * 0.5 + 0.5;
    float wrap = clamp((dot(normal, -light.sunDirection) + ClayWrap) / (1.0 + ClayWrap), 0.0, 1.0);
    float fill = max(dot(normal, -light.fillDirection), 0.0);
    float3 lit = mix(light.clayGround, light.claySky, up) + light.claySun * wrap + light.clayFill * fill;
    float edge = 1.0 - clamp(dot(normal, toEye), 0.0, 1.0);
    float rim = pow(edge, ClayRimPower) * light.rimStrength;
    return base * lit + light.clayRim * rim * (base * 0.5 + 0.5);
}

// The far land fades into the air, then bright values roll off softly instead of clipping (ClayLight.shoulder).
float3 clayFinish(float3 color, float3 world, float3 eye, Light light, bool haze) {
    if (haze) color = aerial(color, world, eye, light);
    float3 knee = max(color - ClayShoulder, 0.0);
    return color - knee + (1.0 - ClayShoulder) * (1.0 - exp(-knee / (1.0 - ClayShoulder)));
}

float viewDistance(realitykit::surface_parameters params) {
    float3 world = params.geometry().world_position();
    return length((params.uniforms().world_to_view() * float4(world, 1.0)).xyz);
}

// RealityKit works in Display P3; Kool's colours, like the web's, use sRGB primaries. Converting keeps a cyan sea cyan
// rather than letting it read as a more saturated P3 colour.
constant float3x3 SrgbToDisplayP3 = float3x3(
    float3(0.8225, 0.0332, 0.0171),
    float3(0.1774, 0.9669, 0.0724),
    float3(0.0000, 0.0000, 0.9108));

void emit(realitykit::surface_parameters params, float3 color, float opacity) {
    params.surface().set_base_color(half3(0.0));
    params.surface().set_emissive_color(half3(max(SrgbToDisplayP3 * max(color, 0.0), 0.0)));
    params.surface().set_opacity(half(opacity));
}

float3 linearFromDisplay(float3 c) {
    return pow(max(c, 0.0), 2.2);
}

/// Draws a vertex whose flat world position is `flat` where the curved sea puts it, with its normal turned to match.
void bendOverHorizon(realitykit::geometry_parameters params, float3 flat) {
    params.geometry().set_world_position_offset(horizonPoint(flat) - params.geometry().world_position());
    float3 normal = normalize((params.uniforms().model_to_world() * float4(params.geometry().normal(), 0.0)).xyz);
    float3 turned = horizonNormal(flat, normal);
    params.geometry().set_normal(normalize((params.uniforms().world_to_model() * float4(turned, 0.0)).xyz));
}

/// A model-space offset as a world-space one, for modifiers that move vertices within their model.
float3 worldOffset(realitykit::geometry_parameters params, float3 offset) {
    return (params.uniforms().model_to_world() * float4(offset, 0.0)).xyz;
}

} // namespace

/// Every solid thing: flat over the island, curving down with the far sea beyond it.
[[visible]]
void horizonBend(realitykit::geometry_parameters params) {
    bendOverHorizon(params, params.geometry().world_position());
}

/// The sea curving to the horizon; its flat position rides along for the waves and rain rings.
[[visible]]
void seaBend(realitykit::geometry_parameters params) {
    float3 flat = params.geometry().world_position();
    bendOverHorizon(params, flat);
    params.geometry().set_custom_attribute(float4(flat, 0.0));
}

/// Fire scars, bent like everything else; their flat position rides along for the tile edges.
[[visible]]
void scarBend(realitykit::geometry_parameters params) {
    float3 flat = params.geometry().world_position();
    bendOverHorizon(params, flat);
    params.geometry().set_custom_attribute(float4(flat, 0.0));
}

/// Clay-lit vertex colours with the land haze: terrain, animals, trees, stones and everything solid far from the eye.
float3 claySurface(realitykit::surface_parameters params, float3 base, bool haze) {
    Light light = readLight(params.textures().custom());
    float3 normal = normalize(params.geometry().normal());
    float3 lit = clay(base, normal, normalize(params.geometry().view_direction()), light);
    float3 eye = eyeOf(params.uniforms().world_to_view());
    return linearFromDisplay(clayFinish(lit, params.geometry().world_position(), eye, light, haze));
}

/// Terrain and other solid shapes: clay-lit vertex colours with the land haze.
[[visible]]
void landSurface(realitykit::surface_parameters params) {
    float3 base = params.geometry().color().rgb * float3(params.material_constants().base_color_tint());
    emit(params, claySurface(params, base, true), 1.0);
}

/// Small shapes near the eye (markers, rings): clay-lit vertex colours with their alpha and no haze.
[[visible]]
void plainSurface(realitykit::surface_parameters params) {
    float4 paint = params.geometry().color();
    emit(params, claySurface(params, paint.rgb, false), paint.a);
}

/// glTF models: the base colour texture (or white) times the material colour, clay-lit with the haze.
[[visible]]
void modelSurface(realitykit::surface_parameters params) {
    constexpr sampler textureSampler(coord::normalized, address::repeat, filter::linear, mip_filter::linear);
    float2 uv = params.geometry().uv0();
    float3 base = float3(params.textures().base_color().sample(textureSampler, uv).rgb);
    base *= float3(params.material_constants().base_color_tint());
    emit(params, claySurface(params, base, true), 1.0);
}

/// Trees: clay-lit vertex colours with the haze; the geometry modifier sways their crowns.
[[visible]]
void foliageSurface(realitykit::surface_parameters params) {
    emit(params, claySurface(params, params.geometry().color().rgb, true), 1.0);
}

/// The pines' crowns sway in the wind; vertex alpha is how far up the crown a vertex sits (Kool pineSway).
[[visible]]
void foliageSway(realitykit::geometry_parameters params) {
    Light light = readLight(params.textures().custom());
    float3 world = params.geometry().world_position();
    float crown = params.geometry().color().a;
    float time = params.uniforms().time() * light.motion;
    float shift = sin(world.x * 0.92 + world.z * 0.75 + time * 1.53) * crown * light.canopyWind;
    bendOverHorizon(params, world + float3(shift, 0.0, shift * 0.38));
}

/// The sea (Kool CoastalWater): shallows to deep water, swell, ripples, foam at the shore, the dusk sun path, rain rings
/// and the haze toward the horizon. Kool writes these colours straight to the display, so they are linearised here.
[[visible]]
void seaSurface(realitykit::surface_parameters params) {
    Light light = readLight(params.textures().custom());
    float3 p = params.geometry().custom_attribute().xyz;
    float3 drawn = params.geometry().world_position();
    float3 viewer = eyeOf(params.uniforms().world_to_view());
    float4 ground = params.geometry().color();
    float shore = ground.a;
    float sun = light.water.x;
    float dusk = light.water.y;
    float overcast = light.water.z;
    float clock = params.uniforms().time() * light.motion;
    float distance = viewDistance(params);
    float line = sin(p.z * 18.0 + p.x * 8.3 + clock * 1.55 + sin(p.x * 5.7 - p.z * 2.1 + clock * 0.41) * 1.29);
    float crossWave = sin(p.x * 12.1 - p.z * 8.7 - clock * 0.89);
    float detail = 1.0 - smoothstep(7.0, 20.0, distance);
    float swell = sin(p.x * 2.6 + p.z * 3.4 + clock * 0.89);
    float brush = swell * 0.011 + (line + crossWave) * 0.008 * detail;
    float3 lowLight = ground.rgb * float3(0.52, 0.60, 0.78);
    float3 water = mix(lowLight, ground.rgb, sun);
    float3 color = mix(water, water * float3(0.78, 0.87, 0.96), overcast);
    float ripple = smoothstep(0.53, 0.96, line) * smoothstep(-0.16, 0.88, crossWave);
    // A crisp white rim of foam where the water meets the shore, its lace edge rolling in and out.
    float rim = smoothstep(0.80, 0.85, shore) * (1.0 - smoothstep(0.97, 1.0, shore));
    float wash = sin(shore * 38.0 - clock * 1.72 + swell * 0.89);
    float lace = smoothstep(-0.1, 0.3, wash) * 0.4 + 0.55;
    float nearShore = 0.35 + 0.65 * smoothstep(0.3, 0.8, shore);
    color += float3(0.85, 0.97, 1.0) * (brush + ripple * 0.03 * detail) * nearShore;
    // Sparkles where wave crests cross, brighter in sunshine.
    float sparkle = smoothstep(0.86, 0.97, line) * smoothstep(0.3, 0.95, crossWave) * detail;
    color += float3(1.0) * sparkle * 0.2 * sun * nearShore;
    color = mix(color, float3(0.97, 0.99, 1.0), rim * lace * (0.6 + 0.4 * sun));
    // Grazing views catch a soft reflection of the sky at the horizon.
    float3 eye = normalize(drawn - viewer);
    float3 up = horizonUp(drawn);
    float facing = dot(eye, up);
    float graze = 1.0 - abs(facing);
    color = mix(color, horizonColor(eye - up * (facing * 2.0), light) * (0.75 + 0.25 * sun), graze * graze * graze * 0.3);
    float sunPath = smoothstep(0.51, 0.91, dot(eye, float3(-0.64, -0.24, -0.71)));
    float duskReflection = (0.030 + ripple * 0.086) * dusk * sunPath * detail * (1.0 - overcast);
    color += float3(0.97, 0.50, 0.28) * duskReflection;
    float2 rainGrid = p.xz * 4.7;
    float2 tile = floor(rainGrid);
    float phase = fract(sin(dot(tile, float2(43.12, 75.54))) * 4376.19 + clock * 1.62);
    float drift = sin(dot(tile, float2(27.89, 18.44))) * 0.13;
    float ring = abs(length(fract(rainGrid) - float2(0.5 + drift, 0.5 - drift)) - phase * 0.39);
    float splash = (1.0 - smoothstep(0.009, 0.032, ring)) * (1.0 - phase);
    color += float3(0.55, 0.74, 0.78) * (splash * overcast * detail * 0.13);
    emit(params, linearFromDisplay(aerial(color, drawn, viewer, light)), 1.0);
}

/// Soft shade under pines and stones: unlit vertex colour with alpha (Kool translucentSurface).
[[visible]]
void shadeSurface(realitykit::surface_parameters params) {
    float4 paint = params.geometry().color();
    emit(params, paint.rgb, paint.a);
}

/// Grass blades and reeds lean with the wind; vertex alpha is how far a point bends (Kool MeadowWind).
[[visible]]
void meadowSway(realitykit::geometry_parameters params) {
    Light light = readLight(params.textures().custom());
    float3 p = params.geometry().world_position();
    float time = params.uniforms().time() * light.motion;
    float bend = params.geometry().color().a * light.meadowWind * sin(p.x * 2.96 + p.z * 3.81 + time * 1.5);
    bendOverHorizon(params, p + float3(bend, 0.0, bend * 0.54));
}

/// Grass blades and reeds, clay-lit with the haze (Kool's blade material).
[[visible]]
void meadowSurface(realitykit::surface_parameters params) {
    emit(params, claySurface(params, params.geometry().color().rgb, true), 1.0);
}

/// Rivers and lakes rise with the watershed's recharge (Kool InlandWater vertex stage).
[[visible]]
void riverLevel(realitykit::geometry_parameters params) {
    Light light = readLight(params.textures().custom());
    float y = params.geometry().model_position().y;
    float rise = (light.recharge - 0.40) * 0.12 * smoothstep(0.025, 0.19, y);
    float3 flat = params.geometry().world_position() + worldOffset(params, float3(0.0, rise, 0.0));
    bendOverHorizon(params, flat);
    params.geometry().set_custom_attribute(float4(flat, 0.0));
}

/// Rivers, lakes and marshes (Kool InlandWater): shallows to deep water by kind, current and glints along the flow, wet
/// edges, the dusk sheen and the estuary blending into the sea's colours. Where the surface sinks below its bed or the
/// sea, it is cut away. Vertex colour packs flow (rg), kind (b) and bed height (a).
[[visible]]
void riverSurface(realitykit::surface_parameters params) {
    Light light = readLight(params.textures().custom());
    float3 p = params.geometry().custom_attribute().xyz;
    float4 info = params.geometry().color();
    float bed = info.a * 2.5 - 1.0;
    float depth = p.y - bed;
    if (depth < 0.004 || p.y < 0.016) {
        emit(params, float3(0.0), 0.0);
        return;
    }
    float clock = params.uniforms().time() * light.motion;
    float3 air = light.water;
    float kind = info.b;
    float2 flow = info.rg * 0.55 + float2(0.13, 0.71);
    float flowRate = 1.35 - smoothstep(0.10, 0.72, kind);
    float longWave = sin(dot(p.xz, flow) * 15.0 - clock * flowRate * 2.6 + sin(p.x * 7.9 + p.z * 5.8 - clock * 0.77) * 1.58);
    float crossWave = sin(p.x * 26.0 - p.z * 19.0 + clock * 1.25);
    float3 deep = mix(float3(0.25, 0.62, 0.78), float3(0.36, 0.60, 0.55), kind);
    float lake = 1.0 - smoothstep(0.04, 0.38, abs(kind - 0.45));
    deep = mix(deep, float3(0.21, 0.53, 0.75), lake * 0.72);
    float3 shallow = mix(float3(0.55, 0.86, 0.84), float3(0.60, 0.75, 0.56), kind);
    float3 base = mix(shallow, deep, smoothstep(0.006, 0.10, depth));
    float3 tint = mix(float3(0.53, 0.64, 0.83), float3(1.04, 1.01, 0.92), air.x);
    float sheen = smoothstep(0.37, 0.92, longWave) * smoothstep(-0.56, 0.96, crossWave);
    float wetEdge = smoothstep(0.006, 0.032, depth) * (1.0 - smoothstep(0.030, 0.070, depth));
    float reflection = sheen * 0.075 + wetEdge * 0.055 + longWave * 0.012;
    float3 water = base * tint * (1.0 - air.z * 0.15);
    water += float3(0.90, 0.98, 1.0) * reflection * 0.9;
    water += float3(0.99, 0.55, 0.32) * air.y * (sheen * 0.075 + 0.018);
    float coastDepth = clamp((bed * 32.0 + 18.0) / 18.0, 0.0, 1.0);
    // The sea's own shallows-to-deep colours (TerrainGeometry seaColor).
    float3 open = mix(float3(0.19, 0.43, 0.67), float3(0.25, 0.59, 0.79), clamp(coastDepth / 0.6, 0.0, 1.0));
    float3 near = mix(mix(float3(0.25, 0.59, 0.79), float3(0.37, 0.78, 0.84), clamp((coastDepth - 0.6) / 0.25, 0.0, 1.0)),
                      float3(0.56, 0.90, 0.87), clamp((coastDepth - 0.85) / 0.15, 0.0, 1.0));
    float3 coastBase = mix(open, near, smoothstep(0.59, 0.61, coastDepth));
    float3 coastLight = mix(float3(0.52, 0.60, 0.78), float3(1.0), air.x);
    float3 overcast = mix(float3(1.0), float3(0.78, 0.87, 0.96), air.z);
    float3 tidal = coastBase * coastLight * overcast;
    float shoreWave = sin(p.z * 18.0 + p.x * 8.3 + clock * 1.55 + sin(p.x * 5.7 - p.z * 2.1 + clock * 0.41) * 1.29);
    float seaCross = sin(p.x * 12.1 - p.z * 8.7 - clock * 0.89);
    float coastRipple = smoothstep(0.53, 0.96, shoreWave) * smoothstep(-0.16, 0.88, seaCross);
    tidal += float3(0.85, 0.97, 1.0) * ((shoreWave + seaCross) * 0.008 + coastRipple * 0.05);
    float inland = smoothstep(0.018, 0.17, p.y);
    float3 color = mix(tidal, water, inland);
    float3 viewer = eyeOf(params.uniforms().world_to_view());
    emit(params, linearFromDisplay(aerial(color, params.geometry().world_position(), viewer, light)), 1.0);
}

// The wind's direction in eighths from east toward +z, as fire records it.
constant float2 WindSteps[8] = {
    float2(1, 0), float2(1, 1), float2(0, 1), float2(-1, 1), float2(-1, 0), float2(-1, -1), float2(0, -1), float2(1, -1)
};

float2 windDrift(float4 custom) {
    return WindSteps[int(custom.x + 0.5) & 7] * 0.30;
}

/// Fire time: still at a fixed moment while the player asks for reduced motion (Kool uses 0.4 s for flames).
float fireClock(float time, Light light, float still) {
    return light.motion > 0.5 ? time : still;
}

/// Burned and cleared ground with soft, daubed edges where the scar meets different ground (Kool ScarShader).
/// Texture coordinates carry the tile's edge mask: x west 1 + east 2, y north 1 + south 2.
[[visible]]
void scarSurface(realitykit::surface_parameters params) {
    Light light = readLight(params.textures().custom());
    float2 p = params.geometry().custom_attribute().xz;
    float4 tint = params.geometry().color();
    float drift = sin(p.x * 19.0 + p.y * 17.0) * 2.3;
    float daub = sin(p.x * 66.0 + p.y * 19.0 + drift) * cos(p.y * 51.0 - p.x * 17.0);
    float2 local = fract(p / 0.32) - 0.5;
    float2 edgeMask = round(params.geometry().uv0());
    float2 lowMask = edgeMask - floor(edgeMask * 0.5) * 2.0;
    float2 low = max(-local, float2(0.0)) * lowMask;
    float2 high = max(local, float2(0.0)) * step(float2(1.5), edgeMask);
    float edge = max(max(low.x, low.y), max(high.x, high.y));
    float opacity = 1.0 - smoothstep(0.33, 0.54, edge + daub * 0.038);
    float tone = 0.70 + light.water.x * 0.25 + daub * 0.14;
    emit(params, linearFromDisplay(tint.rgb * tone), tint.a * opacity);
}

/// Flames lick and flicker; embers rise downwind and fade (Kool FlameShader vertex stage).
[[visible]]
void flameLick(realitykit::geometry_parameters params) {
    Light light = readLight(params.textures().custom());
    float time = fireClock(params.uniforms().time(), light, 0.4);
    float4 data = params.geometry().color();
    float2 wind = windDrift(params.uniforms().custom_parameter());
    float phase = data.r * 6.283;
    float tip = data.g;
    float lick = sin(time * 9.5 + phase) * 0.035 * tip;
    float sway = cos(time * 7.1 + phase * 1.7) * 0.028 * tip;
    float flare = sin(time * 12.3 + phase * 2.3) * 0.06;
    float age = fract(time * 0.81 + data.r);
    float spark = 1.0 - data.a;
    float travel = age * spark;
    float fade = data.a + spark * (1.0 - age) * smoothstep(0.0, 0.14, age);
    float3 tongue = float3(lick + travel * wind.x, tip * flare + travel * 0.57, sway + travel * wind.y);
    bendOverHorizon(params, params.geometry().world_position() + worldOffset(params, tongue));
    params.geometry().set_custom_attribute(float4(tip, data.b, fade, 0.0));
}

/// Ember red at the base through amber to pale at the tips (Kool FlameShader fragment stage).
[[visible]]
void flameSurface(realitykit::surface_parameters params) {
    float4 heat = params.geometry().custom_attribute();
    float tip = heat.x;
    float3 ember = float3(0.78, 0.16, 0.03);
    float3 amber = float3(1.0, 0.55, 0.10);
    float3 pale = float3(1.0, 0.90, 0.55);
    float3 color = mix(mix(ember, amber, smoothstep(0.0, 0.45, tip)), pale, smoothstep(0.55, 1.0, tip));
    emit(params, linearFromDisplay(min(color * (1.05 + heat.y * 0.45), 1.0)), (1.0 - tip * tip) * heat.z);
}

/// Smoke puffs climb and lean downwind in a loop (Kool SmokeShader).
[[visible]]
void smokeRise(realitykit::geometry_parameters params) {
    Light light = readLight(params.textures().custom());
    float time = fireClock(params.uniforms().time(), light, 0.6);
    float4 data = params.geometry().color();
    float2 drift = windDrift(params.uniforms().custom_parameter());
    float age = fract(time * 0.22 + data.r);
    float3 puff = float3(drift.x * age, age * 1.9, drift.y * age);
    bendOverHorizon(params, params.geometry().world_position() + worldOffset(params, puff));
    params.geometry().set_custom_attribute(float4((1.0 - age) * smoothstep(0.0, 0.12, age) * data.g, 0.0, 0.0, 0.0));
}

[[visible]]
void smokeSurface(realitykit::surface_parameters params) {
    emit(params, linearFromDisplay(float3(0.24, 0.22, 0.21)), params.geometry().custom_attribute().x * 0.55);
}

/// The sky over the island (Kool SkyDome, Atmosphere.sky): the horizon's glow at the sea's true horizon in every
/// direction, up to the zenith.
[[visible]]
void skySurface(realitykit::surface_parameters params) {
    Light light = readLight(params.textures().custom());
    float3 eye = eyeOf(params.uniforms().world_to_view());
    float3 dir = normalize(params.geometry().world_position() - eye);
    float above = asin(clamp(dir.y, -1.0, 1.0)) + horizonDip(eye, dir);
    float t = clamp(above / SkySpan, 0.0, 1.0);
    float3 color = mix(horizonColor(dir, light), light.zenith, t * (2.0 - t));
    emit(params, linearFromDisplay(color), 1.0);
}
