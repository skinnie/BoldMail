import boldhttps.*;
public class SmtpClient implements MailProtocol.Report {
    private String result="";
    public void add(String line){System.err.println(line);result+=line+"\n";}
    public static void main(String[] args){
        SmtpClient client=new SmtpClient();
        int port=Integer.parseInt(args[0]);
        Probe probe=new Probe(client);
        if(args.length>2){
            MailTask draft=new MailTask();
            draft.to="recipient@example.invalid";
            draft.subject="Test";draft.body="A local test";
            probe.run(0,port,"sender@example.invalid","abcdefghijklmnop",draft);
            if(!draft.success||draft.uncertain)throw new AssertionError("Submission failed");
        }else probe.run(0,port,null,null);
        if(client.result.indexOf(args[1])<0)throw new AssertionError(client.result);
    }
}
