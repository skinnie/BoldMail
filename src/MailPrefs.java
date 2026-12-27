import java.io.*;
import java.util.Vector;
import javax.microedition.rms.RecordStore;
import javax.microedition.io.Connector;
import javax.microedition.io.file.FileConnection;
import boldhttps.Message;

final class MailPrefs {
    boolean light,compact,card,labels=false,contacts=true;
    int mode,port=465,preview=0,interval,delay=1;
    boolean offline,notify,mark;
    String signature="",template="";
    final Vector accounts=new Vector();
    private static final String STORE="BoldMailPrefs1";
    String primary(){return accounts.size()==0?"":(String)accounts.firstElement();}
    void remember(String email){
        for(int i=accounts.size()-1;i>=0;i--)
            if(email.equalsIgnoreCase((String)accounts.elementAt(i)))accounts.removeElementAt(i);
        accounts.insertElementAt(email,0);
        if(accounts.size()>100)accounts.removeElementAt(100);
    }
    static int parseMinutes(String value){
        value=value.trim();
        int minutes=0;
        for(int i=0;i<value.length();i++){
            int digit=value.charAt(i)-'0';
            if(digit<0||digit>9)return -1;
            minutes=minutes*10+digit;
            if(minutes>9999)return -1;
        }
        return minutes;
    }
    void read()throws IOException{
        RecordStore db=null;
        try{
            db=RecordStore.openRecordStore(STORE,true);
            if(db.getNumRecords()==0)return;
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(db.getRecord(1)));
            int version=in.readUnsignedByte();
            if(version!=1&&version!=2)throw new IOException();
            light=in.readBoolean();compact=in.readBoolean();card=in.readBoolean();
            labels=in.readBoolean();contacts=in.readBoolean();
            int route=in.readUnsignedByte();
            if(route>2)throw new IOException();
            port=in.readBoolean()?587:465;
            int n=in.readInt();
            if(n<0||n>100)throw new IOException();
            for(int i=0;i<n;i++){
                String email=in.readUTF();
                if(Message.address(email))accounts.addElement(email);
            }
            mode=route;
            if(in.available()>0){
                preview=in.readUnsignedByte();
                if(version==1){
                    // 0.3.0 saved a menu index, not a minute count.
                    int choice=in.readUnsignedByte();
                    interval=choice==1?5:choice==2?15:choice==3?30:0;
                }else{
                    interval=in.readUnsignedShort();
                    if(interval>9999)interval=0;
                }
                delay=in.readUnsignedByte();
                offline=in.readBoolean();notify=in.readBoolean();mark=in.readBoolean();
                signature=in.readUTF();template=in.readUTF();
            }
        }catch(Exception e){throw new IOException("Cannot read settings");}
        finally{if(db!=null)try{db.closeRecordStore();}catch(Exception ignored){}}
    }
    boolean save(){
        RecordStore db=null;
        try{
            ByteArrayOutputStream buf=new ByteArrayOutputStream();
            DataOutputStream out=new DataOutputStream(buf);
            out.writeByte(2);
            out.writeBoolean(light);out.writeBoolean(compact);out.writeBoolean(card);
            out.writeBoolean(labels);out.writeBoolean(contacts);
            out.writeByte(mode);out.writeBoolean(port==587);
            out.writeInt(accounts.size());
            for(int i=0;i<accounts.size();i++)out.writeUTF((String)accounts.elementAt(i));
            out.writeByte(preview);out.writeShort(interval);out.writeByte(delay);
            out.writeBoolean(offline);out.writeBoolean(notify);out.writeBoolean(mark);
            out.writeUTF(signature);out.writeUTF(template);
            out.close();
            byte[] data=buf.toByteArray();
            db=RecordStore.openRecordStore(STORE,true);
            if(db.getNumRecords()==0)db.addRecord(data,0,data.length);
            else db.setRecord(1,data,0,data.length);
            return true;
        }catch(Exception e){return false;}
        finally{if(db!=null)try{db.closeRecordStore();}catch(Exception ignored){}}
    }
    String folder(){return card?"SDCard/BlackBerry/BoldMail/":"store/home/user/BoldMail/";}
    static void export(String folder,String name,String text)throws IOException{
        exportBytes(folder,name,boldhttps.Utf8.encode(text));
    }
    static void exportBytes(String folder,String name,byte[] bytes)throws IOException{
        FileConnection dir=(FileConnection)Connector.open("file:///"+folder,Connector.READ_WRITE);
        try{if(!dir.exists())dir.mkdir();}finally{dir.close();}
        FileConnection file=(FileConnection)Connector.open("file:///"+folder+name,Connector.READ_WRITE);
        boolean created=false,done=false;
        try{
            if(file.exists())throw new IOException();
            file.create();created=true;
            OutputStream out=file.openOutputStream();
            try{out.write(bytes);}finally{out.close();}
            done=true;
        }finally{
            if(created&&!done)try{file.delete();}catch(Exception ignored){}
            file.close();
        }
    }
}
