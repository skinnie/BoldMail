"""Run the mail probe with a local OpenSSL server over pipes and a temporary CA."""
from pathlib import Path
import os,ssl,subprocess,tempfile,sys
app=Path(__file__).resolve().parents[1]
jdk=Path(os.environ.get('JDK',app.parents[1]/'dev-toolchain/jdk8u504-b01/bin'))
api=Path(os.environ.get('SDK',app.parents[1]/'gmaps-bb/mgmaps142/sdk/bb5'))/'lib/net_rim_api.jar'
build=Path(sys.argv[1]) if len(sys.argv)>1 else app/'build'
def openssl(*args):
    subprocess.run(['openssl',*args],cwd=d,check=True,stderr=subprocess.PIPE)
def test(port,request,expect,wrong=False,submit=False):
    ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    ctx.minimum_version=ctx.maximum_version=ssl.TLSVersion.TLSv1_2
    ctx.set_ciphers('ECDHE-ECDSA-AES128-GCM-SHA256')
    ctx.load_cert_chain(d/('wrong' if wrong else 'cert'),d/'key')
    if request:ctx.verify_mode=ssl.CERT_OPTIONAL
    incoming,outgoing=ssl.MemoryBIO(),ssl.MemoryBIO()
    server=ctx.wrap_bio(incoming,outgoing,server_side=True)
    proc=subprocess.Popen([jdk/'java','-cp',cp,'SmtpClient',str(port),expect]+(["submit"] if submit else []),stdin=subprocess.PIPE,stdout=subprocess.PIPE)
    def write(data):
        proc.stdin.write(data)
        proc.stdin.flush()
    def step(fn):
        while True:
            try:result=fn()
            except ssl.SSLWantReadError:
                if outgoing.pending:write(outgoing.read())
                data=proc.stdout.read1(65536)
                if not data:raise EOFError()
                incoming.write(data)
            else:
                if outgoing.pending:write(outgoing.read())
                return result
    try:
        if port==587:
            write(b'220 hello\r\n')
            assert proc.stdout.readline().startswith(b'EHLO ')
            write(b'250-server\r\n250 STARTTLS\r\n')
            assert proc.stdout.readline()==b'STARTTLS\r\n'
            write(b'220 ready\r\n')
        step(server.do_handshake)
        assert expect.endswith('passed') and not server.getpeercert()
        if port==465:step(lambda:server.write(b'220 hello\r\n'))
        assert step(lambda:server.read(512)).startswith(b'EHLO ')
        if submit:
            def receive(ending=b'\r\n'):
                data=b''
                while not data.endswith(ending):data+=step(lambda:server.read(4096))
                return data
            step(lambda:server.write(b'250 AUTH PLAIN LOGIN\r\n'))
            assert receive().startswith(b'AUTH PLAIN ')
            step(lambda:server.write(b'235 OK\r\n'))
            assert receive()==b'MAIL FROM:<sender@example.invalid>\r\n'
            step(lambda:server.write(b'250 sender\r\n'))
            assert receive()==b'RCPT TO:<recipient@example.invalid>\r\n'
            step(lambda:server.write(b'250 recipient\r\n'))
            assert receive()==b'DATA\r\n'
            step(lambda:server.write(b'354 go\r\n'))
            assert b'QSBsb2NhbCB0ZXN0' in receive(b'\r\n.\r\n')
        step(lambda:server.write(b'250 hello\r\n'))
        assert step(lambda:server.read(512))==b'QUIT\r\n'
    except (ssl.SSLError,EOFError,BrokenPipeError):
        if expect.endswith('passed'):raise
    finally:
        proc.stdin.close()
        assert proc.wait(timeout=8)==0
with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    cp=f'{d}:{build}:{api}'
    (d/'Connector.java').write_text("""package javax.microedition.io;
import java.io.*;
public class Connector{
 public static Connection open(String u,int mode,boolean timeout){
  if(!u.startsWith("socket://smtp.gmail.com:"))throw new AssertionError(u);
  return new StreamConnection(){
   public void close(){}
   public InputStream openInputStream(){return System.in;}
   public OutputStream openOutputStream(){return System.out;}
   public DataInputStream openDataInputStream(){throw new AssertionError();}
   public DataOutputStream openDataOutputStream(){throw new AssertionError();}
  };
 }
}""")
    (d/'RecordStore.java').write_text("""package javax.microedition.rms;
public class RecordStore{
 public static RecordStore openRecordStore(String name,boolean create){return new RecordStore();}
 public int getNumRecords(){return 1;}
 public byte[] getRecord(int i){return new java.security.SecureRandom().generateSeed(48);}
 public void setRecord(int id,byte[] b,int off,int len){}
 public void closeRecordStore(){}
}""")
    subprocess.run([jdk/'javac','-cp',cp,'-d',d,app/'tests/SmtpClient.java',d/'Connector.java',d/'RecordStore.java'],check=True)
    openssl('req','-x509','-newkey','ec','-pkeyopt','ec_paramgen_curve:prime256v1','-nodes','-keyout','ca.key','-out','ca','-subj','/CN=Test CA','-addext','basicConstraints=critical,CA:TRUE')
    openssl('x509','-in','ca','-outform','DER','-out','ca0.der')
    (d/'ca.count').write_bytes(bytes([1]))
    openssl('req','-new','-newkey','ec','-pkeyopt','ec_paramgen_curve:prime256v1','-nodes','-keyout','key','-out','csr','-subj','/CN=Test')
    for cert,host in [('cert','smtp.gmail.com'),('wrong','wrong.example')]:
        (d/'ext').write_text('basicConstraints=CA:FALSE\nsubjectAltName=DNS:'+host+'\n')
        openssl('x509','-req','-in','csr','-CA','ca','-CAkey','ca.key','-CAcreateserial','-out',cert,'-extfile','ext')
    test(465,False,'SMTP 465 passed')
    for port in [465,587]:
        test(port,True,'IllegalArgumentException' if '--old' in sys.argv else f'SMTP {port} passed')
        if '--old' not in sys.argv:test(port,True,f'SMTP {port} passed',submit=True)
    test(465,True,'hostname mismatch',True)
