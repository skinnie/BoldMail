import boldhttps.*;
import java.util.Vector;

final class MailCache {
    private final Vector pages=new Vector(),recent=new Vector();
    void clear(){pages.removeAllElements();recent.removeAllElements();}
    MailTask page(String folder,int offset){
        for(int i=0;i<pages.size();i++){
            MailTask t=(MailTask)pages.elementAt(i);
            if(t.folder.equals(folder)&&t.offset==offset)return t;
        }
        return null;
    }
    void put(MailTask page){
        for(int i=pages.size()-1;i>=0;i--){
            MailTask old=(MailTask)pages.elementAt(i);
            if(!old.folder.equals(page.folder))continue;
            boolean same=page.validity.equals(old.validity);
            if(same)for(int j=0;j<page.items.size();j++){
                Message m=(Message)page.items.elementAt(j);
                for(int k=0;k<old.items.size();k++){
                    Message prev=(Message)old.items.elementAt(k);
                    if(prev.uid.equals(m.uid)&&prev.text.length()>0){
                        m.text=prev.text;m.prefix=prev.prefix;m.structure=prev.structure;m.partial=prev.partial;m.limit=prev.limit;
                    }
                }
            }
            if(!same||old.count!=page.count||old.offset==page.offset){
                pages.removeElementAt(i);
                for(int j=0;j<old.items.size();j++)recent.removeElement(old.items.elementAt(j));
            }
        }
        pages.insertElementAt(page,0);
        if(pages.size()>4){
            MailTask evicted=(MailTask)pages.elementAt(4);
            for(int j=0;j<evicted.items.size();j++)recent.removeElement(evicted.items.elementAt(j));
            pages.removeElementAt(4);
        }
        for(int i=page.items.size()-1;i>=0;i--)touch((Message)page.items.elementAt(i));
    }
    void touch(Message m){
        if(m.text.length()==0)return;
        recent.removeElement(m);recent.insertElementAt(m,0);
        int chars=0;
        for(int i=0;i<recent.size();i++){
            Message old=(Message)recent.elementAt(i);
            chars+=old.text.length()+old.structure.length()+old.prefix.length();
            if(chars>245760){
                old.text=old.structure=old.prefix="";
                recent.removeElementAt(i--);
            }
        }
    }
}
