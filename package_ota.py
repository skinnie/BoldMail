"""Generate one OTA JAD entry per RAPC sibling module."""
from pathlib import Path
import hashlib, time, zipfile

src=Path('boldmail.cod')
out=Path('ota')
out.mkdir(exist_ok=True)
jad=src.with_suffix('.jad').read_text().splitlines()
dependencies=next(line for line in jad if line.startswith('RIM-COD-Module-Dependencies: '))
lines=[s for s in jad if not s.startswith(('MIDlet-Jar','RIM-COD'))]
lines+=['RIM-COD-Module-Name: boldmail',
        dependencies,
        'RIM-COD-Creation-Time: '+str(int(time.time()))]
if zipfile.is_zipfile(src):
    with zipfile.ZipFile(src) as z:
        modules=[z.read('boldmail'+('-'+str(i) if i else '')+'.cod') for i in range(len(z.namelist()))]
else:
    modules=[src.read_bytes()]
for i,data in enumerate(modules):
    suffix='-'+str(i) if i else ''
    name='boldmail'+suffix+'.cod'
    (out/name).write_bytes(data)
    lines += ['RIM-COD-URL'+suffix+': '+name,'RIM-COD-Size'+suffix+': '+str(len(data)),
              'RIM-COD-SHA1'+suffix+': '+hashlib.sha1(data).digest().hex(' ')]
(out/'boldmail.jad').write_bytes(('\r\n'.join(lines)+'\r\n').encode())
