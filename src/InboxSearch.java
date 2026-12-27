import boldhttps.MailTask;
import boldhttps.Message;

// Work on the already fetched page, preserving its original UID and folder state.
final class InboxSearch {
    static MailTask filter(MailTask page,String text,int kind){
        MailTask result=new MailTask();
        String needle=text.trim().toLowerCase();
        for(int i=0;i<page.items.size();i++){
            Message m=(Message)page.items.elementAt(i);
            if(kind==1&&!m.unread||kind==2&&!m.flagged)continue;
            if(needle.length()>0&&m.from.toLowerCase().indexOf(needle)<0&&
               m.subject.toLowerCase().indexOf(needle)<0)continue;
            result.items.addElement(m);
        }
        result.count=result.items.size();
        return result;
    }
}
