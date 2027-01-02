# Renders the carrom striker and trail in Blender: python carrom_render.py <output folder>
import bpy, math, sys, os, bisect
import numpy as np
out = os.path.abspath(sys.argv[-1])
os.makedirs(out, exist_ok=True)

def scene(w, h, scale, samples):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s = bpy.context.scene
    s.render.engine = 'CYCLES'; s.cycles.samples = samples; s.cycles.use_denoising = False
    s.cycles.transparent_max_bounces = 16
    s.render.resolution_x, s.render.resolution_y = w, h
    s.render.film_transparent = True
    s.view_settings.view_transform = 'Standard'
    s.render.image_settings.file_format = 'WEBP'; s.render.image_settings.color_mode = 'RGBA'
    s.render.image_settings.quality = 95
    cam = bpy.data.cameras.new('c'); cam.type = 'ORTHO'; cam.ortho_scale = scale
    o = bpy.data.objects.new('c', cam); o.location = (0, 0, 10); s.collection.objects.link(o); s.camera = o
    return s

def lin(c):
    return tuple(((int(c[i:i+2], 16) / 255) ** 2.2) for i in (0, 2, 4)) + (1,)

def mat(color, rough=0.25, metal=0.0):
    m = bpy.data.materials.new('m'); m.use_nodes = True
    b = m.node_tree.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value = lin(color)
    b.inputs['Roughness'].default_value = rough
    b.inputs['Metallic'].default_value = metal
    b.inputs['Coat Weight'].default_value = 0.4
    return m

def add(o, m):
    o.data.materials.append(m)
    for p in getattr(o.data, 'polygons', []): p.use_smooth = True

def disc(r, z, depth, bevel, m):
    bpy.ops.mesh.primitive_cylinder_add(vertices=192, radius=r, depth=depth, location=(0, 0, z))
    o = bpy.context.object
    b = o.modifiers.new('b', 'BEVEL'); b.width = bevel; b.segments = 10; b.limit_method = 'ANGLE'
    add(o, m)

def torus(r, t, z, m):
    bpy.ops.mesh.primitive_torus_add(major_radius=r, minor_radius=t, major_segments=192, minor_segments=24, location=(0, 0, z))
    add(bpy.context.object, m)

# Outlines for the striker emblems, each one star-shaped around the middle so it can dome up.
def outline(kind, n=192):
    pts = []
    for i in range(n):
        t = i * 2 * math.pi / n
        if kind == 'heart':
            x = 16 * math.sin(t) ** 3
            y = 13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)
            pts.append((x * 0.033, (y + 2.5) * 0.033))
            continue
        a = t + math.pi / 2  # start at the top
        if kind == 'star':  # five sharp points
            u = abs((t / (2 * math.pi / 5)) % 1 - 0.5) * 2
            p, q = (0.62, 0), (0.26 * math.cos(math.pi / 5), 0.26 * math.sin(math.pi / 5))
            g = (1 - u) * math.pi / 5
            r = p[0] * q[1] / (p[0] * math.sin(g) + q[1] * math.cos(g) - q[0] * math.sin(g))
        elif kind == 'blossom':  # five round petals with a notch in each tip
            w = 1 - abs((t / (2 * math.pi / 5)) % 1 - 0.5) * 2
            r = 0.22 + 0.38 * math.sin(min(w * 1.25, 1) * math.pi / 2) ** 0.6 - 0.1 * max(0, (w - 0.82) / 0.18)
        elif kind == 'flame':  # a sun of curling flames
            u = (t / (2 * math.pi / 9)) % 1
            r = 0.34 + 0.28 * u ** 2.2
        else:  # wave: a six-lobed ripple
            r = 0.46 + 0.11 * math.cos(6 * t)
        pts.append((r * math.cos(a), r * math.sin(a)))
    return pts

