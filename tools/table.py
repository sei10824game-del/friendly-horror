"""README の「持ち味の技」の表を、SignMoves.java の行末の説明から作り直す。"""
import json, os, re
from extra import SIGN, HERE
names = json.load(open(f'{HERE}/../src/main/resources/assets/friendlyhorror/lang/ja_jp.json', encoding='utf-8')); row = {}; k = None
for l in SIGN.split('\n'):
    if m := re.search(r'case "(\w+)" -> List', l): k = m[1]; row[k] = []
    if k and (m := re.search(r'// ([^-/].*)$', l)): row[k].append(m[1])
name = lambda k: names[f'entity.friendlyhorror.{k}']; T = lambda ks: '\n'.join(f'| {name(k)} | {"<br>".join(row[k])} |' for k in ks); own = [k for k in row if not k.startswith('rift_')]; rift = [k for k in row if k.startswith('rift_')]
s = f'''| 味方 | 技 |
|---|---|
{T(own)}

<details><summary>The Parallel Stalker から借りる41種 (1種に1つ)</summary>

| 味方 | 技 |
|---|---|
{T(rift)}

</details>
'''
f = f'{HERE}/../README.md'; t = open(f, encoding='utf-8').read(); a, b = '<!-- 持ち味 -->\n', '<!-- /持ち味 -->'; assert t.count(a) == t.count(b) == 1
open(f, 'w', encoding='utf-8').write(t[:t.index(a) + len(a)] + s + t[t.index(b):]); print(len(own), len(rift), sum(map(len, row.values())))
