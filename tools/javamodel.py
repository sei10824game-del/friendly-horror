"""Javaで書かれたモデル・動き(jar内の .class)を、geo.json / animation.json と同じ形に直す。 javap の出力を小さな積み木計算機でなぞるだけで、コードは実行しない。
usage: model(jar, 'pkg/ModelX.class') -> geo, anims(jar, 'pkg/XAnimation.class') -> {名前: 動き}"""
import re, subprocess, tempfile, zipfile, os, math
JAVAP = os.path.join(os.environ.get('JAVA_HOME', '/usr/lib/jvm/java-17-openjdk-amd64'), 'bin/javap')
def code(jar, path):
    with tempfile.TemporaryDirectory() as d:
        p = zipfile.ZipFile(jar).extract(path, d); return subprocess.run([JAVAP, '-c', '-p', p], capture_output=True, text=True, check=True).stdout
def nargs(sig):
    return len(re.findall(r'\[*(?:L[^;]+;|[BCDFIJSZ])', sig[sig.index('(') + 1:sig.index(')')]))
def run(lines, call):
    """1つのメソッドを上から順にたどる。 call(名前, 引数, 対象) が値を返す。"""
    st = []; loc = {}; put = {}
    for l in lines:
        m = re.match(r'\s*\d+: (\w+)\s*(.*)', l)
        if not m: continue
        op, a = m[1], m[2]; c = a.split('// ', 1)[1] if '// ' in a else ''
        if m2 := re.match(r'[fid]const_(m1|\d)', op): st.append(-1 if m2[1] == 'm1' else int(m2[1]))
        elif op in ('bipush', 'sipush'): st.append(int(a))
        elif op.startswith('ldc'): st.append(c[7:] if c.startswith('String') else float(re.sub('[fd]$', '', c.split()[1])) if c.split()[0] in ('float', 'double', 'int') else c)
        elif op.startswith('aload'): k = op[6:] or a.strip(); st.append(loc.get(k))
        elif op.startswith('astore'): k = op[7:] or a.strip(); loc[k] = st.pop()
        elif op == 'getstatic': st.append(c.split('.')[-1].split(':')[0].split()[-1])
        elif op == 'putstatic': put[c.split()[1].split(':')[0]] = st.pop()
        elif op == 'new': st.append(['new', c.split('/')[-1]])
        elif op == 'dup': st.append(st[-1])
        elif op == 'pop': st.pop()
        elif op == 'anewarray': n = int(st.pop()); st.append([None] * n)
        elif op == 'aastore': v, i, arr = st.pop(), int(st.pop()), st.pop(); arr[i] = v
        elif op == 'fneg': st.append(-st.pop())
        elif op in ('fdiv', 'fmul', 'fadd', 'fsub'): y, x = st.pop(), st.pop(); st.append({'fdiv': x / y if y else 0, 'fmul': x * y, 'fadd': x + y, 'fsub': x - y}[op])
        elif op.startswith('invoke'):
            sig = c.split(' ', 1)[1]; name = sig[:sig.index(':')].split('.')[-1].strip('"'); n = nargs(sig); args = st[len(st) - n:] if n else []; del st[len(st) - n:]
            this = st.pop() if op != 'invokestatic' else None; r = call(name, args, this)
            if not sig.endswith(')V'): st.append(r)
        elif op == 'areturn': return st.pop()
        elif op == 'return': return put
        elif op not in ('checkcast', 'nop'): raise ValueError(op + ' ' + a)
def method(txt, head):
    ls = txt.split('\n'); i = next(i for i, l in enumerate(ls) if head in l and l.rstrip().endswith((';', '{};'))); j = i + 1
    while j < len(ls) and ls[j].strip() and not ls[j].startswith('}'): j += 1
    return ls[i + 1:j]
def model(jar, path):
    bones = []; size = [64, 64]
    def call(n, a, t):
        if n == 'm_171576_' or n == 'method_32111': return dict(p=(0, 0, 0), name=None)
        if n in ('m_171558_', 'method_32108'): return dict(uv=(0, 0), mir=False, cubes=[])
        if n in ('m_171514_', 'method_32101'): t['uv'] = (int(a[0]), int(a[1])); return t
        if n in ('m_171480_', 'method_32096'): t['mir'] = True; return t
        if n in ('m_171555_', 'method_32106') and len(a) == 1: t['mir'] = bool(a[0]); return t
        if n in ('m_171481_', 'm_171488_', 'm_171506_', 'method_32097', 'method_32098', 'method_32100'):
            f = [float(x) for x in a[:6]]; t['cubes'].append((f, t['uv'], bool(a[6]) if len(a) > 6 and not isinstance(a[6], list) and n in ('m_171506_', 'method_32100') else t['mir'], a[6][2] if len(a) > 6 and isinstance(a[6], list) and len(a[6]) > 2 else 0)); return t
        if n == '<init>':
            if t and t[1:] and 'CubeDeformation' in str(t[1]) or t and 'class_5605' in str(t[1]): t.append(float(a[0]))
            return None
        if n in ('m_171419_', 'method_32090'): return a + [0, 0, 0]
        if n in ('m_171423_', 'method_32091'): return a
        if n in ('m_171430_', 'method_32092'): return [0, 0, 0] + a
        if n in ('m_171599_', 'method_32117'):
            pose = a[2] if isinstance(a[2], list) else [0] * 6; p = [x + y for x, y in zip(t['p'], pose[:3])]; piv = [p[0], 24 - p[1], p[2]]; b = dict(name=a[0], pivot=piv)
            if t['name']: b['parent'] = t['name']
            if any(pose[3:]): b['rotation'] = [round(math.degrees(x), 4) for x in pose[3:]]
            b['cubes'] = [{k: v for k, v in dict(origin=[round(piv[0] + f[0], 4), round(piv[1] - f[1] - f[4], 4), round(piv[2] + f[2], 4)], size=f[3:], uv=list(uv), mirror=mir, inflate=inf).items() if v not in (False, 0)} for f, uv, mir, inf in a[1]['cubes']]
            bones.append(b); return dict(p=p, name=a[0])
        if n in ('m_171565_', 'method_32110', 'm_171567_'): size[:] = [int(x) for x in a[-2:]]; return None
        return None
    txt = code(jar, path); run(method(txt, 'LayerDefinition create' if 'LayerDefinition create' in txt else 'class_5607 '), call)
    return {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {'identifier': 'geometry.java', 'texture_width': size[0], 'texture_height': size[1], 'visible_bounds_width': 6, 'visible_bounds_height': 6, 'visible_bounds_offset': [0, 2, 0]}, 'bones': bones}]}
CH = {'f_232250_': 'position', 'f_232251_': 'rotation', 'f_232252_': 'scale'}; VEC = ('m_253186_', 'm_253126_', 'm_253004_')
def anims(jar, path):
    def call(n, a, t):
        if n == 'm_232275_': return dict(animation_length=a[0], bones={})
        if n == 'm_232274_': t['loop'] = True; return t
        if n in VEC: return [round(float(x), 4) for x in a]
        if n == '<init>' and isinstance(t, list): t += a; return None
        if n == 'm_232279_':
            ch, ks = a[1][2:4]; d = t['bones'].setdefault(a[0], {}).setdefault(CH[ch], {})
            for k in ks: d[f'{k[2]:.4f}'.rstrip('0').rstrip('.') if k[2] % 1 else f'{k[2]:.1f}'] = k[3] if k[4] == 'f_232229_' else {'post': k[3], 'lerp_mode': 'catmullrom'}
            return t
        return t if n == 'm_232282_' else None
    return run(method(code(jar, path), 'static {}'), call)