# File suffix, rim metal, ring, face, emblem, emblem edge, big gem, small gem, emblem shape, gem count.
STRIKERS = (
    ('', 'F0C878', '7B2BD6', 'F6F1FF', 'F0266F', 'F0C878', 'F6F1FF', 'FFB3D1', 'heart', 24),
    ('_galaxy', 'D5DCF0', '171B5E', '2A1B6B', '19C8FF', 'E879FF', 'F4ECFF', '9B4DFF', 'star', 32),
    ('_sakura', 'E8B4A0', 'F0468F', 'FFF0F5', 'FF7EB8', 'FFFFFF', 'FFFFFF', 'FF9CCB', 'blossom', 20),
    ('_phoenix', 'FFC24A', '7A0A12', '1C0A0A', 'FF5A00', 'FFD54A', 'FFB200', 'F0300C', 'flame', 18),
    ('_ocean', 'C8D8E0', '0B4FA8', 'E8FFFF', '0FB5C8', 'FFFFFF', '7DF9E0', '1F4FD8', 'wave', 30),
    ('_classic', '2B2B30', 'F5EFE0', 'FBF7EC', 'C8202C', '2B2B30', 'C8202C', '2B2B30', 'star', 16),
)

def striker(key, rim, ring, face, emblem, edge_c, big, small, shape, gems):
    s = scene(384, 384, 2.0, 96)
    gold, band, top = mat(rim, 0.22, 0.95), mat(ring, 0.18, 0.45), mat(face, 0.18)
    jewel, bead, main, line = mat(big, 0.15, 0.3), mat(small, 0.15, 0.4), mat(emblem, 0.12, 0.3), mat(edge_c, 0.22, 0.8)
    disc(0.995, 0, 0.24, 0.09, gold)
    disc(0.93, 0.05, 0.18, 0.05, band)
    disc(0.76, 0.10, 0.12, 0.035, top)
    torus(0.93, 0.022, 0.135, gold)
    torus(0.76, 0.028, 0.16, gold)
    if key in ('_galaxy', '_phoenix', '_ocean'): torus(0.66, 0.012, 0.165, line)
    def gem(x, y, r, m, z=0.15):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=32, ring_count=16, radius=r, location=(x, y, z))
        add(bpy.context.object, m)
    torus(0.845, 0.014, 0.142, gold)  # one clean line round the outer band
    if key == '_galaxy':  # a sprinkle of stars on the night face
        for i in range(60):
            a, r = i * 2.39996, 0.18 + 0.45 * ((i * 0.618) % 1)
            gem(r * math.cos(a), r * math.sin(a), 0.006 + 0.012 * ((i * 0.37) % 1), jewel, 0.16)
    # a puffy emblem: rings of the outline, shrinking and rising towards the middle
    edge = outline(shape)
    n, rings = len(edge), 24
    verts, faces = [], []
    for j in range(rings):
        k = 1 - j / rings
        z = 0.165 + 0.17 * math.sqrt(1 - k * k)
        verts += [(x * k, y * k, z) for x, y in edge]
    verts.append((0, 0, 0.335))
    for j in range(rings - 1):
        for i in range(n):
            a, b = j * n + i, j * n + (i + 1) % n
            faces.append((a, a + n, b + n, b))
    peak = len(verts) - 1
    for i in range(n):
        faces.append(((rings - 1) * n + i, peak, (rings - 1) * n + (i + 1) % n))
    me = bpy.data.meshes.new('h'); me.from_pydata(verts, [], faces)
    o = bpy.data.objects.new('h', me); s.collection.objects.link(o); add(o, main)
    # wind the faces outwards whichever way the outline runs
    me.validate(); import bmesh
    bm = bmesh.new(); bm.from_mesh(me); bmesh.ops.recalc_face_normals(bm, faces=bm.faces); bm.to_mesh(me); bm.free()
    c = bpy.data.curves.new('r', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = 0.03
    sp = c.splines.new('POLY'); sp.points.add(n - 1); sp.use_cyclic_u = True
    for i, (x, y) in enumerate(edge): sp.points[i].co = (x, y, 0.175, 1)
    o = bpy.data.objects.new('r', c); s.collection.objects.link(o); o.data.materials.append(line)
    if shape in ('blossom', 'wave'): gem(0, 0, 0.11, gold, 0.31)
    if shape == 'flame': gem(0, 0, 0.16, jewel, 0.3)
    w = bpy.data.worlds.new('w'); s.world = w; w.use_nodes = True
    bg = w.node_tree.nodes['Background']; bg.inputs[0].default_value = (0.75, 0.72, 0.85, 1); bg.inputs[1].default_value = 0.55
    def light(loc, energy, size, color):
        l = bpy.data.lights.new('l', 'AREA'); l.energy = energy; l.size = size; l.color = color
        o = bpy.data.objects.new('l', l); o.location = loc; s.collection.objects.link(o)
        o.rotation_euler = (-o.location).to_track_quat('-Z', 'Y').to_euler()
    light((-2, 2.4, 2.6), 90, 1.6, (1, 0.97, 0.95))
    light((2.4, -2, 1.6), 25, 2.0, (0.75, 0.6, 1.0))
    s.render.filepath = os.path.join(out, 'carrom_striker' + key + '.webp'); bpy.ops.render.render(write_still=True)

# Trail texture: tail on the left, the striker's centre on the right edge.
# Ribbon strands: offset, wave height, wave speed, phase.
SILK = ((-0.5, 0.25, 9, 0.0), (0.5, 0.25, 9, 3.14), (0.0, 0.42, 13, 1.2), (0.0, 0.42, 13, 4.3))

def noise(x, y, seed):  # smooth value noise, 0..1
    xi, yi = np.floor(x), np.floor(y)
    fx, fy = x - xi, y - yi
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    def h(a, b): return np.mod(np.sin(a * 127.1 + b * 311.7 + seed * 74.7) * 43758.5453, 1.0)
    low = h(xi, yi) + (h(xi + 1, yi) - h(xi, yi)) * fx
    high = h(xi, yi + 1) + (h(xi + 1, yi + 1) - h(xi, yi + 1)) * fx
    return low + (high - low) * fy

def fbm(x, y, seed):
    return sum(noise(x * 2 ** o, y * 2 ** o, seed + o) * 0.5 ** o for o in range(4)) / 1.875

def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)

