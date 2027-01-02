# Sakura: traced from the owner's artwork. Points are pixels of that 1254 px picture.
S = 0.99 / 606.5
def g1(x, y): return (x / 1.807 + 100, y / 1.807 + 80)   # upper half was measured on this zoom
def g2(x, y): return (x / 1.807 + 100, y / 1.807 + 480)  # lower half on this one

def path(z, start, *curves):  # cubic curves, each as (control, control, end)
    pts = [np.array(z(*start))]
    for c in curves:
        p0, p1, p2, p3 = pts[-1], np.array(z(*c[0:2])), np.array(z(*c[2:4])), np.array(z(*c[4:6]))
        for t in np.linspace(0, 1, 25)[1:]:
            pts.append((1 - t) ** 3 * p0 + 3 * (1 - t) ** 2 * t * p1 + 3 * (1 - t) * t * t * p2 + t ** 3 * p3)
    return pts

def coin(pts, flip):  # picture pixels to coin space; flip mirrors to the right half
    return [(((1254 - p[0] if flip else p[0]) - 622.5) * S, (623.5 - p[1]) * S) for p in pts]

def stroke(pts, width):
    mask = np.zeros(X.shape, bool)
    half = width * S / 2
    k = N * SS / 2
    for (ax, ay), (bx, by) in zip(pts, pts[1:]):
        x0, x1 = max(int((min(ax, bx) - half + 1) * k), 0), int((max(ax, bx) + half + 1) * k) + 2
        y0, y1 = max(int((1 - max(ay, by) - half) * k), 0), int((1 - min(ay, by) + half) * k) + 2
        px, py = X[y0:y1, x0:x1] - ax, Y[y0:y1, x0:x1] - ay
        dx, dy = bx - ax, by - ay
        t = np.clip((px * dx + py * dy) / (dx * dx + dy * dy + 1e-12), 0, 1)
        mask[y0:y1, x0:x1] |= np.hypot(px - t * dx, py - t * dy) < half
    return mask

def sakura(p):
    for r, colour in ((0.99, 'AC0146'), (0.967, 'FF0488'), (0.919, 'AC0146'), (0.899, 'FD96CF')):
        p(circle(r), colour)
    dist = np.hypot(X / S + 622.5 - 627, 623.5 - Y / S - 611)
    soft = ramp(dist, ((0, 'A50037'), (60, 'C00240'), (120, 'E00159'), (180, 'FC0383'), (240, 'FD35A5'), (300, 'FD89D7'), (380, 'FCBAEB'), (500, 'FFDDF8')))
    hot = ramp(dist, ((0, 'A50037'), (60, 'C00240'), (120, 'E00159'), (180, 'FC0383'), (240, 'FD299E'), (340, 'FD55B8')))
    c1, c2 = (953, 958), (953, 238)  # the flower's heart in each zoom

    top = path(g1, c1, (860, 860, 760, 760, 690, 660), (630, 575, 610, 500, 612, 430), (618, 290, 720, 180, 835, 78), (890, 130, 955, 200, 955, 265))
    upper = (path(g1, c1, (860, 860, 760, 760, 690, 660), (670, 635, 640, 590, 625, 555), (565, 500, 480, 478, 400, 483), (300, 487, 190, 540, 118, 585), (145, 640, 180, 700, 215, 730), (165, 740, 100, 775, 50, 805))
             + path(g2, (50, 85), (95, 215, 180, 340, 300, 385), (420, 425, 520, 380, 640, 345), (750, 305, 850, 270, 953, 238)))
    lower = path(g2, c2, (850, 270, 740, 310, 640, 345), (590, 362, 530, 385, 480, 405), (380, 470, 296, 560, 293, 690), (292, 760, 310, 830, 335, 905),
                 (390, 895, 465, 872, 505, 825), (490, 880, 508, 960, 522, 1028), (620, 1022, 740, 990, 820, 920), (900, 850, 945, 750, 955, 640), (955, 500, 953, 350, 953, 238))
    # lower petals first so the upper ones overlap them
    for petal in (lower, upper, top):
        for flip in (False, True):
            shape = coin(petal, flip)
            if petal is top:
                shape = coin(top + [top[0]], flip)
            p(poly(shape), soft)

    def veins(z, tip, end, *bends):
        for b in bends:
            for flip in (False, True):
                p(stroke(coin(path(z, tip, b + end), flip), 2.2), 'FFE6F6')
    veins(g1, (835, 95), c1, (640, 290, 680, 620), (740, 260, 730, 600), (830, 250, 840, 600))
    veins(g1, (135, 590), c1, (300, 500, 600, 620), (320, 600, 600, 680), (270, 640, 550, 760))
    veins(g2, (68, 88), c2, (300, 90, 550, 270), (230, 180, 500, 330), (170, 250, 480, 420))
    veins(g2, (340, 885), c2, (340, 700, 520, 450), (400, 700, 600, 450), (300, 640, 450, 430))
    veins(g2, (530, 1005), c2, (600, 870, 850, 700), (680, 930, 930, 700), (550, 880, 750, 650))

    # the white edges
    for petal in (lower, upper, top):
        for flip in (False, True):
            edge = petal[:-1] if petal is not top else petal
            p(stroke(coin(edge if petal is not lower else petal, flip), 12.5), 'FFF4FC')

    inner = (
        path(g1, (955, 350), (935, 400, 830, 500, 828, 600), (826, 720, 900, 860, 953, 958)),
        path(g1, c1, (850, 850, 700, 705, 590, 705), (500, 705, 430, 760, 355, 772))
        + path(g2, (360, 48), (420, 110, 480, 230, 580, 272), (680, 295, 850, 260, 953, 238)),
        path(g2, c2, (820, 270, 680, 350, 610, 440), (560, 520, 575, 600, 575, 660), (575, 700, 572, 715, 570, 732), (620, 700, 700, 690, 790, 655), (900, 600, 953, 420, 953, 238)),
    )
    for i, petal in enumerate(inner):
        for flip in (False, True):
            p(poly(coin(petal, flip)), hot)
            p(stroke(coin(petal, flip), 3.5), 'FFB8E4')
    for z, a, b in ((g1, (955, 355), c1), (g1, (358, 772), c1), (g2, (570, 730), c2)):
        for flip in (False, True):
            p(stroke(coin([z(*a), z(*b)], flip), 2.2), 'FF8CCB')
