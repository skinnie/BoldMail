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
        server(greeting).imap(null,null);
        check(sent.toString().equals("A1 CAPABILITY\r\nA9 LOGOUT\r\n"));
        String inbox=greeting+"A2 OK logged in\r\n* 32 EXISTS\r\nA3 OK [READ-ONLY] ready\r\n";
        String replies="";
        for(int i=28;i<=32;i++){
            String body="From: Person "+i+"\r\nSubject: A\r\n folded subject\r\n\r\n";
            replies+="* "+i+" FETCH (BODY[HEADER.FIELDS (FROM SUBJECT)]<0> {"+body.length()+"}\r\n"+body+")\r\n";
        }
        server(inbox+replies+"A4 OK done\r\n").imap(account,pass);
        check(log.contains("Inbox: 32")&&log.contains("Person 32\nA folded subject")&&!log.contains(pass));
        check(log.indexOf("Person 32")<log.indexOf("Person 28"));
        check(sent.toString().contains("EXAMINE INBOX")&&sent.toString().contains("FETCH 28:32 (BODY.PEEK"));
        server(inbox.replace("32 EXISTS","0 EXISTS")).imap(account,pass);
        check(!sent.toString().contains("FETCH"));
        try{server(greeting+"A2 NO rejected\r\n").imap(account,pass);throw new AssertionError();}
        catch(IOException expected){check(!sent.toString().contains("EXAMINE"));}
        try{server(inbox+"* 32 FETCH (BODY[] {4097}\r\n").imap(account,pass);throw new AssertionError();}
        catch(IOException expected){check(expected.getMessage().equals("Unexpected literal"));}
        check(!MailProtocol.valid("a@b\r\n",pass)&&!MailProtocol.valid(account,"short"));
        server("220 ready\r\n250-hello\r\n250 OK\r\n").smtp(false);
        check(sent.toString().equals("EHLO boldmail.invalid\r\nQUIT\r\n"));
        String hello="220 ready\r\n250-hello\r\n";
        server(hello+"250-STARTTLS\r\n250 SIZE 10\r\n220 go ahead\r\n").startTls();
        check(sent.toString().equals("EHLO boldmail.invalid\r\nSTARTTLS\r\n"));
        server("250-hello\r\n250 AUTH LOGIN\r\n").smtp(true);
        check(sent.toString().equals("EHLO boldmail.invalid\r\nQUIT\r\n"));
        try{server(hello+"250 NO-STARTTLS\r\n").startTls();throw new AssertionError();}
        catch(IOException expected){check(sent.toString().equals("EHLO boldmail.invalid\r\n"));}
        try{server(hello+"250 STARTTLS\r\n454 unavailable\r\n").startTls();throw new AssertionError();}
        catch(IOException expected){check(sent.toString().endsWith("STARTTLS\r\n"));}
        System.out.println("IMAP and SMTP transcript tests passed");
    }
}
