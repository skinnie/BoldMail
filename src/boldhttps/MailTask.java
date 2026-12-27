package boldhttps;
import java.util.Vector;

public final class MailTask {
    public final Vector items=new Vector();
    public int count,offset;
    public Message read;
    public String to,subject,body,reference;
    public boolean success,uncertain;
    public String error="Connection failed";
}
