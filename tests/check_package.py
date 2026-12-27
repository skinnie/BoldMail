"""Verify installer hashes, trust resources and launcher PNG against the build."""
from pathlib import Path
import hashlib,zipfile
from PIL import Image
app=Path(__file__).resolve().parents[1]
ota=app/'out/ota'
jad=(ota/'boldmail.jad').read_bytes()
attrs=dict(line.split(': ',1) for line in jad.decode().splitlines() if line)
pkg=app/('BoldMail-'+attrs['MIDlet-Version']+'-9900.zip')
with zipfile.ZipFile(pkg) as z,zipfile.ZipFile(app/'out/boldmail.cod') as bundle:
    deps=attrs['RIM-COD-Module-Dependencies']
    assert {'net_rim_cldc','net_rim_pdap'} <= set(deps.split(','))
    assert 'RIM-COD-Module-Dependencies: '+deps in (app/'out/boldmail.jad').read_text().splitlines()
    assert z.testzip() is None and z.read('boldmail.jad')==jad
    assert z.read('README.md')==(app/'README.md').read_bytes()
    assert z.read('TLS-OS71.md')==(app/'TLS-OS71.md').read_bytes()
    assert {name for name in z.namelist() if name.lower().endswith(".md")} == {"README.md", "TLS-OS71.md"}
    for name in ['setup_https.py','setup_https.html']:
        assert b'boldmail.bin' in z.read(name) and b'boldhttps.bin' not in z.read(name)
    assert not any(n.endswith('.bin') for n in z.namelist())
    modules=[n for n in z.namelist() if n.endswith('.cod')]
    assert set(modules)==set(bundle.namelist())=={p.name for p in ota.glob('*.cod')}
    data=b''
    for i in range(len(modules)):
        suffix='-'+str(i) if i else ''
        name=attrs['RIM-COD-URL'+suffix]
        b=z.read(name)
        assert b==bundle.read(name)==(ota/name).read_bytes()
        assert len(b)==int(attrs['RIM-COD-Size'+suffix])
        assert hashlib.sha1(b).digest()==bytes.fromhex(attrs['RIM-COD-SHA1'+suffix])
        data+=b
    image=app/'build/icon.png'
    assert image.read_bytes() in data
    im=Image.open(image)
    assert im.size==(56,56) and im.mode=='RGBA' and im.getbbox()==(1,0,55,55)
    count=(app/'build/ca.count').read_bytes()[0]
    for i in range(count):
        assert (app/'build'/('ca%d.der'%i)).read_bytes() in data
    print(pkg.name,len(modules),'CODs verified,',count,'anchors and transparent 56x56 icon verified')
