# Flat, vivid strikers, each with its own design. Run from the end of carrom_render.py, which provides bpy, os and out.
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

def petal(deg, length, wide, notch):
    t = math.radians(deg)
    u = X * math.cos(t) + Y * math.sin(t)  # along the petal
    v = Y * math.cos(t) - X * math.sin(t)
    f = np.clip(u / length, 0, 1)
    return (u > 0) & (u < length - notch * np.clip(1 - np.abs(v) / (wide * 0.45), 0, 1)) & (np.abs(v) < wide * np.sin(np.pi * f ** 0.85) ** 0.65)

# White coin, one big folded heart.
def love(p):
    p(circle(0.99), 'E0103F'); p(circle(0.86), 'FFF4F6')
    p(heart(0.04), 'FF2D5F'); p(heart(0.04) & (X > 0), 'D6003C')

# Night sky: a crescent moon and a few stars, no rings.
def galaxy(p):
    p(circle(0.99), '0B1650'); p(circle(0.99) & (X + Y < -0.25), '14246E')
    p(circle(0.46, -0.16, 0.06) & ~circle(0.40, 0.04, 0.18), 'FFD93B')
    for x, y, s in ((0.42, 0.34, 0.26), (0.30, -0.42, 0.18), (-0.30, 0.66, 0.11)): p(sparkle(x, y, s), 'FFFFFF')
    for x, y, s in ((0.70, -0.10, 0.04), (-0.62, -0.42, 0.05), (0.02, -0.72, 0.03), (0.06, 0.52, 0.035)): p(circle(s, x, y), '6FD8FF')

# One large blossom that fills the coin.
def sakura(p):
    p(circle(0.99), 'FF4F93')
    for i in range(5): p(petal(90 + i * 72, 0.88, 0.40, 0.17), 'FFE4EF')
    for i in range(5): p(petal(90 + i * 72, 0.50, 0.17, 0.0), 'FF9CC2')
    p(circle(0.17), 'E8186A')
    for i in range(5):
        x, y = at(0.28, 126 + i * 72); p(circle(0.055, x, y), 'FFC21A')

# Three curling wings of fire.
def phoenix(p):
    p(circle(0.99), '8F0A1E')
    for radius, turn, colour in ((0.93, 0, 'FF4B12'), (0.70, 22, 'FF9A0A'), (0.46, 44, 'FFE03A')):
        f = np.clip(R / radius, 0, 1)
        swirl = np.mod(A - np.radians(turn) - f * 2.6, 2 * np.pi / 3)
        p((R < radius) & (swirl < (1 - f) * 2.0 + 0.04), colour)
    p(circle(0.14), 'FFF6D0')

# A setting sun over three rolling waves.
def ocean(p):
    p(circle(0.99), '8FE8F0'); p(circle(0.34, 0, 0.30), 'FFB627')
    for base, shift, colour in ((0.02, 0.0, '18B8D0'), (-0.28, 1.9, '0A7FC2'), (-0.58, 3.8, '0A4A94')):
        p(circle(0.99) & (Y < base + 0.13 * np.sin(X * 6.5 + shift)), colour)
        p(circle(0.99) & (np.abs(Y - base - 0.13 * np.sin(X * 6.5 + shift)) < 0.028), 'FFFFFF')

# Violet geometry: a six-point star cut into two-tone blades.
def prism(p):
    p(circle(0.99), '4B1391'); p(circle(0.88), 'C9A0FF')
    for i in range(6):
        d = 90 + i * 60
        p(poly([(0, 0), at(0.88, d), at(0.46, d + 30)]), '8A3FE0')
        p(poly([(0, 0), at(0.88, d), at(0.46, d - 30)]), 'A866FF')
    for i in range(3):
        d = 90 + i * 120
        p(poly([(0, 0), at(0.36, d - 30), at(0.60, d), at(0.36, d + 30)]), '2A0760')

def save(name, design):
    img = np.zeros((N * SS, N * SS, 4), np.float32)
    def paint(mask, colour):
        img[mask, :3] = rgb(colour); img[mask, 3] = 1
    design(paint)
    img[(R >= 0.955) & (R < 0.99), :3] *= 0.72  # thin edge so the coin reads on any board
    small = img.reshape(N, SS, N, SS, 4)
    small = small.mean(axis=(1, 3))
    small[..., :3] /= np.maximum(small[..., 3:], 1e-6)
    pic = bpy.data.images.new(name, N, N, alpha=True)
    pic.pixels.foreach_set(np.clip(small[::-1], 0, 1).astype(np.float32).ravel())
    pic.file_format = 'WEBP'; pic.filepath_raw = os.path.join(out, name + '.webp'); pic.save()

for key, design in (('', love), ('_galaxy', galaxy), ('_sakura', sakura), ('_phoenix', phoenix), ('_ocean', ocean), ('_classic', prism)):
    save('carrom_striker' + key, design)