def trail_pixels(tones, pale, strands, lick, nx=1023, ny=255):
    t, v = np.meshgrid(np.linspace(0, 1, nx + 1), np.linspace(-1, 1, ny + 1), indexing='ij')
    y = v * 65  # board units across
    half = 3 + 30 * np.minimum(t / 0.85, 1) ** 0.9  # 33 where it meets the striker, whose radius is 34
    flame = 1 - smooth(0.6, 0.85, t)
    half = half * (1 + lick * (np.sin(t * 31 + v * 3) + np.sin(t * 17 - v * 5) + 2.4 * (fbm(t * 22, v * 7, 3) - 0.5)) * flame)
    q = y / half
    # turbulence that bends every thread a little, so nothing looks ruled
    warp = (fbm(t * 9, q * 2.5, 11) - 0.5) * 0.24 + (fbm(t * 30, q * 6, 17) - 0.5) * 0.07
    p = q + warp
    d = np.abs(q)
    body = 1 - smooth(0.8, 1.05, np.abs(q + warp * 0.8))
    inside = 1 - smooth(0.85, 1.12, d)
    def line(at, width): return np.exp(-((p - at) / width) ** 2)
    # main ribbons, each with a bright thread, a soft sheath and two thin companions
    silk = 0
    for k, (c, a, f, ph) in enumerate(strands):
        at = c + a * np.sin(t * f + ph)
        pulse = 0.65 + 0.7 * fbm(t * 14, t * 0 + k, 23 + k)
        silk = silk + line(at, 0.028) * pulse + 0.3 * line(at, 0.11)
        silk = silk + 0.45 * line(at + 0.09 * np.sin(t * f * 2.3 + ph), 0.012) + 0.35 * line(at - 0.12 * np.sin(t * f * 1.7 + ph * 2), 0.01)
    silk = silk * inside
    # hair-fine filaments running the length of the tail
    hair = 0
    rnd = np.random.RandomState(7)
    for k in range(22):
        c, a = rnd.uniform(-0.8, 0.8), rnd.uniform(0.04, 0.22)
        f, ph = rnd.uniform(7, 26), rnd.uniform(0, 6.28)
        seg = smooth(0.35, 0.65, noise(t * rnd.uniform(6, 14), t * 0 + k, 41))  # breaks into dashes
        hair = hair + line(c + a * np.sin(t * f + ph), 0.008) * seg
    hair = hair * inside
    grain = fbm(t * 26 - np.abs(p) * 5, p * 16, 31)  # streaks swept back from the middle
    streak = smooth(0.45, 0.78, grain) * body
    # dust: tiny dots, one chance per cell
    gx, gy = t * 96, v * 24
    cx, cy = np.floor(gx), np.floor(gy)
    r1 = noise(cx, cy, 51); r2 = noise(cx, cy, 52); r3 = noise(cx, cy, 53)
    dot = np.exp(-(((gx - cx - 0.2 - 0.6 * r2) ** 2 + (gy - cy - 0.2 - 0.6 * r3) ** 2) / (0.006 + 0.03 * r2 ** 3)))
    dust = dot * (r1 > 0.8) * (1 - smooth(0.9, 1.25, d))
    core = np.exp(-(d / 0.26) ** 2) * smooth(0.3, 1.0, t)
    rim = np.exp(-((np.abs(p) - 0.9) / 0.03) ** 2) * (0.4 + 0.6 * smooth(0.3, 0.7, fbm(t * 20, v * 2, 61)))
    glow = np.exp(-(d / 0.95) ** 2) * (1 - 0.7 * smooth(0.8, 1.0, t))
    def mix(a, b, k): return a + (b - a) * k[..., None]
    rgb = lambda c: np.array(lin(c)[:3])
    col = mix(rgb(tones[0]) + t[..., None] * 0, rgb(tones[1]), smooth(0.05, 0.4, t + warp * 0.5))
    col = mix(col, rgb(tones[2]), smooth(0.4, 0.75, t + warp))
    col = mix(col, rgb(tones[3]), smooth(0.75, 1.0, t))
    col = col * (0.72 + 0.6 * grain)[..., None]  # light and shade between the streaks
    col = mix(col, rgb(pale), np.clip(core * 0.85 + silk * 0.6 + hair * 0.5 + rim * 0.45 + dust, 0, 1))
    a = body * (0.34 + 0.3 * grain) + streak * 0.25 + silk * 0.6 + hair * 0.5 + rim * 0.5 + core * 0.55 + glow * 0.28 + dust * 0.95
    a = np.clip(a, 0, 1) * smooth(0.0, 0.42, t) * (1 - smooth(0.62, 0.86, np.abs(v)))
    return np.dstack([np.clip(col, 0, 1), a])

