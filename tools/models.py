"""独自モデル(geo.json)とテクスチャの生成。寸法は1/16ブロック単位、正面は-Z。"""
import json, math, os, random
from PIL import Image, ImageDraw
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/friendlyhorror')

def paint(base, noise=8, grad=0.0, art=None, edge=0.82, faces=None):
    """単色+ノイズ+縦グラデ+縁の陰影。art(draw,face,w,h) で上描き。"""
    def f(face, w, h, rng):
        b = (faces or {}).get(face, base)
        im = Image.new('RGBA', (w, h)); px = im.load()
        for y in range(h):
            for x in range(w):
                n = rng.randint(-noise, noise); k = 1 - grad * y / max(1, h - 1)
                if x in (0, w - 1) or y in (0, h - 1): k *= edge
                px[x, y] = tuple(max(0, min(255, int(c * k + n))) for c in b[:3]) + ((b[3] if len(b) > 3 else 255),)
        if art: art(ImageDraw.Draw(im), face, w, h)
        return im
    return f

class Model:
    def __init__(s, name, d=4): s.name, s.d, s.bones, s.items, s.rng = name, d, {}, [], random.Random(name)
    def bone(s, n, parent=None, pivot=(0, 0, 0), rot=None):
        b = {'name': n, 'pivot': list(pivot)}
        if parent: b['parent'] = parent
        if rot: b['rotation'] = list(rot)
        s.bones[n] = b
    def cube(s, bone, o, size, p, glow=None, rot=None, pivot=None, inflate=0):
        c = {'origin': list(o), 'size': list(size), 'uv': {}}
        if rot: c['rotation'], c['pivot'] = list(rot), list(pivot or o)
        if inflate: c['inflate'] = inflate
        s.bones[bone].setdefault('cubes', []).append(c)
        w, h, d = size
        for f, (a, b) in {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h), 'up': (w, d), 'down': (w, d)}.items():
            if a <= 0 or b <= 0: continue
            W, H = max(1, round(a * s.d)), max(1, round(b * s.d))
            g = None
            if glow:
                g = Image.new('RGBA', (W, H)); glow(ImageDraw.Draw(g), f, W, H)
            s.items.append((c, f, a, b, p(f, W, H, s.rng), g))
    def save(s):
        items = sorted(s.items, key=lambda i: -i[4].height); size = 64
        while True:
            x = y = row = 0; pos = []; ok = True
            for it in items:
                w, h = it[4].size
                if x + w > size: x, y, row = 0, y + row, 0
                if w > size or y + h > size: ok = False; break
                pos.append((x, y)); x += w; row = max(row, h)
            if ok: break
            size *= 2
        tex, gl = Image.new('RGBA', (size, size)), Image.new('RGBA', (size, size)); any_glow = False
        for (c, f, a, b, im, g), (x, y) in zip(items, pos):
            tex.paste(im, (x, y)); c['uv'][f] = {'uv': [x / s.d, y / s.d], 'uv_size': [im.width / s.d, im.height / s.d]}
            if g: gl.paste(g, (x, y)); any_glow = True
        geo = {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {'identifier': 'geometry.' + s.name, 'texture_width': size // s.d, 'texture_height': size // s.d, 'visible_bounds_width': 6, 'visible_bounds_height': 7, 'visible_bounds_offset': [0, 2, 0]}, 'bones': list(s.bones.values())}]}
        for d in ('geo', 'textures/entity'): os.makedirs(f'{OUT}/{d}', exist_ok=True)
        json.dump(geo, open(f'{OUT}/geo/{s.name}.geo.json', 'w'), separators=(',', ':'))
        tex.save(f'{OUT}/textures/entity/{s.name}.png')
        if any_glow: gl.save(f'{OUT}/textures/entity/{s.name}_glow.png')

def on(face, fn):  # 指定面だけに描く
    return lambda d, f, w, h: fn(d, w, h) if f == face else None

# ---- プレイヤー型: バニラのスキン配置そのまま(画像はゲーム側の steve.png / alex.png を参照し、同梱しない) ----
def player(name, slim=False, eyes=None, over=None, split=False):
    g = lambda u, v, w, h: {'uv': [u, v], 'uv_size': [w, h]}
    def box(o, size, u, v, vo=0, inflate=0):
        w, h, d = size
        c = {'origin': o, 'size': size, 'uv': {'east': g(u, v + d + vo, d, h), 'north': g(u + d, v + d + vo, w, h), 'west': g(u + d + w, v + d + vo, d, h), 'south': g(u + 2 * d + w, v + d + vo, w, h), 'up': g(u + d, v, w, d), 'down': g(u + d + w, v, w, d)}}
        if inflate: c['inflate'] = inflate
        return c
    B = lambda n, p, piv, cubes=(): {k: x for k, x in dict(name=n, parent=p, pivot=piv, cubes=list(cubes)).items() if x}
    W = 3 if slim else 4
    bones = [B('root', None, [0, 0, 0]), B('body', 'root', [0, 12, 0], [box([-4, 12, -2], [8, 12, 4], 16, 16)]),
        B('head', 'body', [0, 24, 0], [box([-4, 24, -4], [8, 8, 8], 0, 0), box([-4, 24, -4], [8, 8, 8], 32, 0, inflate=0.5)]),
        B('ra', 'body', [-5, 22, 0], [box([-4 - W, 18, -2], [W, 6, 4], 40, 16)]), B('rf', 'ra', [-6, 18, 0], [box([-4 - W, 12, -2], [W, 6, 4], 40, 16, 6)]),
        B('la', 'body', [5, 22, 0], [box([4, 18, -2], [W, 6, 4], 32, 48)]), B('lf', 'la', [6, 18, 0], [box([4, 12, -2], [W, 6, 4], 32, 48, 6)]),
        B('rl', 'root', [-1.9, 12, 0], [box([-3.9, 6, -2], [4, 6, 4], 0, 16)]), B('rs', 'rl', [-1.9, 6, 0], [box([-3.9, 0, -2], [4, 6, 4], 0, 16, 6)]),
        B('ll', 'root', [1.9, 12, 0], [box([-0.1, 6, -2], [4, 6, 4], 16, 48)]), B('ls', 'll', [1.9, 6, 0], [box([-0.1, 0, -2], [4, 6, 4], 16, 48, 6)])]
    if split:   # 頭を上下に割り、下あごを外れてぶら下げる。口の中はスキンの未使用領域(0,0)(24,0)に重ね貼りで描く
        def side(v, h): return {'east': g(0, v, 8, h), 'north': g(8, v, 8, h), 'west': g(16, v, 8, h), 'south': g(24, v, 8, h)}
        maw = g(0, 0, 8, 8)
        hd = next(b for b in bones if b['name'] == 'head')
        hd['cubes'] = [{'origin': [-4, 26, -4], 'size': [8, 6, 8], 'uv': {**side(8, 6), 'up': g(8, 0, 8, 8), 'down': maw}},
            {'origin': [-3.4, 21.5, -3], 'size': [6.8, 4.6, 6], 'uv': {f: maw for f in ('east', 'north', 'west', 'south')}},
            {'origin': [-3.8, 24.6, -3.9], 'size': [7.6, 1.5, 0.01], 'uv': {'north': g(24, 0, 8, 2), 'south': g(24, 0, 8, 2)}}]
        bones.append({'name': 'jaw', 'parent': 'head', 'pivot': [0, 25.6, 3], 'rotation': [24, 0, 8], 'cubes': [
            {'origin': [-4, 23.6, -4.2], 'size': [8, 2, 8], 'uv': {**side(14, 2), 'up': maw, 'down': g(16, 0, 8, 8)}},
            {'origin': [-3.8, 25.6, -3.6], 'size': [7.6, 1.4, 0.01], 'uv': {'north': g(24, 4, 8, 2), 'south': g(24, 4, 8, 2)}}]})
    os.makedirs(f'{OUT}/geo', exist_ok=True); os.makedirs(f'{OUT}/textures/entity', exist_ok=True)
    json.dump({'format_version': '1.12.0', 'minecraft:geometry': [{'description': {'identifier': 'geometry.' + name, 'texture_width': 64, 'texture_height': 64, 'visible_bounds_width': 4, 'visible_bounds_height': 4, 'visible_bounds_offset': [0, 1, 0]}, 'bones': bones}]}, open(f'{OUT}/geo/{name}.geo.json', 'w'), separators=(',', ':'))
    if eyes:
        e = Image.new('RGBA', (64, 64))
        for x, c in eyes.items(): e.putpixel((x, 12), c)
        e.save(f'{OUT}/textures/entity/{name}_glow.png')
    if over:    # スキンの上に不透明で重ねるドット {(x, y): 色}
        e = Image.new('RGBA', (64, 64))
        for p, c in over.items(): e.putpixel(p, tuple(c) + (255,) * (4 - len(c)))
        e.save(f'{OUT}/textures/entity/{name}_over.png')
WHITE = (255, 255, 255, 255)
EYE = (9, 10, 13, 14)
def herobrine(): player('herobrine', eyes={x: WHITE for x in EYE}, over={(x, 12): WHITE for x in EYE})
def steve_dweller():
    """既定のスティーブの姿・瞳の無い白目・目の下の影・外れたあご(伝承の特徴)。"""
    o = {(x, y): (46 - 5 * ((x + y) % 3), 4, 8) for x in range(8) for y in range(8)}
    for x in range(8):
        for y in range(2): c = (226, 220, 196) if x % 2 or not y else (40, 4, 8); o[24 + x, y] = o[24 + x, 5 - y] = c
    for x in EYE: o[x, 12] = WHITE; o[x, 13] = (24, 12, 12); o[x, 14] = (62, 36, 28)
    player('steve_dweller', eyes={x: WHITE for x in EYE}, over=o, split=True)
def green_steve(): player('green_steve', eyes={10: (120, 255, 120, 255), 13: (120, 255, 120, 255)})
def giant_alex():
    """血で汚れたアレックスのスキン(伝承の特徴)。"""
    o = {}
    for x, y, n in ((9, 13, 3), (14, 13, 3), (11, 14, 2), (20, 20, 6), (22, 20, 4), (25, 20, 8), (27, 21, 3), (41, 26, 6), (45, 27, 5), (46, 25, 7), (37, 58, 6), (38, 57, 7), (5, 21, 4), (7, 24, 5), (21, 53, 5)):
        for i in range(n): o[x, y + i] = (150 - 12 * i, 10, 12)
    player('giant_alex', slim=True, eyes={x: (150, 14, 14, 255) for x in (10, 13)}, over=o)

def humanoid(m, body, limb, leg, head, head_glow=None, hand=None):
    """1px=1ドットのプレイヤー体型(自作スキン用)"""
    m.bone('root'); m.bone('body', 'root', (0, 12, 0)); m.cube('body', (-4, 12, -2), (8, 12, 4), body); m.bone('head', 'body', (0, 24, 0)); m.cube('head', (-4, 24, -4), (8, 8, 8), head, head_glow)
    for s, a, f, l, sh in ((-1, 'ra', 'rf', 'rl', 'rs'), (1, 'la', 'lf', 'll', 'ls')):
        x = lambda lo, w: lo if s > 0 else -lo - w
        m.bone(a, 'body', (s * 5, 22, 0)); m.cube(a, (x(4, 4), 18, -2), (4, 6, 4), limb); m.bone(f, a, (s * 6, 18, 0)); m.cube(f, (x(4, 4), 12, -2), (4, 6, 4), hand or limb)
        m.bone(l, 'root', (s * 2, 12, 0)); m.cube(l, (x(0, 4), 6, -2), (4, 6, 4), leg); m.bone(sh, l, (s * 2, 6, 0)); m.cube(sh, (x(0, 4), 0, -2), (4, 6, 4), leg)
def entity_303():
    """白いパーカーと赤い目、という伝承の特徴だけを使った自作スキン"""
    m = Model('entity_303', 1); wh = (222, 222, 226); bk = (20, 20, 24); red = (255, 30, 24, 255)
    def front(d, w, h): d.rectangle([3, 0, 4, h], fill=bk + (255,)); d.point([(2, 1), (2, 2), (5, 1), (5, 2)], fill=(168, 168, 176, 255)); d.point([(1, 8), (6, 8)], fill=(168, 168, 176, 255))
    face = on('north', lambda d, w, h: [d.point([(1, 4), (2, 4), (5, 4), (6, 4)], fill=red), d.point([(2, 5), (5, 5)], fill=(120, 10, 10, 255))])
    cuff = lambda d, f, w, h: d.rectangle([0, 3, w, h], fill=bk + (255,)) if f not in ('up', 'down') else None
    humanoid(m, paint(wh, 5, 0.12, on('north', front), .92), paint(wh, 5, 0.1, None, .92), paint(bk, 5, 0, None, .8), paint((12, 12, 14), 3, 0, face, .9), on('north', lambda d, w, h: d.point([(1, 4), (2, 4), (5, 4), (6, 4)], fill=red)), paint(wh, 5, 0.1, cuff, .92))
    H = paint(wh, 5, 0.05, None, .88)
    for o, s in (((-5, 31.6, -4.6), (10, 1.4, 9.6)), ((-5, 24, 4), (10, 8, 1.2)), ((-5, 24, -4.6), (1.2, 8, 9)), ((3.8, 24, -4.6), (1.2, 8, 9)), ((-4.5, 23, -2.6), (9, 1.6, 6))): m.cube('head' if o[1] > 23.5 else 'body', o, s, H)
    m.save()
def null_entity():
    m = Model('null_entity', 1); v = paint((5, 5, 7), 2, 0, None, 1.0)
    humanoid(m, v, v, v, v); m.save()
    # 目だけが後から白く灯る
    g = json.load(open(f'{OUT}/geo/null_entity.geo.json')); hd = next(b for b in g['minecraft:geometry'][0]['bones'] if b['name'] == 'head')['cubes'][0]['uv']['north']['uv']
    t = Image.open(f'{OUT}/textures/entity/null_entity.png'); e = Image.new('RGBA', t.size)
    for x in (2, 5): e.putpixel((int(hd[0]) + x, int(hd[1]) + 4), (235, 235, 245, 255))
    e.save(f'{OUT}/textures/entity/null_entity_glow.png')
def white_enderman():
    m = Model('white_enderman', 1); w_ = paint((236, 238, 240), 5, 0.05, None, .93); gr = (70, 255, 110, 255)
    m.bone('root'); m.bone('body', 'root', (0, 30, 0)); m.cube('body', (-4, 30, -2), (8, 12, 4), w_); m.bone('head', 'body', (0, 42, 0)); m.bone('jaw', 'body', (0, 42, 0))
    eyes = on('north', lambda d, w, h: d.point([(0, 3), (1, 3), (2, 3), (5, 3), (6, 3), (7, 3)], fill=gr))
    m.cube('head', (-4, 44, -4), (8, 6, 8), paint((236, 238, 240), 5, 0, eyes, .93), eyes); m.cube('jaw', (-4, 42, -4), (8, 2, 8), paint((206, 210, 214), 5, 0, None, .9))
    for s, a, f, l, sh in ((-1, 'ra', 'rf', 'rl', 'rs'), (1, 'la', 'lf', 'll', 'ls')):
        x = lambda lo, w: lo if s > 0 else -lo - w
        m.bone(a, 'body', (s * 5, 40, 0)); m.cube(a, (x(4, 2), 27, -1), (2, 15, 2), w_); m.bone(f, a, (s * 5, 27, 0)); m.cube(f, (x(4, 2), 12, -1), (2, 15, 2), w_)
        m.bone(l, 'root', (s * 2, 30, 0)); m.cube(l, (x(1, 2), 15, -1), (2, 15, 2), w_); m.bone(sh, l, (s * 2, 15, 0)); m.cube(sh, (x(1, 2), 0, -1), (2, 15, 2), w_)
    m.bone('block', 'body', (0, 28, -10)); m.cube('block', (-5, 23, -15), (10, 10, 10), paint((122, 88, 60), 14, 0.1, lambda d, f, w, h: d.rectangle([0, 0, w, h if f == 'up' else 1], fill=(222, 226, 226, 255)) if f != 'down' else None, .9)); m.save()

SKIN = (226, 205, 192)
def hair(c=(24, 20, 24)):
    def strands(d, f, w, h):
        for x in range(0, w, 3): d.line([(x, 0), (x, h)], fill=tuple(max(0, v - 10) for v in c) + (255,))
        for x in range(1, w, 7): d.line([(x, 0), (x, h * 2 // 3)], fill=tuple(v + 22 for v in c) + (255,))
    return paint(c, 4, 0.2, strands)

def kuchisake():
    m = Model('kuchisake'); coat = (150, 24, 32); dark = (92, 12, 20); stock = (34, 28, 34)
    m.bone('root'); m.bone('body', 'root', (0, 14, 0)); m.bone('head', 'body', (0, 25, 0)); m.bone('mask', 'head', (0, 27, -4)); m.bone('skirt', 'root', (0, 14, 0))
    def face(d, w, h):
        for x in (w * 5 // 32, w * 19 // 32):
            d.ellipse([x, h * 7 // 32, x + 8, h * 12 // 32], fill=(250, 246, 240, 255)); d.ellipse([x + 3, h * 7 // 32, x + 6, h * 11 // 32], fill=(70, 8, 12, 255))
            d.line([(x - 1, h * 7 // 32), (x + 9, h * 6 // 32)], fill=(20, 12, 14, 255), width=1)
        d.polygon([(1, h * 17 // 32), (w // 2, h * 24 // 32), (w - 2, h * 17 // 32), (w - 6, h * 25 // 32), (w // 2, h * 29 // 32), (5, h * 25 // 32)], fill=(96, 6, 14, 255))
        d.line([(1, h * 17 // 32), (w // 2, h * 24 // 32), (w - 2, h * 17 // 32)], fill=(190, 30, 38, 255), width=1)
        for x in range(6, w - 5, 3): 
            y = h * 24 // 32 - abs(x - w // 2) * 5 // 16
            d.polygon([(x, y), (x + 2, y), (x + 1, y + 3)], fill=(244, 236, 220, 255)); d.polygon([(x, y + 6), (x + 2, y + 6), (x + 1, y + 3)], fill=(236, 226, 208, 255))
    m.cube('head', (-4, 25, -4), (8, 8, 8), paint(SKIN, 4, 0.05, on('north', face)))
    m.cube('mask', (-4.3, 25.2, -4.4), (8.6, 4.6, 5), paint((240, 240, 238), 3, 0.05, lambda d, f, w, h: [d.line([(0, y), (w, y)], fill=(212, 212, 212, 255)) for y in (h // 3, h * 2 // 3)]))
    H = hair(); m.cube('head', (-4.6, 31.4, -4.7), (9.2, 2.2, 9.4), H); m.cube('head', (-4.6, 13, 2), (9.2, 20, 2.8), H); m.cube('head', (-4.8, 18, -3.5), (1.2, 15, 6), H); m.cube('head', (3.6, 18, -3.5), (1.2, 15, 6), H); m.cube('head', (-4.4, 30.8, -4.7), (2, 1.4, 1), H); m.cube('head', (2.6, 30.4, -4.7), (1.8, 1.8, 1), H)
    def buttons(d, f, w, h):
        if f == 'north':
            d.line([(w // 2, 0), (w // 2, h)], fill=(70, 8, 14, 255)); [d.ellipse([w // 2 + 3, y, w // 2 + 6, y + 3], fill=(212, 178, 88, 255)) for y in range(5, h - 4, 11)]
            d.polygon([(w // 2 - 7, 0), (w // 2, 13), (w // 2 + 7, 0)], fill=(236, 226, 220, 255)); d.line([(w // 2 - 8, 0), (w // 2, 14), (w // 2 + 8, 0)], fill=(80, 8, 16, 255), width=2)
    m.cube('body', (-4, 14, -2.5), (8, 11, 5), paint(coat, 7, 0.15, buttons)); m.cube('body', (-4.2, 14, -2.7), (8.4, 1.6, 5.4), paint(dark, 5))
    m.cube('skirt', (-4.5, 6, -3), (9, 8.5, 6), paint(coat, 7, 0.35, on('north', lambda d, w, h: d.line([(w // 2, 0), (w // 2, h)], fill=(70, 8, 14, 255), width=2)))); m.cube('skirt', (-5, 4, -3.4), (10, 3, 6.8), paint(dark, 6, 0.2))
    for s, a, f, l, sh in ((-1, 'ra', 'rf', 'rl', 'rs'), (1, 'la', 'lf', 'll', 'ls')):
        x = lambda lo, w: lo if s > 0 else -lo - w
        m.bone(a, 'body', (s * 5, 24, 0)); m.cube(a, (x(4, 3), 18.5, -1.5), (3, 6.5, 3), paint(coat, 7, 0.1)); m.bone(f, a, (s * 5.5, 18.5, 0))
        m.cube(f, (x(4, 3), 13.5, -1.5), (3, 5, 3), paint(coat, 7, 0.2)); m.cube(f, (x(4.4, 2.2), 11, -1.1), (2.2, 2.6, 2.2), paint(SKIN, 4))
        m.bone(l, 'root', (s * 2, 13, 0)); m.cube(l, (x(0.7, 2.6), 6.5, -1.3), (2.6, 6.5, 2.6), paint(stock, 4)); m.bone(sh, l, (s * 2, 6.5, 0)); m.cube(sh, (x(0.7, 2.6), 0.8, -1.3), (2.6, 5.7, 2.6), paint(stock, 4)); m.cube(sh, (x(0.5, 3), 0, -3), (3, 1.6, 4.6), paint((160, 16, 26), 5))
    steel = paint((186, 192, 200), 6, 0.0, lambda d, f, w, h: d.line([(w - 1, 0), (w - 1, h)], fill=(244, 248, 252, 255))); rust = paint((58, 34, 34), 6)
    m.bone('sciss', 'rf', (-5.5, 11.5, 0))
    for n, s in (('blade_a', -1), ('blade_b', 1)):
        m.bone(n, 'sciss', (-5.5, 11, -4)); m.cube(n, (-6.1 + s * 0.35, 10.4 , -19), (0.8, 1.7, 15), steel); m.cube(n, (-6.3 + s * 1.6, 10.2, -4), (1.4, 1.4, 5), rust); m.cube(n, (-6.8 + s * 2.1, 10, 0.5), (2.6, 1.8, 2.6), rust)
    m.save()

def teketeke():
    m = Model('teketeke'); navy = (30, 36, 64); white = (206, 206, 204)
    m.bone('root'); m.bone('body', 'root', (0, 3, 6), (58, 0, 0)); m.bone('head', 'body', (0, 16, 6), (-52, 0, 0))
    def sailor(d, f, w, h):
        if f in ('north', 'south'):
            d.polygon([(0, 0), (w, 0), (w // 2, h // 2)], fill=navy + (255,)); d.line([(3, 0), (w // 2, h // 2 - 4), (w - 4, 0)], fill=(230, 230, 230, 255))
        if f == 'north': d.polygon([(w // 2 - 6, h // 2 - 2), (w // 2 + 6, h // 2 - 2), (w // 2, h // 2 + 12)], fill=(150, 26, 34, 255))
        for x in range(0, w, 4): d.line([(x, h), (x, h - (x * 7 % 11))], fill=(70, 14, 18, 255), width=2)
    m.cube('body', (-4, 4, 3.8), (8, 12, 4.4), paint(white, 6, 0.25, sailor))
    for i in range(5): m.cube('body', (-3.8 + i * 1.6, 4 - 2 - (i * 5 % 3), 4.6 + i % 2), (1.2, 3 + (i * 5 % 3), 1.6), paint((74, 18, 24), 8, 0.4))
    def face(d, w, h):
        for x in (4, 19):
            d.ellipse([x, 9, x + 8, 18], fill=(12, 8, 10, 255)); d.ellipse([x + 3, 12, x + 5, 14], fill=(240, 60, 50, 255)); d.line([(x + 4, 18), (x + 3, 26)], fill=(70, 24, 28, 255))
        d.ellipse([10, 20, 21, 30], fill=(24, 6, 10, 255)); [d.line([(x, 21), (x, 23)], fill=(214, 206, 190, 255)) for x in range(12, 21, 2)]
    glow = on('north', lambda d, w, h: [d.ellipse([x + 3, 12, x + 5, 14], fill=(255, 70, 50, 255)) for x in (4, 19)])
    m.cube('head', (-4, 15.5, 2), (8, 8, 8), paint((198, 196, 190), 6, 0.15, on('north', face)), glow)
    H = hair((14, 13, 17)); m.cube('head', (-4.6, 22, 1.3), (9.2, 2.4, 9.4), H); m.cube('head', (-4.6, 10, 8.4), (9.2, 13, 2.2), H); m.cube('head', (-4.9, 11, 2), (1.2, 12, 7), H); m.cube('head', (3.7, 11, 2), (1.2, 12, 7), H); m.cube('head', (-4.2, 17, 1.2), (2, 6, 1), H); m.cube('head', (1.6, 19, 1.2), (2.6, 4, 1), H)
    for s, a, f in ((-1, 'ra', 'rf'), (1, 'la', 'lf')):
        x = lambda lo, w: lo if s > 0 else -lo - w
        m.bone(a, 'body', (s * 5, 15, 6), (-76, 0, s * -12)); m.cube(a, (x(4, 3), 9.5, 4.5), (3, 6.5, 3), paint(white, 6, 0.15)); m.bone(f, a, (s * 5.5, 9.5, 6), (34, 0, 0)); m.cube(f, (x(4.3, 2.4), 2.5, 4.8), (2.4, 7.2, 2.4), paint((198, 196, 190), 6, 0.3)); m.cube(f, (x(4, 3), 1.6, 3.4), (3, 1.4, 4), paint((178, 172, 166), 6, 0.2))
    m.bone('sickle', 'rf', (-5.5, 3, 5)); wood = paint((104, 72, 42), 8); st = paint((160, 166, 174), 8, 0, lambda d, f, w, h: d.line([(0, h - 1), (w, h - 1)], fill=(236, 240, 244, 255)))
    m.cube('sickle', (-6, 2.4, -6), (1, 1.2, 11), wood); m.cube('sickle', (-6, 2.4, -7.2), (1, 6, 1.6), st); m.cube('sickle', (-6, 7.4, -6.4), (1, 1.6, 4.5), st); m.cube('sickle', (-6, 6.6, -2.4), (1, 1.4, 2.6), st)
    m.save()

def hachishaku():
    m = Model('hachishaku'); w_ = (236, 236, 232); sk = (222, 214, 210)
    m.bone('root'); m.bone('skirt', 'root', (0, 24, 0)); m.bone('body', 'root', (0, 24, 0)); m.bone('head', 'body', (0, 37, 0)); m.bone('hat', 'head', (0, 44, 0))
    folds = lambda d, f, w, h: [d.line([(x, 2), (x + 2, h)], fill=(202, 204, 210, 255)) for x in range(3, w, 6)]
    m.cube('skirt', (-4, 17, -2.8), (8, 8, 5.6), paint(w_, 4, 0.08, folds)); m.cube('skirt', (-5, 7, -3.6), (10, 10.5, 7.2), paint(w_, 4, 0.22, folds))
    m.cube('body', (-3.5, 24, -2), (7, 12, 4), paint(w_, 4, 0.08, on('north', lambda d, w, h: d.polygon([(w // 2 - 6, 0), (w // 2 + 6, 0), (w // 2, 9)], fill=sk + (255,))))); m.cube('body', (-1.2, 35.5, -1.2), (2.4, 2.4, 2.4), paint(sk, 4))
    def face(d, w, h):
        d.rectangle([0, 0, w, h * 17 // 32], fill=(30, 26, 34, 255)); [d.ellipse([x, 12, x + 3, 15], fill=(236, 236, 244, 255)) for x in (7, 21)]
        d.arc([7, 12, 24, 27], 15, 165, fill=(120, 18, 30, 255), width=2)
    glow = on('north', lambda d, w, h: [d.ellipse([x, 12, x + 3, 15], fill=(210, 214, 255, 255)) for x in (7, 21)])
    m.cube('head', (-4, 37, -4), (8, 8, 8), paint(sk, 4, 0, on('north', face)), glow)
    H = hair((16, 14, 20)); m.cube('head', (-4.6, 20, 2.4), (9.2, 25, 2.4), H); m.cube('head', (-4.8, 25, -3.4), (1.3, 20, 6), H); m.cube('head', (3.5, 25, -3.4), (1.3, 20, 6), H)
    m.cube('hat', (-9, 43.6, -9), (18, 1, 18), paint((240, 236, 224), 5, 0, lambda d, f, w, h: [d.ellipse([i, i, w - i, h - i], outline=(214, 208, 190, 255)) for i in range(2, 34, 6)] if f in ('up', 'down') else None)); m.cube('hat', (-4.6, 44.4, -4.6), (9.2, 4.2, 9.2), paint((240, 236, 224), 5)); m.cube('hat', (-4.8, 44.5, -4.8), (9.6, 1.3, 9.6), paint((44, 40, 62), 4))
    for s, a, f, l, sh in ((-1, 'ra', 'rf', 'rl', 'rs'), (1, 'la', 'lf', 'll', 'ls')):
        x = lambda lo, w: lo if s > 0 else -lo - w
        m.bone(a, 'body', (s * 4.5, 35, 0)); m.cube(a, (x(3.5, 2.4), 25, -1.2), (2.4, 11, 2.4), paint(sk, 4, 0.05, lambda d, f, w, h: d.rectangle([0, 0, w, h // 4], fill=w_ + (255,)) if f not in ('up', 'down') else None)); m.bone(f, a, (s * 4.7, 25, 0))
        m.cube(f, (x(3.6, 2.2), 14.5, -1.1), (2.2, 10.5, 2.2), paint(sk, 4, 0.1)); [m.cube(f, (x(3.5 + i * 0.85, 0.6), 10.5, -0.6 + (i % 2) * 0.4), (0.6, 4.2, 0.8), paint(sk, 4, 0.25)) for i in range(3)]
        m.bone(l, 'root', (s * 2, 22, 0)); m.cube(l, (x(0.9, 2.2), 11, -1.1), (2.2, 11, 2.2), paint(sk, 4)); m.bone(sh, l, (s * 2, 11, 0)); m.cube(sh, (x(0.9, 2.2), 1, -1.1), (2.2, 10, 2.2), paint(sk, 4, 0.1)); m.cube(sh, (x(0.7, 2.6), 0, -3), (2.6, 1.2, 4.2), paint((228, 224, 214), 4))
    m.save()

def kunekune():
    m = Model('kunekune'); c = (238, 240, 242)
    streak = lambda d, f, w, h: [d.arc([-w, y - 4, w * 2, y + 8], 20, 160, fill=(206, 212, 220, 255)) for y in range(4, h + 6, 9)]
    P = lambda g=0.05: paint(c, 5, g, streak, 0.9)
    m.bone('root'); par = 'root'; y = 0
    for n, w, h in (('t1', 3, 7), ('t2', 3.6, 7), ('b1', 4.4, 6), ('body', 5.4, 7)):
        m.bone(n, par, (0, y, 0)); m.cube(n, (-w / 2, y, -w * 0.3), (w, h + 0.6, w * 0.6), P()); par = n; y += h
    m.bone('head', 'body', (0, y, 0))
    def swirl(d, w, h):
        pts = [(w / 2 + math.cos(a / 5) * a * 0.27, h / 2 + math.sin(a / 5) * a * 0.27) for a in range(0, 46)]; d.line(pts, fill=(60, 64, 78, 255), width=2)
    m.cube('head', (-3.4, y, -2.6), (6.8, 8, 5.2), paint(c, 5, 0.05, on('north', swirl), 0.9), on('north', swirl_glow))
    for s, a, f, h_ in ((-1, 'ra', 'rf', 'rh'), (1, 'la', 'lf', 'lh')):
        x = lambda lo, w: lo if s > 0 else -lo - w
        m.bone(a, 'body', (s * 3, 26, 0)); m.cube(a, (x(2.4, 2), 18, -1), (2, 8.6, 2), P()); m.bone(f, a, (s * 3.4, 18, 0)); m.cube(f, (x(2.5, 1.8), 10, -0.9), (1.8, 8.3, 1.8), P(0.1)); m.bone(h_, f, (s * 3.4, 10, 0)); m.cube(h_, (x(2.7, 1.4), 2.5, -0.7), (1.4, 7.8, 1.4), P(0.2))
    m.save()
def swirl_glow(d, w, h): d.ellipse([w // 2 - 2, h // 2 - 2, w // 2 + 2, h // 2 + 2], fill=(150, 170, 210, 255))

def lantern():
    """ベリティ未導入時の独自デザイン: 提灯おばけ型のおたすけ役"""
    m = Model('lantern'); m.bone('root'); m.bone('body', 'root', (0, 13, 0)); m.bone('jaw', 'body', (0, 10.5, 3)); m.bone('tongue', 'jaw', (0, 9.6, -4))
    paper = (232, 214, 180)
    def ribs(d, f, w, h):
        if f in ('up', 'down'): return
        for y in range(3, h, 5): d.line([(0, y), (w, y)], fill=(176, 142, 104, 255))
        if f == 'north':
            d.ellipse([w // 2 - 9, 3, w // 2 + 9, 18], fill=(252, 250, 240, 255), outline=(60, 30, 24, 255)); d.ellipse([w // 2 - 4, 6, w // 2 + 4, 15], fill=(40, 110, 96, 255)); d.ellipse([w // 2 - 2, 8, w // 2 + 2, 13], fill=(10, 20, 20, 255))
        else: d.ellipse([w // 2 - 7, 5, w // 2 + 7, 19], outline=(30, 26, 26, 255), width=2); d.ellipse([w // 2 - 2, 10, w // 2 + 2, 14], fill=(150, 40, 36, 255))
    def gl(d, f, w, h):
        if f == 'north': d.ellipse([w // 2 - 4, 6, w // 2 + 4, 15], outline=(70, 200, 170, 255))
        elif f not in ('up', 'down'): d.rectangle([2, 2, w - 3, h - 3], fill=(70, 46, 20, 255))
    m.cube('body', (-4.5, 11, -4.5), (9, 6, 9), paint(paper, 6, 0, ribs), gl); m.cube('body', (-3.2, 17, -3.2), (6.4, 1.4, 6.4), paint((36, 30, 30), 5)); m.cube('body', (-0.4, 18.4, -0.4), (0.8, 3, 0.8), paint((150, 40, 36), 5))
    red = paint((120, 26, 30), 6); m.cube('body', (-3.8, 10.4, -3.8), (7.6, 0.8, 7.6), red)
    m.cube('jaw', (-4.5, 7.6, -4.5), (9, 3, 9), paint(paper, 6, 0.1, lambda d, f, w, h: d.line([(0, h // 2), (w, h // 2)], fill=(176, 142, 104, 255)) if f not in ('up', 'down') else d.rectangle([2, 2, w - 3, h - 3], fill=(120, 26, 30, 255)))); m.cube('jaw', (-3.2, 6.4, -3.2), (6.4, 1.4, 6.4), paint((36, 30, 30), 5))
    m.cube('tongue', (-1.5, 9.6, -7.5), (3, 0.8, 5), paint((206, 74, 84), 6)); m.cube('tongue', (-1.5, 5.4, -8), (3, 5, 0.8), paint((206, 74, 84), 6, 0.1))
    m.save()

def lantern_shadow():
    """怒り形態の独自デザイン。骨名はVerity JEの怪物形態と共通(攻撃モーションを共有するため)"""
    m = Model('lantern_shadow'); ink = (26, 22, 28)
    def crack(d, f, w, h, col=(226, 106, 34, 255)):
        x = w // 2; y = 0
        while y < h: nx = max(0, min(w - 1, x + (y * 7 % 5 - 2) * 2)); d.line([(x, y), (nx, y + 6)], fill=col); x, y = nx, y + 6
    C = paint(ink, 6, 0.1, crack); G = lambda d, f, w, h: crack(d, f, w, h, (190, 80, 20, 255))
    for n, p, v in (('Body', None, (0, 0, 0)), ('torso', 'Body', (0, 27, -1)), ('neck', 'torso', (-0.4, 41, -1)), ('Head', 'neck', (-0.5, 43.7, -1)), ('RightArm', 'torso', (-3, 39, 0)), ('RightlArm', 'RightArm', (-6.4, 23, -1)), ('Rhand', 'RightlArm', (-7, 11, -2.6)), ('LeftArm', 'torso', (3, 39, 0)), ('LowerlArm', 'LeftArm', (6, 24, -1)), ('Lhand', 'LowerlArm', (8, 12, -2)), ('LeftLeg', 'Body', (2, 27, -2)), ('LeftLower', 'LeftLeg', (3, 14, -3)), ('Lfoot', 'LeftLower', (4.2, 3, -2.7)), ('RightLeg', 'Body', (-2, 27, -1)), ('RightLower', 'RightLeg', (-1.8, 14, -1)), ('foot', 'RightLower', (-1, 3, 0))): m.bone(n, p, v)
    m.cube('torso', (-2.5, 27, -2.5), (5, 5, 3.4), C, G); m.cube('torso', (-3.8, 32, -3), (7.6, 9, 4.4), C, G); m.cube('neck', (-1.2, 40.5, -2), (1.8, 4, 1.8), C)
    paper = (120, 104, 84)
    def face(d, f, w, h):
        if f in ('up', 'down'): return
        for y in range(3, h, 5): d.line([(0, y), (w, y)], fill=(78, 62, 48, 255))
        if f == 'north': [d.polygon([(x, 10), (x + 9, 7 if x > 9 else 13), (x + 5, 16)], fill=(12, 8, 8, 255)) for x in (5, 21)]; d.polygon([(3, h - 12)] + [(3 + i * 3, h - (6 if i % 2 else 14)) for i in range(1, 10)] + [(w - 4, h - 12), (w - 6, h - 1), (6, h - 1)], fill=(250, 140, 40, 255))
    def fg(d, f, w, h):
        if f == 'north': [d.ellipse([x + 3, 10, x + 6, 13], fill=(255, 190, 90, 255)) for x in (5, 21)]; d.polygon([(3, h - 12)] + [(3 + i * 3, h - (6 if i % 2 else 14)) for i in range(1, 10)] + [(w - 4, h - 12), (w - 6, h - 1), (6, h - 1)], fill=(255, 130, 30, 255))
    m.cube('Head', (-5, 43.7, -5.5), (9, 10, 9), paint(paper, 8, 0.1, face), fg); m.cube('Head', (-3.6, 53.5, -4.2), (6.2, 1.6, 6.2), paint((20, 16, 16), 4)); m.cube('Head', (-4, 42.4, -4.5), (7, 1.6, 7), paint((20, 16, 16), 4))
    for s, a, f, h_, l, sh, ft, ex in ((-1, 'RightArm', 'RightlArm', 'Rhand', 'RightLeg', 'RightLower', 'foot', (4.2, 5.8, 6.2, 1, 1, 0.4)), (1, 'LeftArm', 'LowerlArm', 'Lhand', 'LeftLeg', 'LeftLower', 'Lfoot', (4, 5.4, 6.8, 1.6, 2.2, 3))):
        x = lambda c, w: s * c - w / 2
        m.cube(a, (x(ex[0], 2), 23, -1.6), (2, 17, 2), C, G); m.cube(f, (x(ex[1], 1.8), 11, -2.2), (1.8, 13, 1.8), C, G); [m.cube(h_, (x(ex[2] + (i - 1) * 1.1, 0.7), 4, -3), (0.7, 8, 0.9), C) for i in range(3)]
        m.cube(l, (x(ex[3] + 1, 2.4), 13.5, -2.6), (2.4, 14, 2.4), C, G); m.cube(sh, (x(ex[4] + 1, 2), 2.5, -2.8), (2, 12, 2), C, G); m.cube(ft, (x(ex[5] + 1.4, 2.6), 0, -5.5), (2.6, 2, 5), C)
    m.save()

def rift_stalker():
    """The Parallel Stalker Remake 未導入時の独自デザイン。骨名は同MODの stalker_run と共通。原寸が大きいので描画側で0.5倍"""
    m = Model('rift_stalker', 2); ch = (34, 36, 48); cy = (58, 214, 224); mg = (226, 52, 150)
    P = {'body': (1.2, 51, 0), 'head': (1.2, 81, 0), 'arm_l': (7.2, 75, 0), 'forearm_l': (9, 55.2, 0), 'hand_l': (12, 31.2, 0), 'arm_r': (-4.8, 75, 0), 'forearm_r': (-6, 54, 0), 'hand_r': (-9, 31.8, 0), 'leg_l': (5.4, 51, 0), 'shin_l': (7.2, 30, 0), 'leg_r': (-1.8, 51, 0), 'shin_r': (-4.8, 30, 0)}
    par = {'body': 'root', 'head': 'body', 'arm_l': 'body', 'forearm_l': 'arm_l', 'hand_l': 'forearm_l', 'arm_r': 'body', 'forearm_r': 'arm_r', 'hand_r': 'forearm_r', 'leg_l': 'root', 'shin_l': 'leg_l', 'leg_r': 'root', 'shin_r': 'leg_r'}
    m.bone('twx_raiz'); m.bone('root', 'twx_raiz'); [m.bone(n, par[n], P[n]) for n in P]
    def glitch(seed):
        r = random.Random(seed); bands = [(r.random(), r.randint(1, 3), r.choice((cy, mg)), r.random() * .6) for _ in range(5)]
        def art(d, f, w, h, only=False):
            for y, t, c, x in bands: d.rectangle([int(x * w), int(y * h), w if x > .3 else int(w * .6), int(y * h) + t], fill=tuple(v * (0.55 if only else 1) // 1 and int(v * (0.55 if only else 1)) for v in c) + (255,))
        return art
    def part(b, o, s, seed):
        g = glitch(seed); m.cube(b, o, s, paint(ch, 6, 0.12, g, faces={'east': tuple(int(c * .45) for c in cy), 'west': tuple(int(c * .45) for c in mg)}), lambda d, f, w, h: g(d, f, w, h, True))
    part('body', (-6, 62, -4), (15, 18, 8), 1); part('body', (-3, 50, -3), (9, 13, 6), 2)
    def rift(d, w, h, c=(8, 8, 14, 255)):
        d.polygon([(w // 2, 2), (w // 2 + 5, h // 3), (w // 2 + 2, h // 2), (w // 2 + 6, h * 3 // 4), (w // 2, h - 3), (w // 2 - 5, h * 2 // 3), (w // 2 - 2, h // 2), (w // 2 - 5, h // 4)], fill=c)
    def rg(d, w, h): rift(d, w, h, (120, 40, 190, 255)); d.line([(w // 2, 5), (w // 2, h - 6)], fill=(230, 210, 255, 255), width=2)
    m.cube('head', (-6.4, 81, -6), (5, 17, 12), paint(ch, 6, 0, None, faces={'west': cy, 'north': (44, 62, 78)}), None)
    m.cube('head', (3.8, 79.5, -6), (5, 17, 12), paint(ch, 6, 0, None, faces={'east': mg, 'north': (74, 42, 70)}), None); m.cube('head', (-3, 80.5, -5.4), (8.4, 16, 10), paint((14, 12, 22), 3, 0, on('north', rift)), on('north', rg))
    for s, a, f, h_, l, sh in ((1, 'arm_l', 'forearm_l', 'hand_l', 'leg_l', 'shin_l'), (-1, 'arm_r', 'forearm_r', 'hand_r', 'leg_r', 'shin_r')):
        q = lambda n, w: P[n][0] - w / 2
        part(a, (q(a, 5) + s, 54, -2.5), (5, 23, 5), s + 5); part(f, (q(f, 4) + s, 31, -2), (4, 24, 4), s + 8); [part(h_, (q(h_, 1.4) + (i - 1) * 2.4, 14 + abs(i - 1) * 3, -1), (1.4, 18 - abs(i - 1) * 3, 1.6), i) for i in range(3)]
        part(l, (q(l, 6), 29, -3), (6, 23, 6), s + 12); part(sh, (q(sh, 5), 0, -2.5), (5, 30, 5), s + 15); part(sh, (q(sh, 6), 0, -9), (6, 3, 12), s + 18)
    m.save()

# ---- 独自デザインの5体。元になった怪物からは役割だけを受け継ぎ、形・色・名前は別物にしている ----
def lines(c, step, horiz=False): return lambda d, f, w, h: [d.line([(0, y), (w, y)] if horiz else [(y, 0), (y, h)], fill=c + (255,)) for y in range(step // 2, h if horiz else w, step)]
def knell():
    """弔鐘: 青銅の鐘を頭にした、竹馬のような足の獣。顔は鐘の内側にある"""
    m = Model('knell', 2); br = (122, 88, 44); vg = (84, 156, 138); iron = (46, 44, 48); gl = (255, 196, 92, 255)
    def patina(seed, k=.5):
        r = random.Random(seed); sp = [(r.random(), r.random(), r.randint(1, 4)) for _ in range(int(60 * k))]
        def art(d, f, w, h):
            for x, y, q in sp:
                if y > .35: d.rectangle([int(x * w), int(y * h), int(x * w) + q // 2, int(y * h) + q], fill=tuple(int(c * (.8 + .3 * x)) for c in vg) + (255,))
        return art
    B = lambda i, k=.5: paint(br, 9, .12, patina(i, k)); I = paint(iron, 7, .1)
    m.bone('root'); m.bone('body', 'root', (0, 30, 2)); m.bone('neck', 'body', (0, 34, -7)); m.bone('head', 'neck', (0, 52, -12)); m.bone('jaw', 'head', (0, 50, -12)); m.bone('tongue', 'head', (0, 47, -12)); m.bone('tail', 'body', (0, 34, 12))
    m.cube('body', (-4.5, 28, -8), (9, 8, 20), paint((70, 58, 46), 9, .2, lines((44, 36, 30), 5)))          # 肋の浮いた胴
    for z in (-6, -1, 4, 9): m.cube('body', (-5.2, 27.4, z), (10.4, 9.2, 1.4), B(z, .3))                    # 胴を締める箍
    for i in range(5): m.cube('neck', (-1.6 - (i % 2) * .5, 34 + i * 3.2, -9 - i * .9), (3.2 + (i % 2), 3.4, 3.2 - (i % 2)), I)   # 鎖の首
    m.cube('head', (-1.5, 57, -13.5), (3, 3, 3), I); m.cube('head', (-3.5, 54.5, -15.5), (7, 3, 7), B(1)); m.cube('head', (-5, 48.5, -17), (10, 6.5, 10), B(2, 1), None); m.cube('head', (-6.2, 45.5, -18.2), (12.4, 3.2, 12.4), B(3, 1))
    for s in (-1, 1):                                                                                      # 曲がった鉄の枝角
        for (x, y, z), (w, h, d), a in (((3, 56, -12.7), (1.2, 9, 1.2), 34), ((7.4, 62.6, -12.7), (1, 8, 1), 8), ((5.6, 59.4, -13), (.9, 6, .9), 66)): m.cube('head', (x if s > 0 else -x - w, y, z), (w, h, d), I, None, (0, 0, a * s), (s * x, y, z))
    def maw(d, w, h):                                                                                      # 鐘の内側: 円く並ぶ歯と目
        d.rectangle([2, 2, w - 3, h - 3], fill=(10, 8, 10, 255))
        for i in range(18): a = i * math.pi / 9; x, y = w / 2 + math.cos(a) * w * .36, h / 2 + math.sin(a) * h * .36; d.polygon([(x - 1, y - 1), (x + 1, y + 1), (w / 2 + math.cos(a) * w * .22, h / 2 + math.sin(a) * h * .22)], fill=(222, 206, 168, 255))
    eyes = lambda d, w, h: [d.ellipse([w / 2 + x - 1.5, h * .3 - 1.5, w / 2 + x + 1.5, h * .3 + 1.5], fill=gl) for x in (-4, 0, 4)]
    m.cube('jaw', (-6, 45.2, -18), (12, .4, 12), paint(br, 6, 0, on('down', lambda d, w, h: [maw(d, w, h), eyes(d, w, h)])), on('down', eyes))
    slit = on('north', lambda d, w, h: [d.rectangle([w // 2 + x - 1, 4, w // 2 + x, 9], fill=gl) for x in (-4, 5)])   # 鐘の胴の細い覗き穴
    m.cube('head', (-5, 48.5, -17.15), (10, 6.5, .3), lambda f, w, h, r: Image.new('RGBA', (w, h)), slit)
    m.cube('tongue', (-.5, 40.5, -12.5), (1, 7, 1), I); m.cube('tongue', (-1.5, 38, -13.5), (3, 3, 3), B(5, .2))
    m.cube('tail', (-.6, 24, 12), (1.2, 11, 1.2), I); m.cube('tail', (-1.6, 21.5, 11), (3.2, 3, 3.2), B(6, .4))
    wood = paint((84, 66, 50), 9, .15, lines((56, 42, 32), 4))
    for n, f, s, z in (('ra', 'rf', -1, -5), ('la', 'lf', 1, -5), ('rl', 'rs', -1, 9), ('ll', 'ls', 1, 9)):
        m.bone(n, 'body' if n[1] == 'a' else 'root', (s * 4, 30, z)); m.cube(n, (s * 4 - 1.2, 16, z - 1.2), (2.4, 15, 2.4), wood); m.cube(n, (s * 4 - 1.6, 15.2, z - 1.6), (3.2, 2, 3.2), B(z))
        m.bone(f, n, (s * 4, 16, z)); m.cube(f, (s * 4 - .8, 0, z - .8), (1.6, 16, 1.6), I)
    m.save()

def showman():
    """幕間の主人: 頭が人形劇の舞台になっている興行師。幕の奥の人形が本体"""
    m = Model('showman', 2); plum = (74, 28, 82); gold = (214, 170, 66); dark = (28, 16, 34); wh = (232, 228, 220); gl = (255, 226, 130, 255)
    velvet = paint(plum, 7, .2, lines((50, 16, 58), 6)); G = paint(gold, 10, .15); D = paint(dark, 5, .1); W = paint(wh, 5, .1)
    m.bone('root'); m.bone('body', 'root', (0, 17, 0)); m.bone('head', 'body', (0, 31, 0)); m.bone('skirt', 'body', (0, 18, 1))
    def vest(d, w, h): d.polygon([(w // 2 - 4, 0), (w // 2 + 4, 0), (w // 2 + 1, h - 2), (w // 2 - 1, h - 2)], fill=wh + (255,)); [d.rectangle([w // 2 - 1, y, w // 2, y + 1], fill=gold + (255,)) for y in range(4, h - 2, 6)]; d.line([(w // 2 - 6, 0), (w // 2 - 2, h)], fill=gold + (255,)); d.line([(w // 2 + 5, 0), (w // 2 + 1, h)], fill=gold + (255,))
    m.cube('body', (-4.5, 17, -2.5), (9, 14, 5), paint(plum, 7, .15, on('north', vest))); m.cube('body', (-6.5, 28.5, -2.8), (13, 2.6, 5.6), G)
    m.cube('skirt', (-4.8, 5, 1.4), (4.4, 13.5, 1.4), velvet); m.cube('skirt', (.4, 5, 1.4), (4.4, 13.5, 1.4), velvet)
    # 舞台(頭)。箱の前面は開いていて、奥の黒い壁の前に人形が立つ
    m.cube('head', (-9, 31, 2), (18, 16, 1.6), D); m.cube('head', (-9, 31, -6), (18, 2, 8), G); m.cube('head', (-9, 45, -6), (18, 2, 8), velvet); [m.cube('head', (x, 33, -6), (1.8, 12, 8), G) for x in (-9, 7.2)]
    m.cube('head', (-10, 47, -7), (20, 1.6, 10), G); m.cube('head', (-7, 48.6, -6), (14, 2, 8), velvet); m.cube('head', (-3.5, 50.6, -5.4), (7, 1.8, 6), G)
    lamps = on('north', lambda d, w, h: [d.ellipse([x, h // 2 - 1, x + 2, h // 2 + 1], fill=gl) for x in range(3, w - 3, 7)]); m.cube('head', (-9, 30.6, -7), (18, 1.4, 1), G, lamps)
    m.bone('cur_r', 'head', (-7.6, 45, -5)); m.bone('cur_l', 'head', (7.6, 45, -5))
    for n, x in (('cur_r', -7.6), ('cur_l', 0)): m.cube(n, (x, 33, -5.4), (7.6, 12, 1), paint((112, 34, 74), 8, .25, lines((74, 18, 48), 4)))
    # 幕の奥の人形
    m.bone('puppet', 'head', (0, 38, -1)); m.bone('jaw', 'puppet', (0, 36.4, 1)); wood = (196, 160, 116)
    def pf(d, w, h): [d.ellipse([x, 4, x + 4, 8], fill=(12, 8, 10, 255)) for x in (2, w - 7)]; d.polygon([(w // 2, 7), (w // 2 - 1, 11), (w // 2 + 1, 11)], fill=(150, 60, 50, 255)); [d.line([(x, h - 1), (x, h - 3)], fill=(240, 232, 214, 255)) for x in range(2, w - 1, 2)]
    m.cube('puppet', (-4, 37, -3), (8, 7, 6), paint(wood, 9, .1, on('north', pf)), on('north', lambda d, w, h: [d.point([(x, 6), (x + 1, 6), (x, 5), (x + 1, 5)], fill=gl) for x in (4, w - 6)])); m.cube('puppet', (-3.4, 34.6, 0), (6.8, 2.6, 2.6), paint((30, 6, 10), 4))
    m.cube('jaw', (-3.6, 34, -2.8), (7.2, 2.6, 5), paint(wood, 9, .15, on('north', lambda d, w, h: [d.line([(x, 0), (x, 2)], fill=(240, 232, 214, 255)) for x in range(1, w, 2)])))
    for s, a, f, l, sh in ((-1, 'ra', 'rf', 'rl', 'rs'), (1, 'la', 'lf', 'll', 'ls')):
        x = lambda lo, w: lo if s > 0 else -lo - w
        m.bone(a, 'body', (s * 6, 29.5, 0)); m.cube(a, (x(4.6, 3), 21.5, -1.5), (3, 9, 3), velvet); m.bone(f, a, (s * 6.1, 21.5, 0)); m.cube(f, (x(4.9, 2.6), 14.4, -1.3), (2.6, 7.4, 2.6), velvet); m.cube(f, (x(4.5, 3.4), 14, -1.7), (3.4, 1.6, 3.4), G)
        m.bone(f[0] + 'h', f, (s * 6.1, 14, 0)); m.cube(f[0] + 'h', (x(4.7, 3), 11, -1.5), (3, 3.2, 3), W); [m.cube(f[0] + 'h', (x(4.7 + i * 1.05, .8), 7.4, -.6), (.8, 4, .9), W) for i in range(3)]
        m.bone(l, 'root', (s * 2.4, 17, 0)); m.cube(l, (x(1, 3), 8.5, -1.5), (3, 9, 3), paint(dark, 5, .1, lines((92, 70, 40), 5))); m.bone(sh, l, (s * 2.4, 8.5, 0)); m.cube(sh, (x(1.2, 2.6), 1.5, -1.3), (2.6, 7.2, 2.6), paint(dark, 5, .1, lines((92, 70, 40), 5))); m.cube(sh, (x(.9, 3.2), 0, -4), (3.2, 1.8, 5.6), D)
    m.bone('cane', 'rh', (-6.1, 9.6, 0)); m.cube('cane', (-6.6, 9.1, -12), (1, 1, 18), paint((20, 14, 20), 4)); m.cube('cane', (-7.1, 8.6, -14), (2, 2, 2.4), G); m.save()

def borrowed_voice():
    """借り声: 顔の無い粘土の体に、いくつもの口。喉の奥だけが橙に光る"""
    m = Model('borrowed_voice', 2); clay = (142, 140, 136); wet = (104, 100, 96); gl = (255, 138, 44, 255)
    def drip(seed):
        r = random.Random(seed); q = [(r.random(), r.random(), r.random()) for _ in range(9)]
        return lambda d, f, w, h: [d.line([(int(a * w), int(b * h * .5)), (int(a * w), int((b * .5 + c * .5) * h))], fill=wet + (255,)) for a, b, c in q]
    C = lambda i: paint(clay, 8, .16, drip(i)); lip = paint((118, 78, 70), 7, .1)
    def teeth(d, w, h, n=5):
        d.rectangle([0, 0, w, h], fill=(26, 8, 8, 255)); k = max(2, w // n)
        for x in range(0, w, k): d.polygon([(x, 0), (x + k - 1, 0), (x + k // 2, max(2, h // 3))], fill=(236, 224, 202, 255)); d.polygon([(x, h - 1), (x + k - 1, h - 1), (x + k // 2, h - max(2, h // 3))], fill=(224, 210, 186, 255))
    throat = on('north', lambda d, w, h: d.ellipse([w * .3, h * .36, w * .7, h * .64], fill=gl)); T = paint((26, 8, 8), 3, 0, on('north', teeth), 1)
    m.bone('root'); m.bone('body', 'root', (0, 15, 0)); m.bone('neck', 'body', (0, 28, -1)); m.bone('head', 'neck', (0, 32, -2))
    m.cube('body', (-5, 15, -3), (10, 7, 6), C(1)); m.cube('body', (-6.5, 21, -4), (13, 8.5, 8), C(2)); m.cube('body', (-7.6, 26, -2.6), (3, 4, 5), C(3)); m.cube('body', (5, 25, -2.6), (3, 4.4, 5), C(4))
    m.cube('neck', (-2, 27.5, -4), (4, 6, 4), C(5)); m.cube('head', (-3.6, 32, -6), (7.2, 8.4, 7), C(6)); m.cube('head', (-2.6, 39.4, -5), (5, 1.6, 5), C(7)); m.cube('head', (2.6, 34, -4), (1.8, 3, 3), C(8))
    # 口: 普段は細い裂け目。骨を縦に伸ばすと開く
    for n, par, o, s in (('m_chest', 'body', (-5, 22.4, -4.5), (10, 5, .6)), ('m_belly', 'body', (-3, 16.4, -3.5), (6, 3, .6)), ('m_head', 'head', (-2.8, 33.4, -6.5), (5.6, 4, .6))):
        c = (o[0] + s[0] / 2, o[1] + s[1] / 2, o[2]); m.bone(n, par, c); m.cube(n, o, s, T, throat); m.cube(n, (o[0] - .5, o[1] + s[1] - .3, o[2] - .4), (s[0] + 1, .9, 1), lip); m.cube(n, (o[0] - .5, o[1] - .6, o[2] - .4), (s[0] + 1, .9, 1), lip)
    m.bone('tongue', 'm_chest', (0, 24.6, -4.4)); m.cube('tongue', (-1.1, 24, -5.4), (2.2, 1.2, 1.2), paint((190, 74, 60), 7))
    for s, a, f, l, sh in ((-1, 'ra', 'rf', 'rl', 'rs'), (1, 'la', 'lf', 'll', 'ls')):
        x = lambda lo, w: lo if s > 0 else -lo - w; h = f[0] + 'h'
        m.bone(a, 'body', (s * 7.4, 28, 0)); m.cube(a, (x(5.8, 3.4), 18, -1.7), (3.4, 11, 3.4), C(9 + s)); m.bone(f, a, (s * 7.5, 18, 0)); m.cube(f, (x(5.5, 4), 7, -2), (4, 11.4, 4), C(12 + s)); m.bone(h, f, (s * 7.5, 7, 0)); m.cube(h, (x(5, 5), 3, -2.4), (5, 4.4, 4.8), C(15 + s), None)
        [m.cube(h, (x(5 + i * 1.8, 1.2), .2, -1.6 + (i % 2)), (1.2, 3.2, 1.4), C(18 + i)) for i in range(3)]; pn = 'm_' + h; m.bone(pn, h, (s * 7.5, 5, -2.5)); m.cube(pn, (x(5.8, 3.4), 4, -2.9), (3.4, 2.2, .5), T, throat)
        m.bone(l, 'root', (s * 2.8, 15, 0)); m.cube(l, (x(.8, 4), 7, -2), (4, 8.6, 4), C(21 + s)); m.bone(sh, l, (s * 2.8, 7.4, 0)); m.cube(sh, (x(.5, 4.6), 0, -2.6), (4.6, 7.6, 5), C(24 + s))
    m.save()

def abaddon():
    """奈落の王アバドン: 黙示録第9章の蝗の王(金の冠・鉄の胸当て・翼・さそりの尾)を独自に造形"""
    m = Model('abaddon', 2); iron = (56, 58, 66); shell = (38, 40, 34); gold = (222, 176, 60); gr = (168, 216, 58, 255); bone = (206, 196, 168)
    I = paint(iron, 8, .15, lines((34, 36, 42), 7, True)); C = paint(shell, 7, .15, lines((58, 64, 42), 6, True)); G = paint(gold, 12, .15); K = paint(bone, 8, .1)
    m.bone('root'); m.bone('body', 'root', (0, 23, 0)); m.bone('neck', 'body', (0, 39, -2)); m.bone('head', 'neck', (0, 41, -3)); m.bone('jaw', 'head', (0, 42, -7))
    seam = on('north', lambda d, w, h: [d.line([(w // 2, 2), (w // 2, h - 3)], fill=gr), d.line([(5, h // 3), (w // 2 - 3, h // 2)], fill=gr), d.line([(w - 6, h // 3), (w // 2 + 3, h // 2)], fill=gr)])
    m.cube('body', (-4, 23, -3), (8, 6, 6), C); m.cube('body', (-7, 28.5, -4.5), (14, 11, 9), I, seam); m.cube('body', (-5, 30, -5.4), (4.4, 7, 1.2), I); m.cube('body', (.6, 30, -5.4), (4.4, 7, 1.2), I)
    for s in (-1, 1): m.cube('body', (7 * s - (4 if s < 0 else 0) - (.0 if s < 0 else 1), 36, -4), (5, 4.4, 8), I); m.cube('body', (s * 9.5 - .6, 40, -.6), (1.2, 4, 1.2), G)
    m.cube('neck', (-2, 38.5, -4), (4, 4, 4), C)
    # 蝗の面長な頭、横に張った複眼、金の冠
    eye = lambda s: (lambda d, f, w, h: d.ellipse([1, 1, w - 2, h - 2], fill=gr) if f in ('north', 'west' if s < 0 else 'east') else None)
    m.cube('head', (-3.4, 41, -8), (6.8, 9, 7), C); [m.cube('head', (3 if s > 0 else -5, 45, -7.4), (2, 4, 4), paint((60, 78, 20), 6), eye(s)) for s in (-1, 1)]
    m.cube('head', (-4.2, 49.4, -8.4), (8.4, 2, 7.8), G); [m.cube('head', (x, 51.2, z), (1, h, 1), G) for x, z, h in ((-4.2, -8.4, 3), (-1.9, -8.4, 4), (.9, -8.4, 4), (3.2, -8.4, 3), (-4.2, -1.8, 2.6), (3.2, -1.8, 2.6))]
    for s in (-1, 1): m.bone('mr' if s < 0 else 'ml', 'jaw', (s * 2.4, 42, -8)); m.cube('mr' if s < 0 else 'ml', (s * 2.4 - .7, 38, -9), (1.4, 4.6, 1.6), K); m.cube('head', (s * 1.6 - .3, 50, -9), (.6, .6, 9), C, None, (48, 0, 0), (s * 1.6, 50, -8))
    m.cube('jaw', (-2, 39.6, -7.4), (4, 2.4, 4), paint((70, 26, 24), 6, 0, on('north', lambda d, w, h: [d.line([(x, 0), (x, 2)], fill=bone + (255,)) for x in range(0, w, 2)])))
    # 翼: 骨組みと半透明の膜。前後2対
    vein = lambda d, f, w, h: [d.line([(0, 0), (w, y)], fill=(86, 96, 60, 220)) for y in range(4, h, 7)]
    for s in (-1, 1):
        for n, z, L, y in (('wr' if s < 0 else 'wl', 4.6, 22, 38), ('vr' if s < 0 else 'vl', 5.4, 16, 32)):
            m.bone(n, 'body', (s * 3, y, z)); x = 3 if s > 0 else -3 - L; m.cube(n, (x, y - .6, z), (L, 1.2, 1), C); m.cube(n, (x, y - 11, z + .4), (L, 11, .1), paint((112, 118, 84, 215), 7, .25, vein, 1))
    # さそりの尾
    par = 'body'
    for i, (y, z, w) in enumerate(((25, 3, 4), (25, 10, 3.6), (25, 17, 3.2), (25, 24, 2.8))): b = f't{i + 1}'; m.bone(b, par, (0, y, z)); m.cube(b, (-w / 2, y - w / 2, z), (w, w, 7.2), C); m.cube(b, (-w / 2 - .4, y - w / 2 - .4, z + 2.4), (w + .8, w + .8, 1.4), I); par = b
    m.bone('sting', 't4', (0, 25, 31)); m.cube('sting', (-2, 23, 31), (4, 4, 4), I); m.cube('sting', (-.7, 24.3, 34.6), (1.4, 1.4, 6), K, lambda d, f, w, h: d.rectangle([0, 0, w, h], fill=(120, 160, 40, 160)))
    for s, a, f, l, sh in ((-1, 'ra', 'rf', 'rl', 'rs'), (1, 'la', 'lf', 'll', 'ls')):
        x = lambda lo, w: lo if s > 0 else -lo - w; h = f[0] + 'h'
        m.bone(a, 'body', (s * 9, 37.5, 0)); m.cube(a, (x(7.4, 3.2), 27, -1.6), (3.2, 11, 3.2), C); m.bone(f, a, (s * 9, 27, 0)); m.cube(f, (x(7, 4), 16.5, -2), (4, 11, 4), I); m.bone(h, f, (s * 9, 16.5, 0)); [m.cube(h, (x(7 + i * 1.6, .9), 11.5, -1.4 + (i % 2)), (.9, 5.4, 1), K) for i in range(3)]
        m.bone(l, 'root', (s * 3.4, 23, 0)); m.cube(l, (x(1.4, 4), 12, -2), (4, 12, 4), C, None); m.bone(sh, l, (s * 3.4, 12, 0)); m.cube(sh, (x(1.9, 3), 1.6, -1.2), (3, 10.8, 3), I); m.cube(sh, (x(1.2, 4.4), 0, -4.6), (4.4, 1.8, 7), K)
    m.save()

def doorwalker():
    """歩く扉: 歪んだ扉枠が椅子の脚で歩く。扉の奥の暗がりに、鍵穴の目をした頭と無数の手がいる"""
    m = Model('doorwalker', 2); oak = (94, 42, 28); fr = (62, 30, 22); br = (204, 158, 62); blk = (9, 8, 12); gl = (255, 206, 110, 255)
    grain = lambda d, f, w, h: [d.line([(x, 0), (x + (x % 5) - 2, h)], fill=(66, 26, 18, 255)) for x in range(3, w, 5)]
    F = paint(fr, 8, .12, grain); B = paint(br, 12, .15); K = paint(blk, 2, 0, None, 1)
    m.bone('root'); m.bone('body', 'root', (0, 11, 0))
    m.cube('body', (-9, 11, -3), (2.6, 32, 6), F); m.cube('body', (6.4, 11, -3), (2.6, 32, 6), F); m.cube('body', (-10, 42.4, -3.6), (20, 3, 7.2), F); m.cube('body', (-9.6, 9.6, -3.4), (19.2, 2, 6.8), F); m.cube('body', (-4, 45.2, -2.4), (8, 1.8, 4.8), F)
    m.cube('body', (-6.6, 11, 2.2), (13.2, 32, .8), paint(blk, 2, 0, on('north', lambda d, w, h: [d.ellipse([x, y, x + 1, y + 1], fill=(90, 70, 40, 255)) for x, y in ((3, 8), (6, 9), (18, 20), (21, 19), (5, 40), (8, 41), (17, 50))]), 1), on('north', lambda d, w, h: [d.point([(x, y), (x + 1, y)], fill=gl) for x, y in ((3, 8), (6, 9), (18, 20), (21, 19), (5, 40), (8, 41), (17, 50))]))
    # 扉。右端(-X)の蝶番で開く
    def panel(d, w, h):
        for y0, y1 in ((3, h * 5 // 16), (h * 6 // 16, h * 10 // 16), (h * 11 // 16, h - 4)):
            for x0, x1 in ((3, w // 2 - 2), (w // 2 + 1, w - 4)): d.rectangle([x0, y0, x1, y1], outline=(58, 22, 14, 255)); d.line([(x0 + 1, y1 - 1), (x1 - 1, y1 - 1)], fill=(128, 66, 46, 255))
    m.bone('door', 'body', (-6.4, 27, -2.4)); m.cube('door', (-6.4, 11.6, -3), (12.8, 30.8, 1.2), paint(oak, 8, .1, lambda d, f, w, h: (grain(d, f, w, h), panel(d, w, h)) if f in ('north', 'south') else None))
    m.cube('door', (4, 25, -4.2), (1.6, 1.6, 1.4), B); m.cube('door', (-1.6, 33, -3.6), (3.2, 2.4, .8), B); m.bone('ring', 'door', (0, 33.6, -3.8)); m.cube('ring', (-1.8, 29.6, -4.2), (.7, 4, .7), B); m.cube('ring', (1.1, 29.6, -4.2), (.7, 4, .7), B); m.cube('ring', (-1.8, 29, -4.3), (3.6, .9, .9), B)
    # 中の住人: 普段は扉の奥に引っ込んでいる
    m.bone('head', 'body', (0, 34, 1)); m.cube('head', (-1.2, 26, .2), (2.4, 5, 1.6), K)
    key = lambda d, w, h: [d.ellipse([w // 2 - 3, 4, w // 2 + 2, 9], fill=gl), d.polygon([(w // 2 - 1, 8), (w // 2, 8), (w // 2 + 2, 14), (w // 2 - 3, 14)], fill=gl)]
    m.cube('head', (-3.6, 30.4, -1.2), (7.2, 8, 3), paint((20, 18, 26), 4, .1, on('north', key)), on('north', key)); m.bone('jaw', 'head', (0, 30.6, 1)); m.cube('jaw', (-3.2, 28, -1), (6.4, 2.6, 2.6), paint((20, 18, 26), 4, 0, on('north', lambda d, w, h: [d.line([(x, 0), (x, 2)], fill=(214, 200, 170, 255)) for x in range(1, w, 2)])))
    skin = paint((34, 30, 40), 6, .1)
    for i, (x, y) in enumerate(((-4.6, 19), (4, 22), (-3.4, 38), (3.6, 15))): n = f'h{i + 1}'; m.bone(n, 'body', (x, y, 2)); m.cube(n, (x - .8, y - .8, -1.4), (1.6, 1.6, 3.6), skin); [m.cube(n, (x - .9 + j * .7, y - .3, -2.6), (.5, .6, 1.4), skin) for j in range(3)]
    # 枠の両脇から伸びる腕と、椅子の脚
    for s, a, f, l, sh in ((-1, 'ra', 'rf', 'rl', 'rs'), (1, 'la', 'lf', 'll', 'ls')):
        x = lambda lo, w: lo if s > 0 else -lo - w; h = f[0] + 'h'
        m.bone(a, 'body', (s * 9.6, 35, 0)); m.cube(a, (x(8.6, 2), 22, -1), (2, 14, 2), skin); m.bone(f, a, (s * 9.6, 22, 0)); m.cube(f, (x(8.8, 1.7), 8, -.9), (1.7, 14.4, 1.8), skin); m.bone(h, f, (s * 9.6, 8, 0)); m.cube(h, (x(8.3, 2.8), 5.8, -1), (2.8, 2.4, 2), skin); [m.cube(h, (x(8.2 + i * 1.05, .7), 1.8, -.5), (.7, 4.2, .8), skin) for i in range(3)]
        m.bone(l, 'root', (s * 6, 10, 0)); m.cube(l, (x(4.6, 2.8), 5, -1.4), (2.8, 5.2, 2.8), F); m.cube(l, (x(4.2, 3.6), 4.6, -1.8), (3.6, 1.2, 3.6), B); m.bone(sh, l, (s * 6, 5, 0)); m.cube(sh, (x(5, 2), 0, -1), (2, 5, 2), F)
    m.save()

# ---- 公式設定が CC BY-SA 3.0 で公開されているキャラクター。設定の記述から造形し、これらも CC BY-SA 3.0 (licenses/CREDITS.md) ----
def limbs(m, arm, leg, sh, hip):
    """左右の腕(肩x, 肩y, 肘y, 手首y, 太さ, 塗り, 手を作る関数)と脚(股x, 股y, 膝y, 太さ, 塗り, 足を作る関数)。"""
    ax, ay, ey, wy, aw, ap, hand = arm; lx, ly, ky, lw, lp, foot = leg
    for s, a, f, h, l, k in ((-1, 'ra', 'rf', 'rh', 'rl', 'rs'), (1, 'la', 'lf', 'lh', 'll', 'ls')):
        x = lambda c, w: s * c - w / 2
        m.bone(a, sh, (s * ax, ay, 0)); m.cube(a, (x(ax, aw), ey, -aw / 2), (aw, ay - ey + aw / 2, aw), ap); m.bone(f, a, (s * ax, ey, 0)); m.cube(f, (x(ax, aw * .92), wy, -aw * .46), (aw * .92, ey - wy + .4, aw * .92), ap); m.bone(h, f, (s * ax, wy, 0)); hand(m, h, s, s * ax, wy)
        m.bone(l, hip, (s * lx, ly, 0)); m.cube(l, (x(lx, lw), ky, -lw / 2), (lw, ly - ky + .3, lw), lp); m.bone(k, l, (s * lx, ky, 0)); m.cube(k, (x(lx, lw * .94), 0, -lw * .47), (lw * .94, ky + .3, lw * .94), lp); foot(m, k, s, s * lx)
def claws(p, n, w, L, hw=2.6, hh=2):
    def f(m, b, s, x, y):
        m.cube(b, (x - hw / 2, y - hh, -hw / 2), (hw, hh + .2, hw), p)
        for i in range(n): m.cube(b, (x - hw / 2 + i * (hw - w) / max(1, n - 1), y - hh - L + (i % 2) * .6, -hw / 2 + .2), (w, L, w), p)
    return f
BONE = (232, 222, 196, 255)
def fangs(d, w, h, n=6, gum=(38, 6, 8, 255), c=BONE):
    d.rectangle([0, 0, w, h], fill=gum); k = max(2, w // n)
    for x in range(0, w, k): d.polygon([(x, 0), (x + k - 1, 0), (x + k // 2, h * .42)], fill=c); d.polygon([(x, h - 1), (x + k - 1, h - 1), (x + k // 2, h * .58)], fill=c)

def partygoer():
    """Backrooms Entity 67: 黄色い革の肌、塗られた笑顔、先が吸盤の口になった長い腕、割れる胸の甲殻、風船"""
    m = Model('partygoer', 4); Y = (236, 196, 42); y = paint(Y, 7, .12); red = (196, 30, 34); dark = paint((30, 8, 10), 4)
    def smile(d, w, h):
        c = (24, 16, 10, 255); u = w / 16
        for a in (3.6, 10.4): d.rectangle([a * u, 3 * u, (a + 2) * u, 7.2 * u], fill=c)
        d.arc([2 * u, 1 * u, 14 * u, 14 * u], 18, 162, fill=c, width=max(2, int(1.4 * u))); d.line([(3 * u, 10.5 * u), (3 * u, 14 * u)], fill=c)
    m.bone('root'); m.bone('body', 'root', (0, 15, 0)); m.bone('neck', 'body', (0, 28, 0)); m.bone('head', 'neck', (0, 29, 0))
    m.cube('body', (-3.6, 15, -2.2), (7.2, 5, 4.4), y); m.cube('body', (-4.6, 19.6, -2.4), (9.2, 9, 4.8), y); m.cube('neck', (-1.3, 28, -1.3), (2.6, 2, 2.6), y); m.cube('head', (-4.4, 29.6, -4.4), (8.8, 8.8, 8.8), paint(Y, 6, .08, on('north', smile)))
    m.bone('claws', 'body', (0, 24, -1)); m.cube('claws', (-3.4, 20.6, -2.6), (6.8, 6.8, .6), paint((60, 10, 14), 10, .2, on('north', lambda d, w, h: fangs(d, w, h, 5))))
    for s, n in ((-1, 'claw_r'), (1, 'claw_l')): m.bone(n, 'claws', (s * 1.8, 24, -2)); m.cube(n, (s * 1.8 - .7, 23.4, -9), (1.4, 1.4, 7), paint((150, 60, 44), 8)); [m.cube(n, (s * 1.8 - 1.2 + i * .9, 23.6 - (i % 2) * .5, -11.6), (.6, .6, 2.8), paint(BONE, 6)) for i in range(3)]
    for s, n in ((-1, 'flap_r'), (1, 'flap_l')): m.bone(n, 'body', (s * 4.4, 24, -2.4)); m.cube(n, (0 if s > 0 else -4.2, 20, -3.4), (4.2, 8, 1.1), paint((222, 178, 34), 7, .1, on('north', lambda d, w, h: [d.line([(0, i), (w, i)], fill=(170, 128, 20, 255)) for i in range(5, h, 8)])))
    def sucker(m, b, s, x, yy):
        m.cube(b, (x - 1.9, yy - 3.4, -1.9), (3.8, 3.6, 3.8), y); m.cube(b, (x - 2.3, yy - 4.4, -2.3), (4.6, 1.2, 4.6), paint((206, 150, 30), 7, 0, lambda d, f, w, h: fangs(d, w, h, 4) if f == 'down' else None))
    limbs(m, (5.6, 27, 17, 7.6, 2.2, y, sucker), (2.2, 15, 7.6, 3.2, y, lambda m, b, s, x: m.cube(b, (x - 1.8, 0, -4), (3.6, 1.4, 5.6), y)), 'body', 'root')
    m.bone('string', 'lh', (5.6, 8, 0)); m.cube('string', (5.45, 8, -.15), (.3, 26, .3), paint((236, 236, 230), 4)); m.bone('balloon', 'string', (5.6, 34, 0)); m.cube('balloon', (2.6, 34, -3), (6, 7, 6), paint(red, 6, .15, on('north', lambda d, w, h: d.rectangle([3, 3, 7, 9], fill=(250, 140, 140, 255))))); m.cube('balloon', (4.8, 33.2, -.8), (1.6, 1, 1.6), paint((150, 20, 26), 5)); m.save()

def faceling():
    """Backrooms Entity 9: 人間の暮らしをまねる、顔の無い人型"""
    m = Model('faceling', 4); skin = paint((222, 188, 164), 4, .06); shirt = paint((226, 228, 232), 5, .1); pants = paint((52, 56, 72), 6, .1); shoe = paint((30, 26, 26), 5); hairc = (74, 52, 36)
    def blank(d, f, w, h):
        if f == 'up': d.rectangle([0, 0, w, h], fill=hairc + (255,))
        elif f != 'down':
            k = {'south': .72, 'north': .2}.get(f, .42); d.rectangle([0, 0, w, h * k], fill=hairc + (255,)); [d.line([(x, 0), (x, h * k + (x * 7 % 5))], fill=tuple(int(c * .8) for c in hairc) + (255,)) for x in range(0, w, 3)]
            if f == 'north': [d.ellipse([w * a, h * .42, w * (a + .2), h * .56], fill=(204, 168, 146, 255)) for a in (.18, .62)]; d.line([(w * .36, h * .8), (w * .64, h * .8)], fill=(206, 172, 150, 255))   # 目と口があったはずのくぼみ
    tie = on('north', lambda d, w, h: (d.polygon([(w * .44, 0), (w * .56, 0), (w * .6, h * .66), (w * .5, h * .78), (w * .4, h * .66)], fill=(128, 28, 34, 255)), d.line([(w * .38, 0), (w * .5, 5), (w * .62, 0)], fill=(180, 184, 192, 255), width=2)))
    m.bone('root'); m.bone('body', 'root', (0, 12, 0)); m.bone('head', 'body', (0, 24, 0)); m.cube('body', (-4, 12, -2), (8, 12, 4), paint((226, 228, 232), 5, .1, tie)); m.cube('body', (-4.1, 11.6, -2.1), (8.2, 1.2, 4.2), shoe); m.cube('head', (-4, 24, -4), (8, 8, 8), paint((222, 188, 164), 4, .04, blank))
    limbs(m, (5.8, 22.4, 17.4, 13, 3.4, shirt, claws(skin, 4, .7, 1.7, 3, 1.2)), (2, 12, 6, 3.8, pants, lambda m, b, s, x: m.cube(b, (x - 2, 0, -3.4), (4, 1.8, 5.4), shoe)), 'body', 'root'); m.save()

def scp_096():
    """SCP-096: 2.38m、色素の無い肌、不釣り合いに長い腕、異様に開く顎、白い目"""
    m = Model('scp_096', 4); P = (226, 220, 212); p = paint(P, 6, .1); shade = (176, 164, 158, 255)
    ribs = lambda d, f, w, h: [d.line([(1, y), (w - 2, y + (2 if f in ('north', 'south') else 0))], fill=shade) for y in range(4, h - 2, 5)] + ([d.line([(w // 2, 0), (w // 2, h)], fill=shade)] if f in ('north', 'south') else [])
    def face(d, w, h):
        [d.ellipse([w * a, h * .34, w * (a + .24), h * .62], fill=(150, 132, 130, 255)) for a in (.14, .62)]; [d.ellipse([w * a, h * .42, w * (a + .12), h * .54], fill=WHITE) for a in (.2, .68)]
        [d.line([(w * a, h * .62), (w * (a + .02), h)], fill=(196, 178, 176, 255)) for a in (.24, .74)]; d.line([(w * .5, h * .6), (w * .46, h * .8), (w * .54, h * .8)], fill=shade)
    m.bone('root'); m.bone('body', 'root', (0, 17, 0)); m.bone('neck', 'body', (0, 30, 0)); m.bone('head', 'neck', (0, 32, -.6)); m.bone('jaw', 'head', (0, 33.2, -.6))
    m.cube('body', (-2.6, 17, -1.6), (5.2, 5, 3.2), p); m.cube('body', (-4, 21.6, -2.2), (8, 8.6, 4.4), paint(P, 6, .1, ribs)); m.cube('body', (-5.2, 28.6, -1.4), (10.4, 1.8, 2.8), p); m.cube('neck', (-1.1, 30, -1.1), (2.2, 3, 2.2), p)
    m.cube('head', (-2.9, 33.6, -4), (5.8, 5.4, 6), paint(P, 5, .05, on('north', face))); m.cube('head', (-2.2, 33, -3.4), (4.4, .8, 1), paint(BONE, 6)); m.cube('head', (-2.5, 30.9, -2.8), (5, 2.7, 3.6), paint((40, 8, 10), 5))   # 口の奥
    m.cube('jaw', (-2.7, 30.4, -3.9), (5.4, 2.4, 4.4), paint(P, 5, .1)); m.cube('jaw', (-2.2, 32.6, -3.4), (4.4, .7, .9), paint(BONE, 6))
    limbs(m, (5, 29.4, 17.6, 6.6, 1.7, p, claws(p, 4, .55, 3.6, 2.4, 1.8)), (1.7, 17, 8.4, 2.3, p, lambda m, b, s, x: m.cube(b, (x - 1.4, 0, -4), (2.8, 1.1, 5.2), p)), 'body', 'root'); m.save()

def scp_049():
    """SCP-049: 体から生えた黒いローブ、陶器の嘴の仮面、往診鞄"""
    m = Model('scp_049', 4); R = (34, 32, 38); r = paint(R, 6, .12); r2 = paint((24, 22, 28), 5, .1); mask = (206, 198, 180); glove = paint((46, 38, 34), 6); lea = paint((86, 54, 32), 8, .1)
    folds = lambda d, f, w, h: [d.line([(x, 0), (x + (x % 3) - 1, h)], fill=(20, 18, 24, 255)) for x in range(3, w, 6)]
    def face(d, w, h): d.rectangle([0, 0, w, h], fill=mask + (255,)); [(d.ellipse([w * a, h * .22, w * (a + .32), h * .56], fill=(70, 56, 40, 255)), d.ellipse([w * (a + .05), h * .27, w * (a + .27), h * .51], fill=(14, 14, 18, 255)), d.point([(w * (a + .1), h * .33)], fill=(210, 220, 230, 255))) for a in (.1, .58)]; d.line([(0, h * .1), (w, h * .1)], fill=(120, 100, 70, 255))
    eye = on('north', lambda d, w, h: [d.ellipse([w * (a + .12), h * .36, w * (a + .2), h * .44], fill=(200, 230, 210, 255)) for a in (.1, .58)])
    m.bone('root'); m.bone('body', 'root', (0, 13, 0)); m.bone('head', 'body', (0, 25, 0)); m.bone('hat', 'head', (0, 32, 0)); m.cube('body', (-4, 13, -2.4), (8, 12, 4.8), paint(R, 6, .1, folds)); m.cube('body', (-5, 21.4, -3), (10, 3.8, 6), paint((26, 24, 30), 5, .1, folds)); m.cube('body', (-4.2, 13.4, -2.7), (8.4, 1.2, 5.4), lea)
    m.cube('head', (-3, 25.4, -3), (6, 6.4, 6), paint(mask, 5, .08, on('north', face)), eye); m.cube('head', (-3.7, 24.4, -2.4), (7.4, 8.2, 6.6), r2); m.cube('hat', (-6.4, 31.9, -6.4), (12.8, .9, 12.8), r2); m.cube('hat', (-3.6, 32.6, -3.6), (7.2, 4.4, 7.2), r); m.cube('hat', (-3.8, 32.7, -3.8), (7.6, 1, 7.6), lea)
    for i, (w, z, L) in enumerate(((2.6, -3, 2.6), (2, -5.4, 2.6), (1.4, -7.8, 2.8), (.8, -10, 2.6))): m.cube('head', (-w / 2, 26.6 - i * .5, z - L + .2), (w, w, L), paint(mask, 6, .08))   # 嘴
    for n, z, a in (('skirt', -2.8, -1), ('skirt2', .2, 1)): m.bone(n, 'body', (0, 13.6, z + 1.2)); m.cube(n, (-4.6, 1, z), (9.2, 12.8, 2.6), paint(R, 6, .2, folds))
    limbs(m, (5.6, 23.6, 18, 12.6, 3, r, claws(glove, 4, .7, 2, 2.6, 1.6)), (2, 13, 6.6, 3.2, r2, lambda m, b, s, x: m.cube(b, (x - 1.8, 0, -3.6), (3.6, 1.6, 5.4), glove)), 'body', 'root')
    m.bone('bag', 'lh', (5.6, 10.6, 0)); m.cube('bag', (4.4, 4.4, -3.4), (2.4, 5, 6.8), lea); m.cube('bag', (5.2, 9.2, -1.4), (.8, 1.6, 2.8), glove); m.save()

def scp_106():
    """SCP-106: 腐り落ちた老人。触れたものを黒い粘液で腐食させる"""
    m = Model('scp_106', 4); C = (72, 64, 56); g = (10, 9, 10, 255)
    def rot(seed, wet=.5):
        rr = random.Random(seed); q = [(rr.random(), rr.random(), rr.random(), rr.random()) for _ in range(12)]
        return lambda d, f, w, h: [d.ellipse([a * w, b * h, a * w + 1 + c * 5, b * h + 1 + e * 6], fill=(34, 28, 24, 255) if e > wet else (104, 92, 76, 255)) for a, b, c, e in q] + [d.line([(a * w, b * h), (a * w, b * h + 3 + e * h * .5)], fill=g) for a, b, c, e in q[:6]]
    c = lambda i: paint(C, 9, .14, rot(i))
    def face(d, w, h):
        rot(3)(d, 'north', w, h); [(d.ellipse([w * a, h * .3, w * (a + .3), h * .58], fill=g), d.ellipse([w * (a + .11), h * .41, w * (a + .19), h * .48], fill=(236, 236, 220, 255))) for a in (.1, .6)]
        d.polygon([(w * .46, h * .5), (w * .54, h * .5), (w * .58, h * .68), (w * .42, h * .68)], fill=g); [d.line([(w * .1, h * y), (w * .9, h * (y + .02))], fill=(48, 40, 34, 255)) for y in (.1, .18, .24)]
    m.bone('root'); m.bone('body', 'root', (0, 13, 0)); m.bone('neck', 'body', (0, 24, 0)); m.bone('head', 'neck', (0, 25, -1)); m.bone('jaw', 'head', (0, 27, 0))
    m.cube('body', (-3.4, 13, -1.8), (6.8, 5, 3.6), c(1)); m.cube('body', (-4.4, 17.6, -2.2), (8.8, 6.6, 4.8), c(2)); m.cube('body', (-3.6, 22, .6), (7.2, 3, 3), c(4)); m.cube('neck', (-1.3, 23.6, -1.6), (2.6, 3, 2.6), c(5))
    m.cube('head', (-3.3, 27.2, -4.4), (6.6, 6, 6.8), paint(C, 8, .06, on('north', face)), on('north', lambda d, w, h: [d.ellipse([w * (a + .11), h * .41, w * (a + .19), h * .48], fill=(236, 236, 220, 255)) for a in (.1, .6)])); grin = on('north', lambda d, w, h: fangs(d, w, h, 7, (8, 6, 6, 255), (188, 172, 120, 255)))
    m.cube('head', (-2.6, 25.8, -4), (5.2, 1.6, 4), paint((14, 10, 10), 4, 0, grin)); m.cube('jaw', (-2.9, 24.6, -4.5), (5.8, 1.6, 4.8), paint(C, 8, .1, on('north', lambda d, w, h: [d.rectangle([x, 0, x + 1, h * .5], fill=(188, 172, 120, 255)) for x in range(2, w - 2, 4)])))
    limbs(m, (5.2, 23.4, 16.6, 10, 2.2, c(7), claws(c(8), 4, .7, 2.6, 2.6, 1.6)), (2, 13, 6.6, 2.7, c(9), lambda m, b, s, x: (m.cube(b, (x - 1.6, 0, -3.4), (3.2, 1.3, 5), c(10)), m.cube(b, (x - 2.4, 0, -4.2), (4.8, .3, 6.6), paint((8, 7, 8), 3)))), 'body', 'root'); m.save()

def scp_939():
    """SCP-939: 目の無い細長い頭、赤く光る牙、背に並ぶ棘、三本爪の四足"""
    m = Model('scp_939', 4); C = (150, 30, 30); vein = lambda i: (lambda q: lambda d, f, w, h: [d.line([(a * w, b * h), (a * w + c * 9 - 4, b * h + e * 9)], fill=(98, 14, 18, 255)) for a, b, c, e in q])([(lambda r: (r.random(), r.random(), r.random(), r.random()))(random.Random(i * 31 + k)) for k in range(8)])
    c = lambda i: paint(C, 9, .16, vein(i)); spine = paint((70, 14, 18), 7); nail = paint((44, 30, 30), 6); T = (255, 96, 70, 255)
    def teeth(up):
        def f(d, face, w, h):
            if face in ('north', 'east', 'west'):
                for x in range(1, w, 4): d.polygon([(x, 0 if up else h - 1), (x + 2, 0 if up else h - 1), (x + 1, h - 1 if up else 0)], fill=T)
        return f
    m.bone('root'); m.bone('body', 'root', (0, 17, 8)); m.bone('neck', 'body', (0, 20, -8)); m.bone('head', 'neck', (0, 21, -12)); m.bone('jaw', 'head', (0, 19.6, -12.4))
    m.cube('body', (-3.8, 13, -1), (7.6, 7, 10), c(1)); m.cube('body', (-4.8, 12.4, -9), (9.6, 9, 8.6), c(2)); m.cube('neck', (-2.8, 16.4, -13), (5.6, 6, 5.4), c(3))
    m.cube('head', (-3, 19, -18.4), (6, 5, 7), c(4)); m.cube('head', (-2.4, 19, -25), (4.8, 3.6, 7), c(5)); m.cube('head', (-2.3, 17.6, -24.8), (4.6, 1.6, 9), paint((0, 0, 0, 0), 0, 0, teeth(True)), teeth(True))
    m.cube('jaw', (-2.5, 15.8, -23.6), (5, 1.8, 11.4), c(6)); m.cube('jaw', (-2.2, 17.4, -23.4), (4.4, 1.5, 8), paint((0, 0, 0, 0), 0, 0, teeth(False)), teeth(False))
    for i in range(9): z = -11 + i * 2.2; m.cube('neck' if i == 0 else 'body', (-.35, 20 if i > 4 else 21.2, z), (.7, 3.6 - abs(i - 3) * .35, 1), spine, None, (-24, 0, 0), (0, 20, z))
    for s, a, f, l, k in ((-1, 'ra', 'rf', 'rl', 'rs'), (1, 'la', 'lf', 'll', 'ls')):
        x = lambda q, w: s * q - w / 2
        m.bone(a, 'body', (s * 4.8, 18, -6)); m.cube(a, (x(5.2, 3), 9.4, -7.6), (3, 9.6, 3.2), c(7)); m.bone(f, a, (s * 5.2, 9.6, -6)); m.cube(f, (x(5.2, 2.3), .8, -7.2), (2.3, 9, 2.4), c(8)); m.cube(f, (x(5.2, 3.2), 0, -8.2), (3.2, 1.6, 3.6), c(9)); [m.cube(f, (s * 5.2 - 1.5 + i * 1.1, 0, -10.6), (.8, .9, 2.6), nail) for i in range(3)]
        m.bone(l, 'root', (s * 4, 17, 7)); m.cube(l, (x(4.2, 3.4), 8.6, 5), (3.4, 9.4, 4.2), c(10)); m.bone(k, l, (s * 4.2, 9, 8)); m.cube(k, (x(4.2, 2.4), .8, 7), (2.4, 8.6, 2.4), c(11)); m.cube(k, (x(4.2, 3.2), 0, 5), (3.2, 1.6, 4.4), c(12)); [m.cube(k, (s * 4.2 - 1.5 + i * 1.1, 0, 2.8), (.8, .9, 2.4), nail) for i in range(3)]
    m.save()

if __name__ == '__main__':
    for f in (herobrine, steve_dweller, green_steve, giant_alex, entity_303, null_entity, white_enderman, kuchisake, teketeke, hachishaku, kunekune, lantern, lantern_shadow, rift_stalker, knell, showman, borrowed_voice, abaddon, doorwalker, partygoer, faceling, scp_096, scp_049, scp_106, scp_939): f()
