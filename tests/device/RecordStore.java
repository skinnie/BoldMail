package javax.microedition.rms;
public class RecordStore {
    static byte[] record;
    public static RecordStore openRecordStore(String name,boolean create){
        if(!"BoldMailPrefs1".equals(name))throw new AssertionError();
        return new RecordStore();
    }
    public int getNumRecords(){return record==null?0:1;}
    public byte[] getRecord(int id){return record;}
    public int addRecord(byte[] b,int pos,int size){record=b;return 1;}
    public void setRecord(int id,byte[] b,int pos,int size){record=b;}
    public void closeRecordStore(){}
}