def trail(name='carrom_trail', tones=('19C8FF', '2F55FF', '7A1FFF', 'C026F5'), pale='F4ECFF', strands=SILK, lick=0.0):
    s = scene(1024, 256, 4.0, 48)
    nx, ny = 1023, 255  # one vertex per pixel
    cols = trail_pixels(tones, pale, strands, lick, nx, ny)
    verts = [(i / nx * 4 - 2, j / ny - 0.5, 0) for i in range(nx + 1) for j in range(ny + 1)]
    faces = [(k, k + ny + 1, k + ny + 2, k + 1) for i in range(nx) for k in range(i * (ny + 1), i * (ny + 1) + ny)]
    me = bpy.data.meshes.new('t'); me.from_pydata(verts, [], faces)
    ca = me.color_attributes.new('c', 'FLOAT_COLOR', 'POINT')
    ca.data.foreach_set('color', cols.astype(np.float32).ravel())
    emit(s, me, name + '.webp')

# Shows the mesh's vertex colours as flat light on a clear background.
def emit(s, me, name):
    o = bpy.data.objects.new('t', me); s.collection.objects.link(o)
    m = bpy.data.materials.new('t'); m.use_nodes = True; nt = m.node_tree; nt.nodes.clear()
    at = nt.nodes.new('ShaderNodeAttribute'); at.attribute_name = 'c'
    em = nt.nodes.new('ShaderNodeEmission'); tr = nt.nodes.new('ShaderNodeBsdfTransparent')
    mx = nt.nodes.new('ShaderNodeMixShader'); op = nt.nodes.new('ShaderNodeOutputMaterial')
    nt.links.new(at.outputs['Color'], em.inputs['Color']); nt.links.new(at.outputs['Alpha'], mx.inputs[0])
    nt.links.new(tr.outputs[0], mx.inputs[1]); nt.links.new(em.outputs[0], mx.inputs[2])
    nt.links.new(mx.outputs[0], op.inputs['Surface']); me.materials.append(m)
    s.render.filepath = os.path.join(out, name); bpy.ops.render.render(write_still=True)

