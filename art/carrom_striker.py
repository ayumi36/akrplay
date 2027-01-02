# Flat, vivid, minimal strikers. Run from the end of carrom_render.py, which provides bpy, os and out.
import numpy as np

N, SS = 384, 4
Y, X = np.mgrid[0:N * SS, 0:N * SS].astype(np.float32)
X = (X + 0.5) / (N * SS) * 2 - 1
Y = 1 - (Y + 0.5) / (N * SS) * 2  # up is positive
R, A = np.hypot(X, Y), np.arctan2(Y, X)

def rgb(h): return np.array([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)], np.float32)

def circle(r, x=0.0, y=0.0): return np.hypot(X - x, Y - y) < r

def poly(points):
    inside = np.zeros(X.shape, bool)
    for (x1, y1), (x2, y2) in zip(points, points[1:] + points[:1]):
        if y1 != y2:
            inside ^= ((Y < y1) != (Y < y2)) & (X < x1 + (Y - y1) * (x2 - x1) / (y2 - y1))
    return inside

def at(r, deg): return (r * math.cos(math.radians(deg)), r * math.sin(math.radians(deg)))

def heart(s, dy=0.0):
    pts = []
    for i in range(160):
        t = i * math.pi / 80
        y = 13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)
        pts.append((16 * math.sin(t) ** 3 * s, (y + 2.5) * s + dy))
    return poly(pts)

def sparkle(x, y, s):
    return (np.abs(X - x) / s) ** 0.6 + (np.abs(Y - y) / s) ** 0.6 < 1

# Shared rim: dark edge, bright ring, thin dark line, flat face.
def frame(p, ring, dark, face):
    for r, colour in ((0.99, dark), (0.962, ring), (0.895, dark), (0.868, face)):
        p(circle(r), colour)

def love(p):
    frame(p, 'FF1F55', 'A8002F', 'FFF1F4')
    p(heart(0.037, -0.07), 'FF1F55')  # sits a little low so it looks centred

def galaxy(p):
    frame(p, '2B3FC4', '0A1250', '14206E')
    p(circle(0.46, -0.08, -0.04) & ~circle(0.40, 0.12, 0.10), 'FFD93B')
    p(sparkle(0.32, 0.30, 0.26), 'FFFFFF')

def phoenix(p):
    frame(p, 'FF5A14', '8F0A1E', 'B8102A')
    f = np.clip(R / 0.68, 0, 1)
    swirl = np.mod(A - f * 2.4, 2 * np.pi / 3)
    p((R < 0.68) & (swirl < (1 - f) * 1.7 + 0.05), 'FFC21A')
    p(circle(0.13), 'FFF1C2')

def ocean(p):
    frame(p, '0A8FD0', '064A80', '7FE3EA')
    for base in (0.28, 0.0, -0.28):
        p((np.abs(X) < 0.60) & (np.abs(Y - base - 0.09 * np.sin(X * 7.5)) < 0.055), '0A6FAE')

def prism(p):
    frame(p, '8A3FE0', '3A0C7A', 'D9BFFF')
    for i, colour in enumerate(('A866FF', '7A2FD6', '4B1391')):
        d = 90 + i * 120
        p(poly([(0, 0), at(0.58, d - 60), at(0.58, d), at(0.58, d + 60)]), colour)

def ramp(value, stops):
    xs = [s[0] for s in stops]
    cols = np.array([rgb(s[1]) for s in stops])
    return np.dstack([np.interp(value, xs, cols[:, i]) for i in range(3)]).astype(np.float32)

# sakura() is traced from the owner's artwork and lives in its own file.
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'carrom_sakura.py')).read())

# Drop the original art at art/sakura_striker.png and it is used instead of the drawing above.
def own_art(path):
    src = bpy.data.images.load(path)
    w, h = src.size
    px = np.empty(w * h * 4, np.float32); src.pixels.foreach_get(px)
    px = px.reshape(h, w, 4)[::-1]
    # the coin sits in the middle of the picture, a little inside its edges
    gx = np.clip(((0.497 + X * 0.485) * w).astype(int), 0, w - 1)
    gy = np.clip(((0.497 - Y * 0.485) * h).astype(int), 0, h - 1)
    img = px[gy, gx].copy()
    img[R >= 0.99] = 0
    return img

def save(name, design):
    img = np.zeros((N * SS, N * SS, 4), np.float32)
    def paint(mask, colour):
        img[mask, :3] = rgb(colour) if isinstance(colour, str) else colour[mask]
        img[mask, 3] = 1
    if design is sakura and os.path.exists('art/sakura_striker.png'):
        img = own_art('art/sakura_striker.png')
    else:
        design(paint)
    small = img.reshape(N, SS, N, SS, 4)
    small = small.mean(axis=(1, 3))
    small[..., :3] /= np.maximum(small[..., 3:], 1e-6)
    pic = bpy.data.images.new(name, N, N, alpha=True)
    pic.pixels.foreach_set(np.clip(small[::-1], 0, 1).astype(np.float32).ravel())
    pic.file_format = 'WEBP'; pic.filepath_raw = os.path.join(out, name + '.webp'); pic.save()

for key, design in (('', love), ('_galaxy', galaxy), ('_sakura', sakura), ('_phoenix', phoenix), ('_ocean', ocean), ('_classic', prism)):
    save('carrom_striker' + key, design)
