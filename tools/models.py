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

if __name__ == '__main__':
    for f in (herobrine, steve_dweller, green_steve, giant_alex, entity_303, null_entity, white_enderman, kuchisake, teketeke, hachishaku, kunekune, lantern, lantern_shadow, rift_stalker): f()
