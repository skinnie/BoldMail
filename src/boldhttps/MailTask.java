package boldhttps;
import java.util.Vector;

public final class MailTask {
    public final Vector items=new Vector();
    public int count,offset,limit=49152,record;
    public String folder="INBOX",validity="",cc="",bcc="",flag="",move="",fileName="",state="";
    public boolean folders,selective,keep,poll,high;
    public Parts.Part download;
    public byte[] file;
    public Message change;
    public String nextUid="";
    public boolean unchanged;
    public Message read;
    public String to,subject,body,reference;
    public boolean success,uncertain;
    public String error="Connection failed";
}
