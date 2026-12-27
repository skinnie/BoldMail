"""Bundle selected Mozilla trust anchors individually to limit handset memory use."""
import ssl, pathlib, sys
source = pathlib.Path('/usr/share/ca-certificates/mozilla')
out = pathlib.Path(sys.argv[1])
names = ('Certainly_Root_', 'Amazon_Root_CA_', 'DigiCert_', 'GTS_Root_', 'ISRG_Root_', 'GlobalSign_', 'Sectigo_Public_Server_Authentication_Root_', 'USERTrust_', 'Go_Daddy_Root_Certificate_Authority_')
certs = sorted(p for p in source.glob('*.crt') if p.name.startswith(names) and (pathlib.Path('/etc/ssl/certs')/(p.stem+'.pem')).exists())
assert len(certs)>=10
for i,p in enumerate(certs):
    (out / ('ca%d.der'%i)).write_bytes(ssl.PEM_cert_to_DER_cert(p.read_text()))
(out / 'ca.count').write_bytes(bytes([len(certs)]))
