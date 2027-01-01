# Renders the carrom striker and trail in Blender: python carrom_render.py <output folder>
import bpy, math, sys, os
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

def striker():
    s = scene(384, 384, 2.0, 96)
    pearl, violet, gold = mat('F6F1FF', 0.18), mat('7B2BD6', 0.18, 0.45), mat('F0C878', 0.22, 0.95)
    rose, blush = mat('F0266F', 0.12, 0.3), mat('FFB3D1', 0.15, 0.4)
    disc(0.995, 0, 0.24, 0.09, gold)
    disc(0.93, 0.05, 0.18, 0.05, violet)
    disc(0.76, 0.10, 0.12, 0.035, pearl)
    torus(0.93, 0.022, 0.135, gold)
    torus(0.76, 0.028, 0.16, gold)
    def gem(x, y, r, m):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=32, ring_count=16, radius=r, location=(x, y, 0.15))
        add(bpy.context.object, m)
    for i in range(24):
        a = i * math.pi / 12
        gem(0.845 * math.cos(a), 0.845 * math.sin(a), 0.052 if i % 2 == 0 else 0.03, pearl if i % 2 == 0 else blush)
    # a puffy heart: rings of the outline, shrinking and rising towards the middle
    n, rings = 192, 24
    edge = []
    for i in range(n):
        t = i * 2 * math.pi / n
        x = 16 * math.sin(t) ** 3
        y = 13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)
        edge.append((x * 0.033, (y + 2.5) * 0.033))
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
    top = len(verts) - 1
    for i in range(n):
        faces.append(((rings - 1) * n + i, top, (rings - 1) * n + (i + 1) % n))
    me = bpy.data.meshes.new('h'); me.from_pydata(verts, [], faces)
    o = bpy.data.objects.new('h', me); s.collection.objects.link(o); add(o, rose)
    c = bpy.data.curves.new('r', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = 0.03
    sp = c.splines.new('POLY'); sp.points.add(n - 1); sp.use_cyclic_u = True
    for i, (x, y) in enumerate(edge): sp.points[i].co = (x, y, 0.175, 1)
    o = bpy.data.objects.new('r', c); s.collection.objects.link(o); o.data.materials.append(gold)
    w = bpy.data.worlds.new('w'); s.world = w; w.use_nodes = True
    bg = w.node_tree.nodes['Background']; bg.inputs[0].default_value = (0.75, 0.72, 0.85, 1); bg.inputs[1].default_value = 0.55
    def light(loc, energy, size, color):
        l = bpy.data.lights.new('l', 'AREA'); l.energy = energy; l.size = size; l.color = color
        o = bpy.data.objects.new('l', l); o.location = loc; s.collection.objects.link(o)
        o.rotation_euler = (-o.location).to_track_quat('-Z', 'Y').to_euler()
    light((-2, 2.4, 2.6), 90, 1.6, (1, 0.97, 0.95))
    light((2.4, -2, 1.6), 25, 2.0, (0.75, 0.6, 1.0))
    s.render.filepath = os.path.join(out, 'carrom_striker.webp'); bpy.ops.render.render(write_still=True)

# Trail texture: tail on the left, the striker's centre on the right edge.
# Ribbon strands: offset, wave height, wave speed, phase.
SILK = ((-0.5, 0.25, 9, 0.0), (0.5, 0.25, 9, 3.14), (0.0, 0.42, 13, 1.2), (0.0, 0.42, 13, 4.3))

def trail(name='carrom_trail', tones=('19C8FF', '2F55FF', '7A1FFF', 'C026F5'), pale='F4ECFF', strands=SILK, lick=0.0):
    s = scene(512, 128, 4.0, 48)
    nx, ny = 384, 128
    def smooth(a, b, x):
        t = min(max((x - a) / (b - a), 0), 1); return t * t * (3 - 2 * t)
    def mix(a, b, t): return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))
    verts, cols, faces = [], [], []
    for i in range(nx + 1):
        u = i / nx
        t = u
        for j in range(ny + 1):
            v = j / ny * 2 - 1
            verts.append((u * 4 - 2, v * 0.5, 0))
            y = v * 65  # board units across
            half = 3 + 30 * min(t / 0.85, 1) ** 0.9  # 33 where it meets the striker, whose radius is 34
            half *= 1 + lick * (math.sin(t * 31 + v * 3) + math.sin(t * 17 - v * 5)) * (1 - smooth(0.6, 0.85, t))  # flame tongues
            d = abs(y) / half
            body = 1 - smooth(0.82, 1.04, d)
            # silky ribbons that weave across each other
            silk = sum(math.exp(-((y / half - c - a * math.sin(t * f + p)) / 0.075) ** 2)
                       for c, a, f, p in strands)
            silk *= (1 - smooth(0.8, 1.05, d))
            core = math.exp(-(d / 0.28) ** 2) * smooth(0.3, 1.0, t)
            glow = math.exp(-(d / 0.95) ** 2) * (1 - 0.7 * smooth(0.8, 1.0, t))
            col = mix(lin(tones[0]), lin(tones[1]), smooth(0.05, 0.4, t))
            col = mix(col, lin(tones[2]), smooth(0.4, 0.75, t))
            col = mix(col, lin(tones[3]), smooth(0.75, 1.0, t))
            col = mix(col, lin(pale), min(1, core * 0.9 + silk * 0.55))
            a = body * 0.62 + silk * 0.55 + core * 0.6 + glow * 0.35
            a = min(1, a) * smooth(0.0, 0.5, t) * (1 - smooth(0.6, 0.85, abs(v)))
            cols.append((col[0], col[1], col[2], a))
    for i in range(nx):
        for j in range(ny):
            k = i * (ny + 1) + j
            faces.append((k, k + ny + 1, k + ny + 2, k + 1))
    me = bpy.data.meshes.new('t'); me.from_pydata(verts, [], faces)
    ca = me.color_attributes.new('c', 'FLOAT_COLOR', 'POINT')
    for i, c in enumerate(cols): ca.data[i].color = c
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

