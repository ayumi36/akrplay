# Jewel-metal strikers. Run from the end of carrom_render.py, which provides bpy, math, os, out, scene and lin.
import bmesh

def mat(color, rough=0.25, metal=0.0, coat=0.4, glow=0.0):
    m = bpy.data.materials.new('m'); m.use_nodes = True
    b = m.node_tree.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value = lin(color)
    b.inputs['Roughness'].default_value = rough
    b.inputs['Metallic'].default_value = metal
    b.inputs['Coat Weight'].default_value = coat
    b.inputs['Coat Roughness'].default_value = 0.03
    b.inputs['Emission Color'].default_value = lin(color)
    b.inputs['Emission Strength'].default_value = glow
    return m

def add(o, m, smooth=True):
    o.data.materials.append(m)
    for p in getattr(o.data, 'polygons', []): p.use_smooth = smooth

def disc(r, z, depth, bevel, m):
    bpy.ops.mesh.primitive_cylinder_add(vertices=192, radius=r, depth=depth, location=(0, 0, z))
    o = bpy.context.object
    b = o.modifiers.new('b', 'BEVEL'); b.width = bevel; b.segments = 10; b.limit_method = 'ANGLE'
    add(o, m)

def torus(r, t, z, m):
    bpy.ops.mesh.primitive_torus_add(major_radius=r, minor_radius=t, major_segments=192, minor_segments=24, location=(0, 0, z))
    add(bpy.context.object, m)

# File suffix, rim metal, enamel ring, deep face, emblem, emblem wire, big gem, small gem, emblem shape, gem count.
STRIKERS = (
    ('', 'FFD27A', '7A10F0', '3C0A96', 'FF1466', 'FFE2A0', 'FFFFFF', 'FF5CA8', 'heart', 12),
    ('_galaxy', 'DCE6FF', '2430C8', '16127A', '12CFFF', 'F0A0FF', 'FFFFFF', 'C45CFF', 'star', 10),
    ('_sakura', 'FFC8A6', 'E80C6E', '96084C', 'FF5AA5', 'FFE0B0', 'FFF2C0', 'FF9CCB', 'blossom', 10),
    ('_phoenix', 'FFC038', 'B00A12', '520A04', 'FF5A00', 'FFE060', 'FFC000', 'FF3A0C', 'flame', 9),
    ('_ocean', 'E0F2FA', '0566E0', '053C86', '00D8D0', 'FFFFFF', '9CFFE8', '2F7BFF', 'wave', 12),
    ('_classic', 'FFD27A', '16161C', 'FFF1D0', 'E0101E', 'FFD27A', 'E0101E', 'FFE2A0', 'star', 10),
)

