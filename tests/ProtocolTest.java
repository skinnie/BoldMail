package boldhttps;
import java.io.*;

public class ProtocolTest implements MailProtocol.Report {
    private String log="";
    private ByteArrayOutputStream sent;
    public void add(String line){log+=line+"|";}
    private MailProtocol server(String data)throws Exception{
        sent=new ByteArrayOutputStream();
        log="";
        return new MailProtocol(new ByteArrayInputStream(data.getBytes("UTF-8")),sent,this);
    }
    private static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{new ProtocolTest().test();}
    void test()throws Exception{
        String greeting="* OK ready\r\n* CAPABILITY IMAP4rev1\r\nA1 OK done\r\n";
        String account="example@example.invalid",pass="abcdefghijklmnop";
        server(greeting).imap(null,null,null);
        check(sent.toString().equals("A1 CAPABILITY\r\nA9 LOGOUT\r\n"));
        String inbox=greeting+"A2 OK logged in\r\n* 32 EXISTS\r\n* OK [UIDVALIDITY 22] stable\r\nA3 OK [READ-ONLY] ready\r\n";
        String replies="";
        for(int i=8;i<=32;i++){
            String body="From: Person "+i+"\r\nSubject: A\r\n folded subject\r\n\r\n";
            replies+="* "+i+" FETCH (UID "+i+" FLAGS ("+(i==32?"\\Flagged":i==31?"\\Seen":"")+") BODY[HEADER.FIELDS (FROM SUBJECT)]<0> {"+body.length()+"}\r\n"+body+")\r\n";
        }
        MailTask list=new MailTask();
        server(inbox+replies+"A4 OK done\r\n").imap(account,pass,list);
        Message first=(Message)list.items.firstElement();
        check(list.items.size()==25&&list.count==32&&first.uid.equals("32")&&first.unread&&first.flagged);
        Message second=(Message)list.items.elementAt(1);
        check(!second.flagged&&!second.unread);
        check(first.from.equals("Person 32")&&first.subject.equals("A folded subject"));
        check(!log.contains(pass)&&!log.contains("Person"));
        check(sent.toString().contains("EXAMINE INBOX")&&sent.toString().contains("FETCH 8:32 (UID FLAGS BODY.PEEK"));
        String raw="Content-Type: multipart/alternative; boundary=\"abc\"\r\n\r\n--abc\r\nContent-Type: text/html\r\n\r\n<p>HTML</p>\r\n--abc\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: quoted-printable\r\n\r\nOl=C3=A1\r\n--abc--\r\n";
        MailTask read=new MailTask();read.read=first;
        server(inbox+"* 32 FETCH (BODY[]<0> {"+raw.length()+"}\r\n"+raw+" UID 32)\r\nA4 OK done\r\n").imap(account,pass,read);
        check(first.text.equals("Olá")&&sent.toString().contains("UID FETCH 32 (UID BODY.PEEK[]"));
        check(Message.preview("Content-Type: text/html\r\n\r\n<script>bad</script><p>A &amp; B</p>").equals("A & B"));
        check(Message.preview("Content-Transfer-Encoding: base64\r\n\r\nSGVsbG8=").equals("Hello"));
        first.headers("From: Name <test@example.invalid>\r\nReply-To: other@example.invalid\r\nSubject: =?UTF-8?B?T2zDoQ==?=\r\nMessage-ID: <123@test.invalid>\r\n");
        check(first.reply.equals("other@example.invalid")&&first.subject.equals("Olá"));
        try{server(inbox.replace("VALIDITY 22","VALIDITY 23")).imap(account,pass,read);throw new AssertionError();}
        catch(IOException expected){check(!sent.toString().contains("UID FETCH"));}
        server(inbox.replace("32 EXISTS","0 EXISTS")).imap(account,pass,new MailTask());
        check(!sent.toString().contains("FETCH"));
        try{server(greeting+"A2 NO rejected\r\n").imap(account,pass,new MailTask());throw new AssertionError();}
        catch(IOException expected){check(!sent.toString().contains("EXAMINE"));}
        try{server(inbox+"* 32 FETCH (BODY[] {4097}\r\n").imap(account,pass,new MailTask());throw new AssertionError();}
        catch(IOException expected){check(expected.getMessage().equals("Unexpected literal"));}
        check(!MailProtocol.valid("a@b\r\n",pass)&&!MailProtocol.valid(account,"short"));
        server("220 ready\r\n250-hello\r\n250 OK\r\n").smtp(false,null,null,null);
        check(sent.toString().equals("EHLO boldmail.invalid\r\nQUIT\r\n"));
        String hello="220 ready\r\n250-hello\r\n";
        server(hello+"250-STARTTLS\r\n250 SIZE 10\r\n220 go ahead\r\n").startTls();
        check(sent.toString().equals("EHLO boldmail.invalid\r\nSTARTTLS\r\n"));
        server("250-hello\r\n250 AUTH LOGIN\r\n").smtp(true,null,null,null);
        check(sent.toString().equals("EHLO boldmail.invalid\r\nQUIT\r\n"));
        try{server(hello+"250 NO-STARTTLS\r\n").startTls();throw new AssertionError();}
        catch(IOException expected){check(sent.toString().equals("EHLO boldmail.invalid\r\n"));}
        try{server(hello+"250 STARTTLS\r\n454 unavailable\r\n").startTls();throw new AssertionError();}
        catch(IOException expected){check(sent.toString().endsWith("STARTTLS\r\n"));}
        MailTask draft=new MailTask();
        draft.to=first.reply;draft.reference=first.id;draft.subject="Olá";draft.body="Hello";
        String auth=hello+"250 AUTH LOGIN PLAIN\r\n";
        String submit=auth+"235 ok\r\n250 ok\r\n250 ok\r\n354 data\r\n";
        server(submit+"250 queued\r\n").smtp(false,account,pass,draft);
        String wire=sent.toString();
        check(draft.success&&!draft.uncertain&&wire.contains("AUTH PLAIN ")&&!wire.contains(pass));
        check(wire.contains("In-Reply-To: <123@test.invalid>")&&wire.contains("Subject: =?UTF-8?B?T2zDoQ==?="));
        check(wire.endsWith("SGVsbG8=\r\n.\r\nQUIT\r\n"));
        draft.success=false;
        try{server(auth+"535 denied\r\n").smtp(false,account,pass,draft);throw new AssertionError();}
        catch(IOException expected){check(!sent.toString().contains("MAIL FROM"));}
        try{server(submit).smtp(false,account,pass,draft);throw new AssertionError();}
        catch(IOException expected){check(draft.uncertain&&!draft.success);}
        draft.to="victim@example.invalid\r\nBcc: other";
        try{server(auth).smtp(false,account,pass,draft);throw new AssertionError();}
        catch(IOException expected){check(!sent.toString().contains("AUTH PLAIN"));}
        System.out.println("IMAP and SMTP transcript tests passed");
    }
}