# White particle shapes, the app tints them. Detail lives in the alpha: rays, veins, rims and glints.
def bit(name, alpha):
    s = scene(256, 256, 2.0, 48)
    n = 255
    verts, alphas, faces = [], [], []
    for i in range(n + 1):
        x = i / n * 2 - 1
        for j in range(n + 1):
            y = j / n * 2 - 1
            verts.append((x, y, 0)); alphas.append(min(1, max(0, alpha(x, y))))
    for i in range(n):
        for j in range(n):
            k = i * (n + 1) + j
            faces.append((k, k + n + 1, k + n + 2, k + 1))
    me = bpy.data.meshes.new('s'); me.from_pydata(verts, [], faces)
    ca = me.color_attributes.new('c', 'FLOAT_COLOR', 'POINT')
    for i, a in enumerate(alphas): ca.data[i].color = (1, 1, 1, a)
    emit(s, me, name + '.webp')

def soft(edge, width=0.05):  # 1 inside, 0 outside, edge is the signed distance
    return min(max(0.5 - edge / width, 0), 1)

def blob(x, y, cx, cy, r):
    return math.exp(-((x - cx) ** 2 + (y - cy) ** 2) / (r * r))

# A cut star: long rays, fine in-between rays, a broken ring, a halo and little companions.
def spark(x, y):
    r = math.hypot(x, y)
    def ray(a, b, width, reach):  # a runs along the ray, b across it
        f = max(0, 1 - abs(a) / reach)
        return math.exp(-(b / (width * f + 0.004)) ** 2) * f ** 1.2
    def cross(turn, width, reach):
        c, s = math.cos(turn), math.sin(turn)
        a, b = x * c + y * s, y * c - x * s
        return ray(a, b, width, reach) + ray(b, a, width, reach)
    rays = cross(0, 0.065, 0.98) + 0.75 * cross(math.pi / 4, 0.035, 0.6) + 0.45 * (cross(math.pi / 8, 0.018, 0.46) + cross(-math.pi / 8, 0.018, 0.46))
    ring = 0.5 * math.exp(-((r - 0.34) / 0.012) ** 2) * (0.5 + 0.5 * math.cos(8 * math.atan2(y, x)))
    halo = blob(x, y, 0, 0, 0.13) + 0.25 * blob(x, y, 0, 0, 0.34) * max(0, 1 - r)
    motes = sum(blob(x, y, cx, cy, s) for cx, cy, s in ((0.5, 0.36, 0.045), (-0.42, 0.52, 0.03), (-0.55, -0.34, 0.04), (0.34, -0.55, 0.028)))
    return rays + ring + halo + motes

# The heart's distance from the middle to its edge, by angle.
def heart_edge():
    pts = []
    for i in range(720):
        t = i * math.pi / 360
        x = 16 * math.sin(t) ** 3
        y = 13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t) + 2.5
        pts.append((math.atan2(y, x), math.hypot(x, y) * 0.052))
    pts.sort()
    return [p[0] for p in pts], [p[1] for p in pts]

HEART = heart_edge()

