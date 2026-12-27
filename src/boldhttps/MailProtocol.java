package boldhttps;
import java.io.*;
import org.bouncycastle.util.encoders.Base64;

public final class MailProtocol {
    public interface Report { void add(String line); }
    String stage="Greeting";
    private final InputStream in;
    private final OutputStream out;
    private final Report log;
    private int budget=196608, count=-1, tag;
    private MailTask task;
    private String validity="";
    private boolean plain;
    private String structure,source,nextUid;
    private int maximum;
    private boolean moveSupported;
    private String quote(String value)throws IOException{
        StringBuffer b=new StringBuffer("\"");
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(c<32||c>126)throw new IOException();
            if(c=='\\'||c=='"')b.append('\\');
            b.append(c);
        }
        return b.append('"').toString();
    }
    private String numeric(String s,String key)throws IOException{
        int pos=s.indexOf(key);
        if(pos<0)return "";
        int start=pos+key.length(),end=start;
        while(end<s.length()&&s.charAt(end)>='0'&&s.charAt(end)<='9')end++;
        if(end<=start||end-start>10)throw new IOException("Invalid ID");
        return s.substring(start,end);
    }

    MailProtocol(InputStream input,OutputStream output,Report report){
        in=input; out=output; log=report;
    }
    private int next()throws IOException{
        if(--budget<0)throw new IOException("Response too large");
        int b=in.read();
        if(b<0)throw new IOException("Connection closed");
        return b;
    }
    private String line()throws IOException{
        StringBuffer s=new StringBuffer();
        while(s.length()<32768){
            int b=next();
            if(b==10)return s.toString();
            if(b!=13)s.append((char)b);
        }
        throw new IOException("Long response");
    }
    private void send(String s)throws IOException{
        byte[] bytes=(s+"\r\n").getBytes("UTF-8");
        try{out.write(bytes);out.flush();}
        finally{for(int i=0;i<bytes.length;i++)bytes[i]=0;}
    }
    private void literal(String s)throws IOException{
        int size=Integer.parseInt(s.substring(s.lastIndexOf('{')+1,s.length()-1));
        if(size<0||size>(task.read==null?4096:maximum)||task.items.size()>=25)
            throw new IOException("Unexpected literal");
        byte[] bytes=new byte[size];
        for(int i=0;i<size;i++)bytes[i]=(byte)next();
        String attrs=(s+" "+line()).replace('(',' ').toUpperCase();
        String uid=numeric(attrs," UID ");
        if(uid.length()==0)throw new IOException("Missing UID");
        String raw=new String(bytes,"ISO-8859-1");
        if(task.read!=null){
            if(!uid.equals(task.read.uid))throw new IOException("Unexpected UID");
            source=raw;
        }else{
            Message item=new Message();
            item.uid=uid;item.validity=validity;
            item.unread=attrs.indexOf("\\SEEN")<0;
            item.flagged=attrs.indexOf("\\FLAGGED")>=0;
            item.headers(raw);
            int i=0;
            while(i<task.items.size()&&Long.parseLong(((Message)task.items.elementAt(i)).uid)>Long.parseLong(uid))i++;
            task.items.insertElementAt(item,i);
        }
    }
    private void command(String cmd,boolean fetch)throws IOException{
        String id="A"+(++tag);
        send(id+" "+cmd);
        while(true){
            String response=line(),s=response.toUpperCase();
            if(s.indexOf(" MOVE ")>=0||s.endsWith(" MOVE]")||s.endsWith(" MOVE"))moveSupported=true;
            if(task!=null&&task.folders&&s.startsWith("* LIST ")&&s.indexOf("\\NOSELECT")<0&&task.items.size()<256){
                int end=response.indexOf(") ");
                int begin=response.indexOf(' ',end+2)+1;
                if(end>0&&begin>0){
                    String name=response.substring(begin);
                    if(name.startsWith("\"")&&name.endsWith("\"")){
                        StringBuffer clean=new StringBuffer();
                        for(int j=1;j<name.length()-1;j++){
                            if(name.charAt(j)=='\\')j++;
                            clean.append(name.charAt(j));
                        }
                        name=clean.toString();
                    }
                    if(name.length()>0)task.items.addElement(name);
                }
            }
            int shape=s.indexOf("BODYSTRUCTURE ");
            if(shape>=0&&s.indexOf(" FETCH ")>0&&task!=null&&task.read!=null&&
               task.read.uid.equals(numeric(s.replace('(',' ')," UID ")))structure=response.substring(shape+14);
            if(s.startsWith(id+" OK ")||s.equals(id+" OK"))return;
            if(s.startsWith(id+" ")||s.startsWith("* BYE")||s.startsWith("+"))
                throw new IOException("Command rejected");
            if(s.startsWith("* OK [UIDNEXT "))nextUid=numeric(s,"[UIDNEXT ");
            if(s.startsWith("* OK [UIDVALIDITY "))validity=numeric(s,"[UIDVALIDITY ");
            if(s.startsWith("* ")&&s.endsWith(" EXISTS"))
                count=Integer.parseInt(s.substring(2,s.length()-7));
            if(s.endsWith("}")&&s.indexOf('{')>=0){
                if(!fetch||s.indexOf(" FETCH ")<0)throw new IOException("Unexpected data");
                literal(response);
            }
        }
    }
    void imap(String user,String password,MailTask job)throws IOException{
        task=job;
        if(!line().toUpperCase().startsWith("* OK "))throw new IOException("IMAP greeting");
        log.add("IMAP greeting OK");
        stage="IMAP capabilities";
        command("CAPABILITY",false);
        log.add("CAPABILITY OK");
        if(user!=null){
            if(!valid(user,password))throw new IOException("Check credentials");
            log.add("Signing in");
            stage="Sign-in";
            command("LOGIN \""+user+"\" \""+password+"\"",false);
            log.add("Signed in");
            mailbox(job);
            if(job.keep)return;
        }
        stage="IMAP logout";
        try{send("A9 LOGOUT");}catch(IOException ignored){}
    }
    void mailbox(MailTask job)throws IOException{
        task=job;
        count=-1;validity=nextUid="";budget=650000;
        task.items.removeAllElements();
        if(task.folders){
            stage="List folders";
            command("LIST \"\" \"*\"",false);
            return;
        }
        stage="Open folder";
        String box=task.folder.equals("INBOX")?"INBOX":quote(task.folder);
        command((task.change==null?"EXAMINE ":"SELECT ")+box,false);
        if(count<0||validity.length()==0)throw new IOException("Missing mailbox data");
        if(task.poll&&nextUid.length()>0&&nextUid.equals(task.nextUid)&&count==task.count&&validity.equals(task.validity)){
            task.unchanged=true;
            return;
        }
        task.count=count;task.validity=validity;task.nextUid=nextUid;
        Message m=task.change==null?task.read:task.change;
        if(m!=null){
            stage="Message changed, refresh folder";
            if(!validity.equals(m.validity))throw new IOException();
            if(task.change!=null){
                if(task.move.length()>0){
                    stage="Check MOVE support";
                    command("CAPABILITY",false);
                    if(!moveSupported)throw new IOException();
                    stage="Move";
                    command("UID MOVE "+m.uid+" "+quote(task.move),false);
                }else{
                    stage="Update flag";
                    String f=task.flag;
                    if(!f.equals("+Seen")&&!f.equals("-Seen")&&!f.equals("+Flagged")&&!f.equals("-Flagged"))throw new IOException();
                    command("UID STORE "+m.uid+" "+f.substring(0,1)+"FLAGS.SILENT (\\"+f.substring(1)+")",false);
                }
                return;
            }
            stage="Read message";
            structure=m.structure;
            Parts parts=null;
            if(task.selective&&task.download==null){
                if(structure.length()==0)command("UID FETCH "+m.uid+" (UID BODYSTRUCTURE)",false);
                if(structure.length()>0)try{parts=new Parts(structure);}catch(Exception bad){structure="";}
            }
            Parts.Part part=task.download!=null?task.download:parts==null?null:parts.text;
            if(parts!=null&&part==null){
                m.structure=structure;m.text="No readable text.";m.partial=false;return;
            }
            maximum=task.download==null?Math.min(196608,task.limit):393216;
            if(task.download!=null&&part.size>maximum)throw new IOException("File too large");
            source=null;
            String prefix=task.download==null&&m.partial&&m.prefix.length()<maximum?m.prefix:"";
            int offset=prefix.length();
            command("UID FETCH "+m.uid+" (UID BODY.PEEK["+(part==null?"":part.section)+"]<"+offset+"."+(maximum-offset)+">)",true);
            if(source==null)throw new IOException("Missing message");
            if(task.download!=null)task.file=part.binary(source);
            else{
                source=prefix+source;
                m.text=part==null?Message.preview(source):part.render(source);
                m.structure=structure;m.limit=maximum;
                m.partial=part==null?source.length()==maximum:source.length()<part.size;
                m.prefix=m.partial&&maximum<196608?source:"";
            }
            source=null;
        }else if(count>0){
            stage="Headers";
            if(task.offset>=count)task.offset=0;
            int last=count-task.offset;
            command("FETCH "+Math.max(1,last-24)+":"+last+
                " (UID FLAGS BODY.PEEK[HEADER.FIELDS (FROM TO CC SUBJECT DATE REPLY-TO MESSAGE-ID)]<0.4096>)",true);
            if(task.items.size()==0)throw new IOException("Missing headers");
        }
    }
    public static boolean valid(String user,String password){
        if(user.length()>254||user.indexOf('@')<1||user.indexOf('@')!=user.lastIndexOf('@')
           ||user.endsWith("@")||password.length()!=16)return false;
        for(int i=0;i<user.length()+16;i++){
            boolean mail=i<user.length();
            char c=mail?user.charAt(i):password.charAt(i-user.length());
            if(!(c>='a'&&c<='z'||c>='A'&&c<='Z'||c>='0'&&c<='9'||mail&&"@._+-".indexOf(c)>=0))return false;
        }
        return true;
    }
    private boolean expect(String code)throws IOException{
        boolean upgrade=false;
        for(;;){
            String s=line();
            if(s.length()<4||!s.startsWith(code)||(s.charAt(3)!='-'&&s.charAt(3)!=' '))
                throw new IOException("SMTP response");
            String caps=s.substring(4).trim().toUpperCase();
            if(code.equals("250")&&caps.startsWith("AUTH ")&&(caps+" ").indexOf(" PLAIN ")>=0)plain=true;
            if(s.substring(4).trim().toUpperCase().equals("STARTTLS"))upgrade=true;
            if(s.charAt(3)==' ')return upgrade;
        }
    }
    private void greeting()throws IOException{
        expect("220");
        log.add("SMTP greeting OK");
    }
    private boolean ehlo()throws IOException{
        stage="SMTP EHLO";
        send("EHLO boldmail.invalid");
        boolean upgrade=expect("250");
        log.add("SMTP EHLO OK");
        return upgrade;
    }
    void startTls()throws IOException{
        greeting();
        if(!ehlo()){
            stage="STARTTLS not advertised, upgrade";
            throw new IOException("No STARTTLS");
        }
        stage="STARTTLS request";
        send("STARTTLS");
        expect("220");
        log.add("STARTTLS accepted");
    }
    private String two(int value){return (value<10?"0":"")+value;}
    private String date(){
        java.util.Calendar c=java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("GMT"));
        int i=3*c.get(java.util.Calendar.MONTH);
        return two(c.get(java.util.Calendar.DAY_OF_MONTH))+" "+"JanFebMarAprMayJunJulAugSepOctNovDec".substring(i,i+3)+
            " "+c.get(java.util.Calendar.YEAR)+" "+two(c.get(java.util.Calendar.HOUR_OF_DAY))+":"+
            two(c.get(java.util.Calendar.MINUTE))+":"+two(c.get(java.util.Calendar.SECOND))+" +0000";
    }
    void smtp(boolean upgraded,String account,String password,MailTask job)throws IOException{
        if(!upgraded)greeting();
        plain=false;
        ehlo();
        if(job!=null){
            stage="SMTP authentication";
            Recipients recipients=new Recipients();
            if(!plain||!valid(account,password)||!recipients.parse(job)||job.body.length()==0||
                job.subject.length()>200||job.body.length()>16000)throw new IOException("Invalid submission");
            byte[] auth=("\0"+account+"\0"+password).getBytes("UTF-8");
            try{send("AUTH PLAIN "+Base64.toBase64String(auth));}
            finally{for(int i=0;i<auth.length;i++)auth[i]=0;}
            expect("235");
            stage="Sender";
            send("MAIL FROM:<"+account+">");expect("250");
            stage="Recipient";
            for(int r=0;r<recipients.all.size();r++){
                send("RCPT TO:<"+recipients.all.elementAt(r)+">");expect("250");
            }
            stage="Message submission";
            send("DATA");expect("354");
            send("Date: "+date());
            send("From: "+account);
            send("To: "+(recipients.to.length()>0?recipients.to:"undisclosed-recipients:;"));
            if(recipients.cc.length()>0)send("Cc: "+recipients.cc);
            if(job.high)send("X-Priority: 1");
            send("Subject: "+Message.encodedSubject(job.subject));
            String ref=job.reference;
            if(ref!=null&&ref.startsWith("<")&&ref.endsWith(">")&&Message.address(ref.substring(1,ref.length()-1))){
                send("In-Reply-To: "+ref);
                send("References: "+ref);
            }
            send("MIME-Version: 1.0");
            String boundary="BoldMail_"+System.currentTimeMillis();
            if(job.file!=null){
                send("Content-Type: multipart/mixed; boundary=\""+boundary+"\"\r\n");
                send("--"+boundary);
            }
            send("Content-Type: text/plain; charset=UTF-8");
            send("Content-Transfer-Encoding: base64\r\n");
            StringBuffer text=new StringBuffer();
            for(int i=0;i<job.body.length();i++){
                char c=job.body.charAt(i);
                if(c=='\r'&&i+1<job.body.length()&&job.body.charAt(i+1)=='\n')continue;
                if(c=='\n'||c=='\r')text.append("\r\n");else text.append(c);
            }
            String data=Base64.toBase64String(Utf8.encode(text.toString()));
            StringBuffer lines=new StringBuffer();
            for(int i=0;i<data.length();i+=76)
                lines.append(data.substring(i,Math.min(i+76,data.length()))).append("\r\n");
            if(job.file!=null){
                send(lines.toString()+"--"+boundary);
                send("Content-Type: application/octet-stream");
                send("Content-Disposition: attachment; filename="+quote(job.fileName));
                send("Content-Transfer-Encoding: base64\r\n");
                for(int pos=0;pos<job.file.length;pos+=5700){
                    byte[] block=new byte[Math.min(5700,job.file.length-pos)];
                    System.arraycopy(job.file,pos,block,0,block.length);
                    String encoded=Base64.toBase64String(block);
                    StringBuffer chunk=new StringBuffer();
                    for(int j=0;j<encoded.length();j+=76)chunk.append(encoded.substring(j,Math.min(j+76,encoded.length()))).append("\r\n");
                    out.write(chunk.toString().getBytes("UTF-8"));
                }
                lines=new StringBuffer("--"+boundary+"--\r\n");
            }
            job.uncertain=true;
            send(lines.toString()+".");
            expect("250");
            job.uncertain=false;
            job.success=true;
        }
        stage="SMTP quit";
        try{send("QUIT");}catch(IOException ignored){}
    }
}
