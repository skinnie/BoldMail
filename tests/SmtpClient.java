import boldhttps.*;
public class SmtpClient implements MailProtocol.Report {
    private String result="";
    public void add(String line){System.err.println(line);result+=line+"\n";}
    public static void main(String[] args){
        SmtpClient client=new SmtpClient();
        int port=Integer.parseInt(args[0]);
        new Probe(client).run(0,port,null,null);
        if(client.result.indexOf(args[1])<0)throw new AssertionError(client.result);
    }
}
