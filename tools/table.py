"""README の「持ち味の技」「連携技」「鏡」の表を、Java の行末の説明と材料表から作り直す。"""
import glob, json, os, re
import mirror
from extra import DUOS, SIGN, VIRUS, HERE
names = json.load(open(f'{HERE}/../src/main/resources/assets/friendlyhorror/lang/ja_jp.json', encoding='utf-8')); row = {}; k = None
for l in (SIGN + VIRUS).split('\n'):
    if m := re.search(r'case "(\w+)" -> List', l): k = m[1]; row[k] = []
    if k and (m := re.search(r'// ([^-/].*)$', l)): row[k].append(m[1])
name = lambda k: names[f'entity.friendlyhorror.{k}']; T = lambda ks: '\n'.join(f'| {name(k)} | {"<br>".join(row[k])} |' for k in ks); own, rift, virus = ([k for k in row if (k.split('_')[0] if k.startswith(('rift_', 'virus_')) else '') == p] for p in ('', 'rift', 'virus'))
s = f'''| 味方 | 技 |
|---|---|
{T(own)}

<details><summary>The Parallel Stalker から借りる41種 (1種に1つ)</summary>

| 味方 | 技 |
|---|---|
{T(rift)}

</details>

<details><summary>Stalker Virus Nopah から借りる30種 (1種に3〜5つ)</summary>

| 味方 | 技 |
|---|---|
{T(virus)}

</details>
'''
f = f'{HERE}/../README.md'; t = open(f, encoding='utf-8').read()
def put(tag, s):
    global t; a, b = f'<!-- {tag} -->\n', f'<!-- /{tag} -->'; assert t.count(a) == t.count(b) == 1, tag; t = t[:t.index(a) + len(a)] + s + t[t.index(b):]
put('持ち味', s)
duo = re.findall(r'^ {8}duo\("duo_(\w+)", \d+, at\([\d, ]+\), "(\w+)", "(\w+)"', DUOS, re.M); tell = re.findall(r'\}\){1,2}[,;] // (.*)$', DUOS, re.M); assert len(duo) == len(tell) == len(mirror.DUO), (len(duo), len(tell))
put('連携', '| 組 | 技 | 動き |\n|---|---|---|\n' + '\n'.join(f'| {name(a)} + {name(b)} | {mirror.DUO[d][0]} | {x} |' for (d, a, b), x in zip(duo, tell)) + '\n')
# 品の名前は、手元にある Minecraft 自身の日本語から引く
ix = json.load(open(glob.glob(os.path.expanduser('~/.gradle/caches/forge_gradle/assets/indexes/*.json'))[0]))['objects']['minecraft/lang/ja_jp.json']['hash']; L = json.load(open(os.path.expanduser(f'~/.gradle/caches/forge_gradle/assets/objects/{ix[:2]}/{ix}'), encoding='utf-8'))
stuff = lambda k: ' + '.join(L.get(f'item.minecraft.{x}') or L[f'block.minecraft.{x}'] for x in mirror.STUFF[k].split()); M = lambda ks: '\n'.join(f'| {name(k)} | {stuff(k)} |' for k in ks)
put('鏡', f'<details><summary>割れた鏡に足す物 (124種)</summary>\n\n| 呼べる怪物 | 足す物 |\n|---|---|\n{M(own)}\n{M(rift)}\n{M(virus)}\n\n</details>\n')
open(f, 'w', encoding='utf-8').write(t); print(len(own), len(rift), len(virus), sum(map(len, row.values())), len(duo))