def striker(key, rim, ring, face, emblem, edge_c, big, small, shape, gems):
    s = scene(384, 384, 2.0, 128)
    # polished metal, candy enamel over metal, and a deep lacquered face
    gold, band, top = mat(rim, 0.16, 1.0, 0.0, 0.10), mat(ring, 0.24, 0.85, 0.5, 0.14), mat(face, 0.5, 0.25, 0.0, 0.22)
    jewel, bead, main, line = mat(big, 0.04, 0.9, 1.0, 0.12), mat(small, 0.04, 0.9, 1.0, 0.15), mat(emblem, 0.22, 0.6, 1.0, 0.18), mat(edge_c, 0.12, 1.0, 0.0)
    ray = mat(ring, 0.18, 1.0, 0.5, 0.05)
    def gem(x, y, r, m, z):  # cut stone in a metal seat
        bpy.ops.mesh.primitive_torus_add(major_radius=r * 1.08, minor_radius=r * 0.28, location=(x, y, z))
        add(bpy.context.object, gold)
        bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=2, radius=r, location=(x, y, z))
        add(bpy.context.object, m, False)
    disc(0.995, 0, 0.24, 0.06, gold)
    disc(0.915, 0.05, 0.18, 0.04, band)
    disc(0.745, 0.10, 0.12, 0.025, top)
    torus(0.915, 0.02, 0.14, gold)
    torus(0.745, 0.032, 0.163, gold)
    torus(0.69, 0.008, 0.162, line)
    # sunburst cut into the face
    for i in range(48):
        a = i * 2 * math.pi / 48
        reach = 0.67 if i % 2 == 0 else 0.6
        bpy.ops.mesh.primitive_cone_add(vertices=4, radius1=0.004, radius2=0.015, depth=reach - 0.2,
            location=((reach + 0.2) / 2 * math.cos(a), (reach + 0.2) / 2 * math.sin(a), 0.158), rotation=(0, math.pi / 2, a))
        add(bpy.context.object, ray, False)
    # stones round the enamel, fine beads between them
    for i in range(gems):
        a = i * 2 * math.pi / gems + math.pi / 2
        gem(0.832 * math.cos(a), 0.832 * math.sin(a), 0.045, jewel, 0.15)
        for k in (0.33, 0.5, 0.67):
            b = a + k * 2 * math.pi / gems
            bpy.ops.mesh.primitive_uv_sphere_add(segments=16, ring_count=8, radius=0.016 if k == 0.5 else 0.011, location=(0.832 * math.cos(b), 0.832 * math.sin(b), 0.14))
            add(bpy.context.object, gold)
    # emblem: creased along each lobe so the light breaks across it
    edge = outline(shape)
    n, rings = len(edge), 24
    verts, faces = [], []
    for j in range(rings):
        k = 1 - j / rings
        z = 0.17 + 0.13 * (1 - k)
        verts += [(x * k, y * k, z) for x, y in edge]
    verts.append((0, 0, 0.30))
    for j in range(rings - 1):
        for i in range(n):
            a, b = j * n + i, j * n + (i + 1) % n
            faces.append((a, a + n, b + n, b))
    peak = len(verts) - 1
    for i in range(n):
        faces.append(((rings - 1) * n + i, peak, (rings - 1) * n + (i + 1) % n))
    me = bpy.data.meshes.new('h'); me.from_pydata(verts, [], faces)
    o = bpy.data.objects.new('h', me); s.collection.objects.link(o); add(o, main, False)
    me.validate()
    bm = bmesh.new(); bm.from_mesh(me); bmesh.ops.recalc_face_normals(bm, faces=bm.faces); bm.to_mesh(me); bm.free()
    def wire(points, depth):
        c = bpy.data.curves.new('r', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = depth
        sp = c.splines.new('POLY'); sp.points.add(len(points) - 1); sp.use_cyclic_u = True
        for i, p in enumerate(points): sp.points[i].co = (*p, 1)
        o = bpy.data.objects.new('r', c); s.collection.objects.link(o); o.data.materials.append(line)
    wire([(x, y, 0.178) for x, y in edge], 0.026)
    wire([(x * 0.62, y * 0.62, 0.232) for x, y in edge], 0.009)
    gem(0, 0, 0.12, jewel if shape != 'heart' else bead, 0.30)
    w = bpy.data.worlds.new('w'); s.world = w; w.use_nodes = True
    bg = w.node_tree.nodes['Background']; bg.inputs[0].default_value = (0.55, 0.55, 0.65, 1); bg.inputs[1].default_value = 0.4
    def light(loc, energy, size, color):
        l = bpy.data.lights.new('l', 'AREA'); l.energy = energy; l.size = size; l.color = color
        o = bpy.data.objects.new('l', l); o.location = loc; s.collection.objects.link(o)
        o.rotation_euler = (-o.location).to_track_quat('-Z', 'Y').to_euler()
    light((-1.6, 2.0, 2.2), 85, 1.1, (1, 0.96, 0.92))
    light((2.4, -1.8, 1.4), 45, 0.8, (0.8, 0.72, 1.0))
    light((2.2, 1.6, 0.9), 22, 0.5, (1, 1, 1))
    light((-2.4, -1.2, 1.0), 22, 0.5, (1, 0.85, 0.8))
    light((0, 0, 3.5), 14, 2.5, (1, 1, 1))
    s.render.filepath = os.path.join(out, 'carrom_striker' + key + '.webp'); bpy.ops.render.render(write_still=True)

for look in STRIKERS: striker(*look)
