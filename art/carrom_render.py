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
    pearl, plum, gold = mat('F4F0FC', 0.22), mat('6A12C4', 0.2, 0.35), mat('E9C27A', 0.28, 0.9)
    disc(0.995, 0, 0.24, 0.09, mat('B9A6E4', 0.22, 0.5))
    disc(0.87, 0.09, 0.14, 0.04, pearl)
    torus(0.87, 0.028, 0.155, gold)
    torus(0.75, 0.016, 0.165, plum)
    # butterfly outline, same shape as the app's drawn one
    wing = [((612,625),(540,520),(400,405),(262,422)), ((262,422),(340,480),(360,520),(352,575)),
            ((352,575),(350,640),(420,668),(540,655)), ((540,655),(440,670),(385,705),(392,750)),
            ((392,750),(430,810),(430,850),(374,905)), ((374,905),(470,875),(550,790),(612,700))]
    feeler = [((620,600),(605,500),(580,430),(538,413))]
    def curve(segs, mirror, width, m):
        c = bpy.data.curves.new('w', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = width; c.use_fill_caps = True; c.resolution_u = 24
        sp = c.splines.new('BEZIER'); sp.bezier_points.add(len(segs))
        def v(p):
            x = 1250 - p[0] if mirror else p[0]
            return ((x - 625) / 553 * 0.98, -(p[1] - 655) / 553 * 0.98, 0.185)
        for i, pt in enumerate(sp.bezier_points):
            pt.co = v(segs[i][0] if i < len(segs) else segs[-1][3])
            pt.handle_left_type = pt.handle_right_type = 'FREE'
            pt.handle_left = v(segs[i-1][2]) if i > 0 else pt.co
            pt.handle_right = v(segs[i][1]) if i < len(segs) else pt.co
        o = bpy.data.objects.new('w', c); s.collection.objects.link(o); o.data.materials.append(m)
    def ball(x, y, rx, ry, m):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=48, ring_count=24, location=(x, y, 0.18))
        o = bpy.context.object; o.scale = (rx, ry, 0.05); add(o, m)
    for mr in (False, True):
        curve(wing, mr, 0.026, plum); curve(feeler, mr, 0.017, plum)
        ball((1 if mr else -1) * 0.155, 0.43, 0.035, 0.035, plum)
    ball(0, -0.048, 0.033, 0.17, plum)
    w = bpy.data.worlds.new('w'); s.world = w; w.use_nodes = True
    bg = w.node_tree.nodes['Background']; bg.inputs[0].default_value = (0.75, 0.72, 0.85, 1); bg.inputs[1].default_value = 0.55
    def light(loc, energy, size, color):
        l = bpy.data.lights.new('l', 'AREA'); l.energy = energy; l.size = size; l.color = color
        o = bpy.data.objects.new('l', l); o.location = loc; s.collection.objects.link(o)
        o.rotation_euler = (-o.location).to_track_quat('-Z', 'Y').to_euler()
    light((-2, 2.4, 2.6), 90, 1.6, (1, 0.97, 0.95))
    light((2.4, -2, 1.6), 25, 2.0, (0.75, 0.6, 1.0))
    s.render.filepath = os.path.join(out, 'carrom_striker.webp'); bpy.ops.render.render(write_still=True)

# Trail texture: tail on the left. The striker's centre sits at u = 0.875, the last part is a round cap around it.
def trail():
    s = scene(512, 128, 4.0, 48)
    nx, ny = 384, 128
    def smooth(a, b, x):
        t = min(max((x - a) / (b - a), 0), 1); return t * t * (3 - 2 * t)
    def mix(a, b, t): return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))
    verts, cols, faces = [], [], []
    for i in range(nx + 1):
        u = i / nx
        t = min(u / 0.875, 1)
        past = max(u - 0.875, 0) * 520  # board units beyond the striker's centre
        for j in range(ny + 1):
            v = j / ny * 2 - 1
            verts.append((u * 4 - 2, v * 0.5, 0))
            y = v * 65  # board units across
            half = 3 + 34 * t ** 0.9
            if past > 0: half = math.sqrt(max(37 ** 2 - past ** 2, 0.01))
            d = abs(y) / half
            body = 1 - smooth(0.45, 1.1, d)
            # silky ribbons that weave across each other
            silk = sum(math.exp(-((y / half - c - a * math.sin(t * f + p)) / 0.075) ** 2)
                       for c, a, f, p in ((-0.5, 0.25, 9, 0.0), (0.5, 0.25, 9, 3.14), (0.0, 0.42, 13, 1.2), (0.0, 0.42, 13, 4.3)))
            silk *= (1 - smooth(0.8, 1.05, d))
            core = math.exp(-(d / 0.28) ** 2) * smooth(0.3, 1.0, t)
            r = math.hypot(past, y)
            glow = math.exp(-(d / 1.15) ** 2) if past == 0 else math.exp(-(r / 44) ** 4)
            ring = math.exp(-((r - 39) / 9) ** 2) * smooth(0.8, 0.875, u)
            tip = 1 - smooth(18, 34, past)
            body *= tip; silk *= tip; core *= tip
            col = mix(lin('19C8FF'), lin('2F55FF'), smooth(0.05, 0.4, t))
            col = mix(col, lin('7A1FFF'), smooth(0.4, 0.75, t))
            col = mix(col, lin('C026F5'), smooth(0.75, 1.0, t))
            col = mix(col, lin('F4ECFF'), min(1, core * 0.9 + silk * 0.55))
            a = body * 0.62 + silk * 0.55 + core * 0.6 + glow * 0.4 + ring * 0.6
            a = min(1, a) * smooth(0.0, 0.5, t) * (1 - smooth(0.75, 1.0, abs(v))) * (1 - smooth(0.96, 1.0, u))
            cols.append((col[0], col[1], col[2], a))
    for i in range(nx):
        for j in range(ny):
            k = i * (ny + 1) + j
            faces.append((k, k + ny + 1, k + ny + 2, k + 1))
    me = bpy.data.meshes.new('t'); me.from_pydata(verts, [], faces)
    ca = me.color_attributes.new('c', 'FLOAT_COLOR', 'POINT')
    for i, c in enumerate(cols): ca.data[i].color = c
    emit(s, me, 'carrom_trail.webp')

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

striker(); trail(); spark()
