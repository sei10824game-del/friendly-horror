"""技と動きの食い違い検査: 全種の技に同名のモーションがあり、長さが一致し、動く骨がモデルに実在すること。"""
import json, os, re, sys
import extra
H = os.path.dirname(os.path.abspath(__file__)); J = lambda f: open(f'{H}/../src/main/java/com/friendlyhorror/{f}.java', encoding='utf-8').read(); R = f'{H}/../src/main/resources/assets/friendlyhorror'
kind = J('Kind'); ln = {m[1]: int(m[2]) for m in re.finditer(r'\ba\("(\w+)", (\d+), at', kind + J('RiftMoves'))}; ln.update({k: v[0] for k, v in extra.HITS.items()})
GEO = {'verity': 'lantern', 'verity_demon': 'lantern_shadow', 'parallel_stalker': 'rift_stalker'}; bad = n = 0; few = 99
def no(*m): global bad; bad += 1; print(*m)
for blk in re.split(r'\n    (?=[A-Z_0-9]+\(")', kind.split('public final String id')[0])[1:]:
    kid = re.match(r'\w+\("(\w+)"', blk)[1]
    if kid in extra.MORE: own = ([] if kid.startswith('virus_') else [x.strip().lower() for x in re.search(r'List\.of\(([A-Z_, ]+)\)', blk)[1].split(',')]) + extra.MORE[kid]
    else:
        c = re.search(r'case "%s" -> List\.of\((.*?)\n            (?:case|//|default)' % kid, extra.JAVA, re.S)[1]
        own = re.findall(r'\ba\("(\w+)"', blk) + re.findall(r'\b(?:a|bind|pop)\("(\w+)"', c) + [x.lower() for x in re.findall(r'(?<!\.)\b([A-Z][A-Z_]{4,})\b(?=[,)])', c.rstrip().split('\n')[-1])]
        gore = re.findall(r'cruel\("(\w+)"', re.search(r'case "%s" -> (.*?)\n            case' % kid, extra.CRUEL, re.S)[1]); own += gore
        back = re.findall(r'riposte\("(\w+)"', re.search(r'case "%s" -> (.*?)\n            case' % kid, extra.COUNTER, re.S)[1]); own += back
        hunt = re.findall(r'prey\("(\w+)"', re.search(r'case "%s" -> (.*?)\n            case' % kid, extra.PREY, re.S)[1]); own += hunt
        mark = re.findall(r'\b(?:own|a|bind)\("(\w+)", \d+, at', re.search(r'case "%s" -> (.*?)\n            (?:case|//)' % kid, extra.SIGN, re.S)[1]); own += mark
        own += [d for d, a, b in extra.PAIR if kid in (a, b)]
        if not any(kid in p for p in extra.PAIR): no('相棒が居ない', kid)
        if not mark: no('持ち味の技が無い', kid)
        if not hunt: no('怯えた敵への技が無い', kid)
        if not back: no('反撃技が無い', kid)
        if not gore: no('残酷な技が無い', kid)
    A = json.load(open(f'{R}/animations/{kid}.animation.json'))['animations']; g = f'{R}/geo/{GEO.get(kid, kid)}.geo.json'
    bones = {b['name'] for b in json.load(open(g))['minecraft:geometry'][0]['bones']} if os.path.exists(g) else None
    few = min(few, len(own)); n += len(own)
    if len(set(own)) != len(own): no('技の重複', kid)
    for a in own:
        if a not in A or abs(A[a]['animation_length'] * 20 - ln[a]) > .01: no('技と動きが不一致', kid, a, ln.get(a)); continue
        if any(float(t) > A[a]['animation_length'] + 1e-6 for c in A[a]['bones'].values() for ks in c.values() if isinstance(ks, dict) and 'vector' not in ks for t in ks): no('長さをはみ出す', kid, a)
        if not (set(A[a]['bones']) & bones if bones is not None else A[a]['bones']): no('動く骨が無い', kid, a)
    for a, v in A.items():   # 怖さを拡大で表さない
        for b, c in v['bones'].items():
            f = max if re.search('head|face', b.lower()) else min
            if a != 'swell_blast' and (b.lower() in ('root', 'body') or f is max) and any(f(q['vector']) > 1.12 for q in c.get('scale', {}).values() if isinstance(q, dict) and 'vector' in q): no('大きくなっている', kid, a, b)
    for b in ('idle', 'walk', 'run', 'appear', 'omen', 'vanish', 'startled', 'annihilate', 'peek_l', 'peek_r', 'stalk', 'freeze', 'fidget', 'gloat', 'fall', 'flinch', 'flinch_b', 'dodge_l', 'dodge_r'):
        if not A.get(b, {}).get('bones'): no('基本動作なし', kid, b)
print(f'技 {n} 件 (最少 {few}/体), 不一致 {bad} 件'); sys.exit(bad > 0)
