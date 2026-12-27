package javax.microedition.pim;
import java.util.*;
public class PIMList {
    public static boolean closed;
    public boolean isSupportedField(int field){return field!=Contact.FORMATTED_NAME;}
    public Enumeration items(){
        closed=false;
        Vector<Contact> rows=new Vector<>();
        for(int i=0;i<60;i++)rows.add(new Contact(i));
        return rows.elements();
    }
    public void close(){closed=true;}
}
