package boldhttps;
import java.util.Vector;

public final class Recipients {
    public final Vector all=new Vector();
    public String to,cc;
    public boolean parse(MailTask task){
        all.removeAllElements();
        to=add(task.to,false);cc=add(task.cc,false);
        return to!=null&&cc!=null&&add(task.bcc,false)!=null&&all.size()>0&&all.size()<=30;
    }
    public String add(String s,boolean header){
        if(s==null)return null;
        StringBuffer out=new StringBuffer();
        boolean quote=false;
        int start=0;
        for(int i=0;i<=s.length();i++){
            char c=i==s.length()?',':s.charAt(i);
            if(c=='"'&&header)quote=!quote;
            if(quote||c!=','&&c!=';')continue;
            String address=s.substring(start,i).trim();
            start=i+1;
            if(address.length()==0)continue;
            if(header)address=Message.mailbox(address);
            if(!Message.address(address)){if(header)continue;return null;}
            boolean duplicate=false;
            for(int j=0;j<all.size();j++)if(address.equalsIgnoreCase((String)all.elementAt(j)))duplicate=true;
            if(duplicate)continue;
            all.addElement(address);
            if(out.length()>0)out.append(header?", ":",\r\n ");
            out.append(address);
        }
        return out.toString();
    }
}
