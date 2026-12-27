package boldhttps;
import java.io.*;
import java.util.Vector;
import org.bouncycastle.util.encoders.Base64;

// Bounded parser for IMAP BODYSTRUCTURE lists, quoted strings, NIL and atoms.
public final class Parts {
    public final Vector files=new Vector();
    public Part text;
    public static final class Part {
        public String section,type,encoding,charset,name;
        public int size;
        public String render(String raw)throws IOException{
            return Message.preview("Content-Type: "+type+"; charset="+charset+"\r\nContent-Transfer-Encoding: "+encoding+"\r\n\r\n"+raw);
        }
        byte[] binary(String raw)throws IOException{
            if(raw.length()!=size)throw new IOException("Incomplete file");
            if(encoding.equals("base64"))return Base64.decode(raw);
            if(encoding.equals("quoted-printable"))return Message.decode(raw,"ISO-8859-1",encoding).getBytes("ISO-8859-1");
            if(!encoding.equals("7bit")&&!encoding.equals("8bit")&&!encoding.equals("binary"))throw new IOException();
            return raw.getBytes("ISO-8859-1");
        }
    }
    private String data;
    private int pos,nodes;
    public Parts(String s)throws IOException{
        data=s;
        walk((Vector)value(0),"");
        data=null;
    }
    private void spaces(){while(pos<data.length()&&data.charAt(pos)==' ')pos++;}
    private Object value(int depth)throws IOException{
        if(depth>20||++nodes>1500)throw new IOException();
        spaces();
        char c=data.charAt(pos++);
        if(c=='('){
            Vector list=new Vector();
            spaces();
            while(data.charAt(pos)!=')'){list.addElement(value(depth+1));spaces();}
            pos++;
            return list;
        }
        if(c=='"'){
            StringBuffer v=new StringBuffer();
            while((c=data.charAt(pos++))!='"')v.append(c=='\\'?data.charAt(pos++):c);
            return v.toString();
        }
        if(c=='{'||c==')')throw new IOException();
        int a=pos-1;
        while(pos<data.length()&&" ()".indexOf(data.charAt(pos))<0)pos++;
        String v=data.substring(a,pos);
        return v.equalsIgnoreCase("NIL")?"":v;
    }
    private String str(Vector v,int n){
        return v!=null&&v.size()>n&&v.elementAt(n) instanceof String?(String)v.elementAt(n):"";
    }
    private Vector list(Vector v,int n){
        return v!=null&&v.size()>n&&v.elementAt(n) instanceof Vector?(Vector)v.elementAt(n):null;
    }
    private String parameter(Vector v,String key){
        if(v!=null)for(int i=0;i+1<v.size();i+=2)if(str(v,i).equalsIgnoreCase(key))return str(v,i+1);
        return "";
    }
    private void walk(Vector v,String path)throws IOException{
        if(list(v,0)!=null){
            for(int i=0;list(v,i)!=null;i++)walk(list(v,i),path+(path.length()>0?".":"")+(i+1));
            return;
        }
        Part p=new Part();
        p.section=path.length()==0?"1":path;
        p.type=(str(v,0)+"/"+str(v,1)).toLowerCase();
        p.size=Integer.parseInt(str(v,6));
        if(p.size<0)throw new IOException();
        p.encoding=str(v,5).toLowerCase();
        p.charset=parameter(list(v,2),"charset");
        Vector disposition=list(v,p.type.startsWith("text/")?9:p.type.equals("message/rfc822")?11:8);
        p.name=parameter(list(disposition,1),"filename");
        if(p.name.length()==0)p.name=parameter(list(v,2),"name");
        if(p.name.length()==0&&!str(disposition,0).equalsIgnoreCase("attachment")&&
            (p.type.equals("text/plain")||p.type.equals("text/html"))){
            if(text==null||text.type.equals("text/html"))text=p;
        }else{
            p.name=p.name.length()==0?"part-"+p.section+".bin":Message.words(p.name);
            files.addElement(p);
        }
    }
}
