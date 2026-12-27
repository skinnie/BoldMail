package boldhttps;

import java.io.*;
import javax.microedition.io.*;
import org.bouncycastle.crypto.tls.*;

public final class Probe {
    private static final class Trace extends TlsClientProtocol {
        String step="Waiting for ServerHello";
        Trace(InputStream in,OutputStream out,SessionRandom random){super(in,out,random);}
        protected void handleHandshakeMessage(short type,ByteArrayInputStream body)throws IOException{
            switch(type){
                case 2:step="ServerHello";break;
                case 11:step="Certificate";break;
                case 12:step="Server key exchange";break;
                case 13:step="CertificateRequest";break;
                case 14:step="ServerHelloDone";break;
                case 20:step="Finished";break;
                default:step="Handshake "+type;
            }
            super.handleHandshakeMessage(type,body);
            step="After "+step;
        }
    }
    private static final class DiagnosticClient extends Client {
        String reason;
        public void notifySelectedCipherSuite(int suite){
            super.notifySelectedCipherSuite(suite);
            cipher=suite==CipherSuite.TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256?"RSA":"ECDSA";
        }
        String cipher;
        DiagnosticClient(String host){super(host);}
        public void notifyAlertReceived(short level,short code){
            if(failure==null)failure="Peer "+AlertDescription.getText(code);
        }
        public void notifyAlertRaised(short level,short code,String message,Throwable cause){
            if(failure==null && level==AlertLevel.fatal){
                failure="Local "+AlertDescription.getText(code);
                if(cause!=null){
                    String name=cause.getClass().getName();
                    reason=("Failed to write record".equals(message)?"Write: ":"Read: ")+name.substring(name.lastIndexOf('.')+1);
                }
            }
        }
    }
    private volatile StreamConnection socket;
    private volatile boolean stopped;
    private volatile MailProtocol session;
    private InputStream input;
    private OutputStream output;
    private String owner;
    private int route;
    private final MailProtocol.Report log;
    public Probe(MailProtocol.Report report){log=report;}
    public void cancel(){
        stopped=true;
        new Thread(){public void run(){close();}}.start();
    }
    private void close(){
        session=null;
        StreamConnection s=socket;
        if(s!=null)try{s.close();}catch(Exception ignored){}
        if(input!=null)try{input.close();}catch(Exception ignored){}
        if(output!=null)try{output.close();}catch(Exception ignored){}
        socket=null;input=null;output=null;
    }
    private void check()throws IOException{if(stopped)throw new IOException("Cancelled");}
    private void connect(String address,int mode)throws IOException{
        for(int i=mode==1?2:0;i<(mode==0?2:3);i++){
            check();
            String suffix=i==2?";deviceside=true":i==0?";deviceside=true;interface=wifi":";interface=wifi";
            log.add(i==2?"Carrier TCP":i==0?"Direct Wi-Fi":"Wi-Fi");
            try{
                socket=(StreamConnection)Connector.open(address+suffix,Connector.READ_WRITE,true);
                return;
            }catch(IOException e){}catch(IllegalArgumentException e){}
        }
        throw new IOException("TCP unavailable");
    }
    public void run(int mode,int port,String user,String password){run(mode,port,user,password,null);}
    public void run(int mode,int port,String user,String password,MailTask job){
        MailProtocol existing=session;
        if(existing!=null){
            if(!stopped&&port==993&&owner.equals(user)&&route==mode){
                try{existing.mailbox(job);job.success=true;return;}
                catch(Exception lost){
                    close();
                    job.nextUid="";
                    if(job.change!=null){job.error="Refresh to check the change";return;}
                }
            }else close();
        }
        SessionRandom random;
        try{random=SessionRandom.get();}
        catch(Exception e){if(job!=null)job.error="Check card and boldmail.bin";log.add("Check card and boldmail.bin");return;}
        for(int i=0;i<3&&!stopped;i++){
            int current=i==0?993:i==1?465:587;
            if(port!=0&&port!=current)continue;
            String host=i==0?"imap.gmail.com":"smtp.gmail.com";
            boolean upgrade=i==2;
            String server=host+(i==0?":993":upgrade?":587":":465");
            DiagnosticClient client=new DiagnosticClient(host);
            Trace tls=null;
            InputStream in=null;
            OutputStream out=null;
            String stage="DNS / TCP";
            MailProtocol p=null;
            try{
                log.add(server);
                connect("socket://"+server,mode);
                check();
                stage="TCP streams";
                input=in=socket.openInputStream();
                output=out=socket.openOutputStream();
                if(upgrade){
                    log.add("TCP OK, checking STARTTLS");
                    p=new MailProtocol(in,out,log);
                    p.startTls();
                    p=null;
                    check();
                }
                stage="TLS 1.2";
                if(!upgrade)log.add("TCP OK, checking TLS");
                tls=new Trace(in,out,random);
                tls.connect(client);
                check();
                log.add("TLS 1.2 + certificate OK");
                stage=i==0?"IMAP":"SMTP";
                p=new MailProtocol(tls.getInputStream(),tls.getOutputStream(),log);
                if(i==0)p.imap(user,password,job);else p.smtp(upgrade,user,password,job);
                if(job!=null)job.success=true;
                if(i==0&&job!=null&&job.keep){owner=user;route=mode;session=p;}
                log.add(stage+(i==0?"":" "+(upgrade?"587":"465"))+" passed");
            }catch(SecurityException denied){log.add("Network permission denied");}
            catch(Exception e){
                if(!stopped){
                    if(job!=null)job.error=(p==null?stage:p.stage)+" failed";
                    if(tls!=null&&stage.equals("TLS 1.2")){
                        log.add("Port "+current+" / "+tls.step);
                        if(client.cipher!=null)log.add("Selected ECDHE-"+client.cipher);
                        if(client.reason!=null)log.add(client.reason);
                    }
                    String detail=client.failure;
                    if(detail==null&&stage.equals("TLS 1.2"))
                        detail=e instanceof EOFException?"EOF":e instanceof IOException?"I/O error":"Client exception";
                    log.add((p==null?stage:p.stage)+" failed"+(detail==null?"":" - "+detail));
                }
            }finally{
                if(stopped||session==null)close();
            }
        }
    }
}