# A white star with long thin rays, short diagonal rays and a soft halo; the app tints it.
def spark():
    s = scene(128, 128, 2.0, 48)
    n = 128
    verts, alphas, faces = [], [], []
    def ray(a, b, width, reach):  # a runs along the ray, b across it
        f = max(0, 1 - abs(a) / reach)
        return math.exp(-(b / (width * f + 0.004)) ** 2) * f ** 1.3
    for i in range(n + 1):
        x = i / n * 2 - 1
        for j in range(n + 1):
            y = j / n * 2 - 1
            r = math.hypot(x, y)
            p, q = (x + y) / 1.4142, (x - y) / 1.4142
            rays = ray(x, y, 0.075, 0.98) + ray(y, x, 0.075, 0.98) + 0.7 * (ray(p, q, 0.04, 0.5) + ray(q, p, 0.04, 0.5))
            halo = math.exp(-(r / 0.14) ** 2) + 0.28 * math.exp(-(r / 0.36) ** 2) * max(0, 1 - r)
            verts.append((x, y, 0)); alphas.append(min(1, rays + halo))
    for i in range(n):
        for j in range(n):
            k = i * (n + 1) + j
            faces.append((k, k + n + 1, k + n + 2, k + 1))
    me = bpy.data.meshes.new('s'); me.from_pydata(verts, [], faces)
    ca = me.color_attributes.new('c', 'FLOAT_COLOR', 'POINT')
    for i, a in enumerate(alphas): ca.data[i].color = (1, 1, 1, a)
    emit(s, me, 'carrom_spark.webp')

# White particle shapes, the app tints them.
def bit(name, alpha):
    s = scene(128, 128, 2.0, 48)
    n = 128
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

def heart(x, y):
    a, b = x * 1.45, y * 1.45 + 0.1
    f = (a * a + b * b - 1) ** 3 - a * a * b ** 3
    return soft(f, 0.12) + 0.3 * math.exp(-(math.hypot(x, y) / 0.6) ** 4)

def petal(x, y):
    t = (y + 0.9) / 1.8
    if t <= 0 or t >= 1: return 0
    half = 0.55 * math.sin(math.pi * t ** 0.8) ** 0.8
    if t > 0.82: half = half if abs(x) > (t - 0.82) * 0.9 else 0  # the notch at the tip
    return soft(abs(x) - half) * (0.7 + 0.3 * min(1, abs(x) / (half + 0.001) + t * 0.4))

def bubble(x, y):
    r = math.hypot(x, y)
    rim = math.exp(-((r - 0.74) / 0.08) ** 2)
    shine = math.exp(-(((x + 0.32) / 0.16) ** 2 + ((y - 0.34) / 0.11) ** 2))
    return rim + shine + soft(r - 0.74) * 0.18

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

striker(); trail(); spark(); styles()
