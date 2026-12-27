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
        String pt="Ol&aacute;! Forma&ccedil;&atilde;o, inscri&ccedil;&otilde;es e d&uacute;vidas. ESTRAT&Eacute;GICA";
        String correct="Olá! Formação, inscrições e dúvidas. ESTRATÉGICA";
        check(Message.preview("Content-Type: text/html; charset=UTF-8\r\n\r\n<p>"+pt+"</p>").equals(correct));
        check(Message.preview("Content-Type: text/plain\r\n\r\n"+pt).equals(correct));
        check(Message.preview("Content-Type: text/html\r\n\r\n&#xC7;&#227;o&nbsp;&amp; &euro; &#x1F60A;").equals("Ção & € \ud83d\ude0a"));
        check(Entities.decode("&amp;aacute; &lt;b&gt; &unknown; &#xD800; &#1114112;",true).equals("&aacute; <b> &unknown; &#xD800; &#1114112;"));
        check(Entities.decode("https://example.test/?a=1&b=2 &amp; A&B",false).equals("https://example.test/?a=1&b=2 &amp; A&B"));
        check(Message.preview("Content-Type: text/plain; charset=iso-8859-1\r\nContent-Transfer-Encoding: quoted-printable\r\n\r\nForma=E7=E3o").equals("Formação"));
        System.out.println("Portuguese HTML entities, plain alternatives and MIME encodings passed");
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
        String shape="((\"IMAGE\" \"PNG\" (\"NAME\" \"pic.png\") NIL NIL \"BASE64\" 4 NIL (\"ATTACHMENT\" (\"FILENAME\" \"pic.png\")))"+
            "((\"TEXT\" \"HTML\" NIL NIL NIL \"7BIT\" 10 1)(\"TEXT\" \"PLAIN\" (\"CHARSET\" \"UTF-8\") NIL NIL \"7BIT\" 6 1) \"ALTERNATIVE\") \"MIXED\")";
        MailTask small=new MailTask();small.read=first;small.selective=small.keep=true;small.limit=8192;
        String again="* 32 EXISTS\r\n* OK [UIDVALIDITY 22] stable\r\n";
        MailProtocol session=server(inbox+"* 32 FETCH (UID 32 BODYSTRUCTURE "+shape+")\r\nA4 OK done\r\n"+
            "* 32 FETCH (UID 32 BODY[2.2]<0> {6}\r\nhello!)\r\nA5 OK done\r\n"+
            again+"A6 OK ready\r\n* 32 FETCH (UID 32 BODY[1]<0> {4}\r\nQQBC)\r\nA7 OK done\r\n"+
            again+"A8 OK ready\r\nA9 OK done\r\n"+
            "* LIST (\\Noselect) \"/\" \"[Gmail]\"\r\n* LIST (\\Sent) \"/\" \"[Gmail]/Sent Mail\"\r\nA10 OK done\r\n");
        session.imap(account,pass,small);
        check(first.text.equals("hello!")&&!first.partial&&sent.toString().contains("BODY.PEEK[2.2]<0.8192>"));
        check(!sent.toString().contains("LOGOUT")&&!sent.toString().contains("PEEK[]"));
        Parts parts=new Parts(first.structure);
        MailTask download=new MailTask();download.read=first;download.download=(Parts.Part)parts.files.firstElement();
        session.mailbox(download);
        check(download.file[0]==65&&download.file[1]==0&&download.file[2]==66&&first.text.equals("hello!"));
        MailTask change=new MailTask();change.change=first;change.flag="+Seen";
        session.mailbox(change);check(sent.toString().contains("UID STORE 32 +FLAGS.SILENT (\\Seen)"));
        MailTask folders=new MailTask();folders.folders=true;session.mailbox(folders);
        check(folders.items.size()==1&&folders.items.firstElement().equals("[Gmail]/Sent Mail"));
        first.headers("From: a@b\r\nTo: Me <example@example.invalid>, a@b, \"Last, First\" <f@g>\r\nCc: f@g, h@i\r\n");
        check(first.replyAll(account).equals("f@g, h@i"));
        MailTask group=new MailTask();group.to="a@b, c@d";group.cc="c@d; e@f";group.bcc="hidden@b";
        group.subject="Test";group.body="body";group.fileName="pic.png";group.file=download.file;
        server(auth+"235 ok\r\n250 ok\r\n250 ok\r\n250 ok\r\n250 ok\r\n250 ok\r\n354 data\r\n250 sent\r\n").smtp(false,account,pass,group);
        wire=sent.toString();
        check(wire.contains("RCPT TO:<hidden@b>")&&!wire.substring(wire.indexOf("DATA\r\n")).contains("hidden@b"));
        check(wire.contains("Cc: e@f")&&wire.contains("multipart/mixed")&&wire.contains("QQBC\r\n--BoldMail_"));
        group.bcc="bad\r\nOther: foo@b";check(!new Recipients().parse(group));
        MailTask poll=new MailTask();poll.poll=true;poll.validity="22";poll.count=32;poll.nextUid="33";
        server(inbox.replace("* 32 EXISTS","* OK [UIDNEXT 33] predicted\r\n* 32 EXISTS")).imap(account,pass,poll);
        check(poll.unchanged&&!sent.toString().contains("FETCH"));
        MailTask start=new MailTask();start.read=first;start.limit=3;start.selective=true;
        server(inbox+"* 32 FETCH (UID 32 BODY[2.2]<0> {3}\r\nhel)\r\nA4 OK done\r\n").imap(account,pass,start);
        check(first.text.equals("hel")&&first.partial);
        start.limit=9;
        server(inbox+"* 32 FETCH (UID 32 BODY[2.2]<3> {3}\r\nlo!)\r\nA4 OK done\r\n").imap(account,pass,start);
        check(first.text.equals("hello!")&&!first.partial&&sent.toString().contains("BODY.PEEK[2.2]<3.6>"));
        change.move="Work Folder";
        server(inbox+"* CAPABILITY IMAP4rev1 MOVE\r\nA4 OK caps\r\nA5 OK moved\r\n").imap(account,pass,change);
        check(sent.toString().contains("UID MOVE 32 \"Work Folder\""));
        try{server(inbox+"* CAPABILITY IMAP4rev1\r\nA4 OK caps\r\n").imap(account,pass,change);throw new AssertionError();}
        catch(IOException expected){check(!sent.toString().contains("UID MOVE"));}
        System.out.println("IMAP and SMTP transcript tests passed");
    }
}