# A glossy heart: bright rim, hollow-shaded body, an inner outline and a glint.
def heart(x, y):
    angles, radii = HEART
    d = math.hypot(x, y) / radii[bisect.bisect(angles, math.atan2(y, x)) % len(angles)]  # 1 on the edge
    body = soft(d - 1, 0.04)
    inner = soft(d - 0.84, 0.04)
    line = soft(d - 0.68, 0.04) - soft(d - 0.6, 0.04)
    fill = body * (0.45 + 0.3 * min(d, 1) ** 2) + (body - inner) * 0.6 + line * 0.45
    return fill + blob(x, y, -0.33, 0.24, 0.11) + 0.8 * blob(x, y, -0.48, 0.04, 0.045) + 0.18 * math.exp(-(d / 1.05) ** 6)

# A blossom petal: notched tip, veins fanning from the stem, a lit edge.
def petal(x, y):
    t = (y + 0.9) / 1.8
    if t <= 0 or t >= 1: return 0
    half = 0.58 * math.sin(math.pi * t ** 0.8) ** 0.8
    if t > 0.8 and abs(x) < (t - 0.8) * 0.9: return 0  # the notch at the tip
    body = soft(abs(x) - half, 0.03)
    q = abs(x) / (half + 0.001)
    veins = math.exp(-(math.sin(math.atan2(x, y + 1.05) * 17) / 0.22) ** 2) * math.sin(math.pi * t) * max(0, 1 - q * q)
    spine = math.exp(-(x / 0.018) ** 2) * (1 - t)
    edge = math.exp(-((q - 0.9) / 0.09) ** 2)
    return body * (0.42 + 0.3 * t + 0.35 * veins + 0.5 * spine + 0.45 * edge) + blob(x, y, -0.16, 0.28, 0.09) * 0.7 * body

# A soap bubble: double rim, uneven sheen, glints and baby bubbles.
def bubble(x, y):
    r = math.hypot(x, y); a = math.atan2(y, x)
    rim = math.exp(-((r - 0.74) / 0.035) ** 2) * (0.75 + 0.25 * math.sin(a * 3 + 1))
    inner = 0.5 * math.exp(-((r - 0.64) / 0.022) ** 2) * max(0, math.cos(a + 0.9))
    sheen = soft(r - 0.74) * (0.08 + 0.4 * min(1, r / 0.74) ** 6)
    shine = blob(x, y, -0.32, 0.36, 0.13) + blob(x, y, -0.5, 0.12, 0.05) + 0.6 * blob(x, y, 0.36, -0.38, 0.07)
    babies = sum(math.exp(-((math.hypot(x - cx, y - cy) - s) / 0.022) ** 2) + blob(x, y, cx - s * 0.35, cy + s * 0.35, s * 0.25)
                 for cx, cy, s in ((0.76, 0.68, 0.13), (-0.8, -0.64, 0.09)))
    return rim + inner + sheen + shine + babies

# Key, tail to head colours, ribbon centre colour, strands, flame flicker.
STYLES = (
    ('sakura', ('FFD3E8', 'FF9CCB', 'FF6FB0', 'F0468F'), 'FFF5FA', ((0.0, 0.55, 8, 0.0), (0.0, 0.55, 8, 3.14), (0.0, 0.2, 14, 1.6)), 0.0),
    ('phoenix', ('B3001B', 'F0300C', 'FF7A00', 'FFB200'), 'FFF3B0', ((-0.35, 0.3, 19, 0.0), (0.35, 0.3, 23, 2.0), (0.0, 0.3, 27, 4.0)), 0.2),
    ('love', ('FF7AB0', 'F52D7A', 'E0115F', 'C4004F'), 'FFE3EE', ((0.0, 0.7, 11, 0.0), (0.0, 0.7, 11, 3.14)), 0.0),
    ('ocean', ('7DF9E0', '12C8C8', '0A86D8', '1F4FD8'), 'E8FFFF', ((-0.45, 0.2, 15, 0.0), (0.0, 0.2, 15, 0.9), (0.45, 0.2, 15, 1.8)), 0.0),
)

def styles():
    for key, tones, pale, strands, lick in STYLES:
        trail('carrom_trail_' + key, tones, pale, strands, lick)
    bit('carrom_bit_heart', heart); bit('carrom_bit_petal', petal); bit('carrom_bit_bubble', bubble)

trail(); bit('carrom_spark', spark); styles()
# The strikers themselves live in their own file.
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'carrom_striker.py')).read())
