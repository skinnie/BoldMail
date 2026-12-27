package boldhttps;
import java.io.*;
import java.util.Vector;

public final class MailProtocol {
    public interface Report { void add(String line); }
    String stage="Greeting";
    private final InputStream in;
    private final OutputStream out;
    private final Report log;
    private int budget=65536, count=-1, tag;
    private final Vector messages=new Vector();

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
        while(s.length()<4096){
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
    private String field(String data,String name){
        String lower=data.toLowerCase();
        int i=lower.indexOf("\n"+name+":");
        if(i<0)return "";
        i+=name.length()+2;
        return data.substring(i,data.indexOf('\n',i)).trim();
    }
    private void literal(String s)throws IOException{
        int size=Integer.parseInt(s.substring(s.lastIndexOf('{')+1,s.length()-1));
        if(size<0||size>4096||messages.size()>=5)throw new IOException("Unexpected literal");
        byte[] bytes=new byte[size];
        for(int i=0;i<size;i++)bytes[i]=(byte)next();
        StringBuffer unfolded=new StringBuffer("\n");
        String raw=new String(bytes,"UTF-8");
        for(int i=0;i<raw.length();i++){
            char ch=raw.charAt(i);
            if(ch==13)continue;
            if(ch==10 && i+1<raw.length() && (raw.charAt(i+1)==' '||raw.charAt(i+1)==9))continue;
            unfolded.append(ch==10||ch>=32?ch:' ');
        }
        String header=unfolded.append('\n').toString();
        String from=field(header,"from"),subject=field(header,"subject");
        messages.insertElementAt((from.length()==0?"(Unknown sender)":from)+"\n"+
            (subject.length()==0?"(No subject)":subject),0);
    }
    private void command(String cmd,boolean fetch)throws IOException{
        String id="A"+(++tag);
        send(id+" "+cmd);
        while(true){
            String response=line(),s=response.toUpperCase();
            if(s.startsWith(id+" OK ")||s.equals(id+" OK"))return;
            if(s.startsWith(id+" ")||s.startsWith("* BYE")||s.startsWith("+"))
                throw new IOException("Command rejected");
            if(s.startsWith("* ")&&s.endsWith(" EXISTS"))
                count=Integer.parseInt(s.substring(2,s.length()-7));
            if(s.endsWith("}")&&s.indexOf('{')>=0){
                if(!fetch||s.indexOf(" FETCH ")<0)throw new IOException("Unexpected data");
                literal(response);
            }
        }
    }
    void imap(String user,String password)throws IOException{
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
            log.add("Opening inbox read-only");
            stage="Inbox";
            command("EXAMINE INBOX",false);
            if(count<0)throw new IOException("Missing count");
            log.add("Inbox: "+count+" messages");
            if(count>0){
                stage="Headers";
                command("FETCH "+Math.max(1,count-4)+":"+count+
                    " (BODY.PEEK[HEADER.FIELDS (FROM SUBJECT)]<0.4096>)",true);
                if(messages.size()==0)throw new IOException("Missing headers");
                for(int i=0;i<messages.size();i++)log.add((String)messages.elementAt(i));
            }
        }
        stage="IMAP logout";
        send("A9 LOGOUT");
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
    void smtp(boolean upgraded)throws IOException{
        if(!upgraded)greeting();
        ehlo();
        stage="SMTP quit";
        send("QUIT");
    }
}
