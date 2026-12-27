package javax.microedition.rms;
import java.util.*;
public class RecordStore {
    static Map<String,RecordStore> stores=new HashMap<>();
    private final Map<Integer,byte[]> records=new LinkedHashMap<>();
    private int next=1;
    public static RecordStore openRecordStore(String name,boolean create){
        if(!stores.containsKey(name))stores.put(name,new RecordStore());
        return stores.get(name);
    }
    public int getNumRecords(){return records.size();}
    public byte[] getRecord(int id){return records.get(id);}
    public int addRecord(byte[] b,int pos,int size){setRecord(next,b,pos,size);return next++;}
    public void setRecord(int id,byte[] b,int pos,int size){records.put(id,Arrays.copyOfRange(b,pos,pos+size));}
    public void deleteRecord(int id){records.remove(id);}
    public RecordEnumeration enumerateRecords(Object filter,Object comparator,boolean keep){
        return new RecordEnumeration(new ArrayList<Integer>(records.keySet()).iterator());
    }
    public void closeRecordStore(){}
}
