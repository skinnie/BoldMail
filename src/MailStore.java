import java.io.*;
import java.util.Vector;
import javax.microedition.rms.*;
import boldhttps.*;

// One private RMS record per draft or inbox snapshot. Never store credentials.
final class MailStore {
    static final String CACHE="BoldPages1",DRAFTS="BoldQueue1";
    private static void write(DataOutputStream out,String s)throws IOException{
        out.writeInt(s.length());
        for(int i=0;i<s.length();i+=16000)out.writeUTF(s.substring(i,Math.min(i+16000,s.length())));
    }
    private static String read(DataInputStream in)throws IOException{
        int n=in.readInt();
        if(n<0||n>250000)throw new IOException();
        StringBuffer s=new StringBuffer();
        while(s.length()<n){
            String chunk=in.readUTF();
            if(chunk.length()==0||s.length()+chunk.length()>n)throw new IOException();
            s.append(chunk);
        }
        return s.toString();
    }
    static synchronized void save(String owner,MailTask t,boolean page)throws Exception{
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(buf);
        out.writeUTF(owner);
        if(page){
            out.writeUTF(t.validity);out.writeInt(t.count);out.writeInt(t.items.size());
            for(int i=0;i<t.items.size();i++){
                Message m=(Message)t.items.elementAt(i);
                out.writeUTF(m.uid);out.writeUTF(m.from);out.writeUTF(m.reply);out.writeUTF(m.subject);
                out.writeUTF(m.date);out.writeUTF(m.id);out.writeUTF(m.recipients);
                out.writeBoolean(m.unread);out.writeBoolean(m.flagged);
                out.writeBoolean(m.partial);out.writeInt(m.limit);write(out,m.structure);write(out,m.text);
            }
            out.writeByte(1); // Previews already have HTML entities resolved.
        }else{
            out.writeUTF(t.state);out.writeUTF(t.to);out.writeUTF(t.cc);out.writeUTF(t.bcc);
            out.writeUTF(t.subject);out.writeUTF(t.reference==null?"":t.reference);write(out,t.body);
            out.writeBoolean(t.high);out.writeUTF(t.fileName);
            out.writeInt(t.file==null?-1:t.file.length);
            if(t.file!=null)out.write(t.file);
        }
        out.close();
        byte[] data=buf.toByteArray();
        RecordStore db=RecordStore.openRecordStore(page?CACHE:DRAFTS,true);
        try{
            int id=page?find(db,owner):t.record;
            if(id==0)id=db.addRecord(data,0,data.length);
            else db.setRecord(id,data,0,data.length);
            t.record=id;
        }finally{db.closeRecordStore();}
    }
    private static int find(RecordStore db,String owner)throws Exception{
        RecordEnumeration e=db.enumerateRecords(null,null,false);
        try{
            while(e.hasNextElement()){
                int id=e.nextRecordId();
                if(owner.equalsIgnoreCase(stream(db,id).readUTF()))return id;
            }
            return 0;
        }finally{e.destroy();}
    }
    private static DataInputStream stream(RecordStore db,int id)throws Exception{
        return new DataInputStream(new ByteArrayInputStream(db.getRecord(id)));
    }
    static Vector load(String owner,boolean page,boolean erase)throws Exception{
        return records(owner,page,erase,0);
    }
    static Vector index(String owner)throws Exception{return records(owner,false,false,-1);}
    static void restoreFile(String owner,MailTask t)throws Exception{
        if(t.fileName.length()>0)t.file=((MailTask)records(owner,false,false,t.record).firstElement()).file;
    }
    private static synchronized Vector records(String owner,boolean page,boolean erase,int only)throws Exception{
        Vector result=new Vector();
        RecordStore db=RecordStore.openRecordStore(page?CACHE:DRAFTS,true);
        try{
            RecordEnumeration e=db.enumerateRecords(null,null,false);
            try{
                while(e.hasNextElement()){
                    int id=e.nextRecordId();
                    if(only>0&&only!=id)continue;
                    DataInputStream in=stream(db,id);
                    if(!owner.equalsIgnoreCase(in.readUTF()))continue;
                    if(erase){db.deleteRecord(id);continue;}
                    MailTask t=new MailTask();t.record=id;
                    if(page){
                        t.validity=in.readUTF();t.count=in.readInt();int n=in.readInt();
                        for(int i=0;i<n;i++){
                            Message m=new Message();m.validity=t.validity;
                            m.uid=in.readUTF();m.from=in.readUTF();m.reply=in.readUTF();m.subject=in.readUTF();
                            m.date=in.readUTF();m.id=in.readUTF();m.recipients=in.readUTF();
                            m.unread=in.readBoolean();m.flagged=in.readBoolean();
                            m.partial=in.readBoolean();m.limit=in.readInt();m.structure=read(in);m.text=read(in);
                            t.items.addElement(m);
                        }
                        if(in.available()==0)for(int i=0;i<n;i++){
                            Message m=(Message)t.items.elementAt(i);
                            m.text=Entities.decode(m.text,false);
                        }
                    }else{
                        t.state=in.readUTF();t.to=in.readUTF();t.cc=in.readUTF();t.bcc=in.readUTF();
                        t.subject=in.readUTF();t.reference=in.readUTF();t.body=read(in);
                        t.high=in.readBoolean();t.fileName=in.readUTF();
                        int size=in.readInt();
                        if(size>262144)throw new IOException();
                        if(size>=0&&only!=-1){t.file=new byte[size];in.readFully(t.file);}
                    }
                    result.addElement(t);
                }
            }finally{e.destroy();}
        }finally{db.closeRecordStore();}
        return result;
    }
    static synchronized void remove(int id)throws Exception{
        RecordStore db=RecordStore.openRecordStore(DRAFTS,true);
        try{db.deleteRecord(id);}finally{db.closeRecordStore();}
    }
}
