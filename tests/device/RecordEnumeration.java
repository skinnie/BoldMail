package javax.microedition.rms;
public class RecordEnumeration {
    private final java.util.Iterator<Integer> ids;
    RecordEnumeration(java.util.Iterator<Integer> i){ids=i;}
    public boolean hasNextElement(){return ids.hasNext();}
    public int nextRecordId(){return ids.next();}
    public void destroy(){}
}
