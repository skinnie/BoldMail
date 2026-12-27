import boldhttps.*;
import java.util.Vector;
import net.rim.device.api.ui.*;
import net.rim.device.api.ui.container.*;
import net.rim.device.api.ui.component.*;

public final class BoldMail extends UiApplication {
    private static final String VERSION="0.1.0";
    private final Font font=Font.getDefault().derive(Font.PLAIN,Math.max(29,Math.min(36,Font.getDefault().getHeight())));
    private final String[] routes={"Wi-Fi only","Mobile data (2G/3G)","Auto (Wi-Fi first)"};
    private final Vector rows=new Vector();
    private final Home home=new Home();
    private int mode,cursor,first;
    private boolean report;
    private Probe active;

    private String account,passcode,status="";
    private MailTask inbox;
    private boolean listing,sending;
    private int smtpPort=465;
    private Message selected(){
        return listing&&cursor<inbox.items.size()?(Message)inbox.items.elementAt(cursor):null;
    }
    private void list(MailTask page){
        listing=true;
        inbox=page;
        cursor=first=0;
        rows.removeAllElements();
        for(int i=0;i<page.items.size();i++){
            Message m=(Message)page.items.elementAt(i);
            String who=m.from;
            int angle=who.indexOf('<');
            if(angle>0)who=who.substring(0,angle).trim();
            rows.addElement((m.unread?"* ":"")+(who.length()==0?"Unknown sender":who)+"\n"+
                (m.subject.length()==0?"(No subject)":m.subject));
        }
        if(page.offset+25<page.count)rows.addElement("Older messages");
        if(page.offset>0)rows.addElement("Newer messages");
        if(rows.size()==0)rows.addElement("Inbox empty / Refresh");
        home.invalidate();
    }
    private void load(int offset){
        MailTask task=new MailTask();
        task.offset=Math.max(0,offset);
        work(task,null);
    }
    private void openMessage(){
        Message m=selected();
        if(m==null){
            load(inbox.count==0?0:inbox.offset+("Older messages".equals(rows.elementAt(cursor))?25:-25));
        }else if(m.text.length()>0)pushScreen(new Reader(m));
        else{
            MailTask task=new MailTask();
            task.read=m;
            work(task,null);
        }
    }
    private void work(final MailTask task,final Composer draft){
        if(active!=null)return;
        final boolean submit=draft!=null;
        sending=submit;
        final int port=submit?smtpPort:993,network=mode;
        final String username=account,password=passcode;
        status=submit?"Sending...":task.read!=null?"Opening message...":"Loading inbox...";
        final Probe job=new Probe(new MailProtocol.Report(){public void add(String s){}});
        active=job;
        home.invalidate();
        if(submit)draft.busy(true);
        new Thread(){public void run(){
            try{job.run(network,port,username,password,task);}
            finally{invokeLater(new Runnable(){public void run(){
                if(job!=active)return;
                active=null;sending=false;status="";
                if(submit)draft.busy(false);
                if(!task.success){
                    if(!listing&&!submit){account=null;passcode=null;}
                    Dialog.alert(task.uncertain?"Delivery uncertain. Check Sent in Gmail before retrying.":task.error);
                }else if(submit){
                    popScreen(draft);
                    Dialog.alert("Gmail accepted the message.");
                }else if(task.read!=null)pushScreen(new Reader(task.read));
                else list(task);
                home.invalidate();
            }});}
        }}.start();
    }
    private void compose(Message original){
        if(active==null&&account!=null)pushScreen(new Composer(original));
    }
    private final class Reader extends MainScreen {
        private final Message message;
        Reader(Message m){
            message=m;
            setFont(font);
            setTitle("BoldMail / Message");
            add(new LabelField(m.subject.length()==0?"(No subject)":m.subject));
            add(new LabelField(m.from+"\n"+m.date));
            add(new SeparatorField());
            add(new RichTextField(m.text,Field.READONLY|Field.FOCUSABLE){
                protected void paint(Graphics g){
                    g.setColor(0xebedef);
                    super.paint(g);
                }
                protected void paintBackground(Graphics g){
                    g.setColor(0x0c0d0f);
                    g.fillRect(0,0,getWidth(),getHeight());
                }
            });
            ButtonField reply=new ButtonField("Reply (R)",ButtonField.CONSUME_CLICK);
            reply.setChangeListener(new FieldChangeListener(){public void fieldChanged(Field f,int context){compose(message);}});
            add(reply);
            addMenuItem(new MenuItem("Reply (R)",10,1){public void run(){compose(message);}});
        }
        public boolean onClose(){message.text="";popScreen(this);return true;}
        protected boolean keyChar(char c,int status,int time){
            if(c=='r'||c=='R'){compose(message);return true;}
            return super.keyChar(c,status,time);
        }
    }
    private final class Composer extends MainScreen {
        private final EditField to,subject,body;
        private final String reference,original;
        Composer(Message m){
            setTitle(m==null?"BoldMail / Compose":"BoldMail / Reply");
            setFont(font);
            original=m==null?"":m.reply;
            reference=m==null?"":m.id;
            String title=m==null?"":m.subject;
            if(m!=null&&!title.toLowerCase().startsWith("re:"))title="Re: "+title;
            to=new EditField("To: ",original,254,EditField.FILTER_EMAIL);
            subject=new EditField("Subject: ",title.substring(0,Math.min(title.length(),200)),200,0);
            body=new EditField("Message: ","",16000,0);
            add(to);add(subject);add(new SeparatorField());add(body);
            ButtonField sendButton=new ButtonField("Send",ButtonField.CONSUME_CLICK);
            sendButton.setChangeListener(new FieldChangeListener(){public void fieldChanged(Field f,int context){submit();}});
            add(sendButton);
            addMenuItem(new MenuItem("Send",10,1){public void run(){submit();}});
            if(m!=null&&original.length()>0)body.setFocus();
        }
        private void busy(boolean value){
            to.setEditable(!value);subject.setEditable(!value);body.setEditable(!value);
            setTitle(value?"Sending...":"BoldMail / Compose");
        }
        private void submit(){
            if(active!=null)return;
            MailTask task=new MailTask();
            task.to=to.getText().trim();
            task.subject=subject.getText().trim();
            task.body=body.getText();
            if(original.equals(task.to))task.reference=reference;
            if(!Message.address(task.to)||task.body.trim().length()==0){
                Dialog.alert("Enter one email address and a message.");return;
            }
            if(Dialog.ask(Dialog.D_YES_NO,"Send to "+task.to+"?")==Dialog.YES)work(task,this);
        }
        public boolean onClose(){
            if(sending){
                if(Dialog.ask(Dialog.D_YES_NO,"Stop waiting? Gmail may already have accepted this message. Check Sent before retrying.")==Dialog.YES){
                    active.cancel();active=null;sending=false;status="";busy(false);home.invalidate();
                }
                return true;
            }
            if((body.getText().length()>0||subject.getText().length()>0)&&
                Dialog.ask(Dialog.D_YES_NO,"Discard this draft?")!=Dialog.YES)return true;
            popScreen(this);return true;
        }
    }
    public static void main(String[] args){new BoldMail().enterEventDispatcher();}
    private BoldMail(){reset();pushScreen(home);}
    private void reset(){
        if(active!=null)active.cancel();
        active=null;
        report=listing=false;account=passcode=null;inbox=null;status="";
        cursor=first=0;
        rows.removeAllElements();
        rows.addElement("Open inbox\nSign in with a Gmail app password");
        rows.addElement("Test connections\nIMAP and SMTP without signing in");
        rows.addElement("Network\n"+routes[mode]);
        rows.addElement("Outgoing mail / SMTP "+smtpPort);
        rows.addElement("Exit");
        home.invalidate();
    }
    private void start(final int port,final String user,final String password){
        report=true;
        rows.removeAllElements();
        cursor=first=0;
        final int network=mode;
        listener=new MailProtocol.Report(){
            public void add(final String s){
                final MailProtocol.Report source=this;
                invokeLater(new Runnable(){public void run(){
                    if(listener!=source)return;
                    rows.addElement(s);
                    cursor=rows.size()-1;
                    home.invalidate();
                }});
            }

        };
        final Probe job=new Probe(listener);
        active=job;
        home.invalidate();
        new Thread(){public void run(){
            try{job.run(network,port,user,password);}
            finally{invokeLater(new Runnable(){public void run(){
                if(active==job){active=null;listener=null;home.invalidate();}
            }});}
        }}.start();
    }
    private MailProtocol.Report listener;
    private void activateRow(){
        if(active!=null&&!report)return;
        if(listing){openMessage();return;}
        if(report){
            if(rows.size()>0)Dialog.alert((String)rows.elementAt(cursor));
        }else if(cursor==1)start(0,null,null);
        else if(cursor==0)pushScreen(new Login());
        else if(cursor==2){
            int next=(mode+1)%routes.length;
            if(next!=0&&Dialog.ask(Dialog.D_YES_NO,"Allow carrier data charges for "+routes[next]+"?")!=Dialog.YES)return;
            mode=next;
            rows.setElementAt("Network\n"+routes[mode],2);
            home.invalidate();
        }else if(cursor==3){
            smtpPort=smtpPort==465?587:465;
            rows.setElementAt("Outgoing mail / SMTP "+smtpPort,3);
            home.invalidate();
        }
        else System.exit(0);
    }
    private final class Login extends MainScreen {
        private final EditField email=new EditField("Email: ","",254,EditField.FILTER_EMAIL);
        private final PasswordEditField secret=new PasswordEditField("App password: ","",24,0);
        Login(){
            setTitle("BoldMail / Open inbox");
            setFont(font);
            add(new LabelField("Use a Google app password. Sign out to clear this session."));
            add(email);add(secret);
            ButtonField go=new ButtonField("Open inbox",ButtonField.CONSUME_CLICK);
            go.setChangeListener(new FieldChangeListener(){public void fieldChanged(Field f,int context){submit();}});
            add(go);
        }
        private void submit(){
            String emailText=email.getText().trim(),value=secret.getText();
            StringBuffer pass=new StringBuffer();
            for(int i=0;i<value.length();i++)if(value.charAt(i)!=' ')pass.append(value.charAt(i));
            if(!MailProtocol.valid(emailText,pass.toString())){
                Dialog.alert("Enter an email address and a 16-character app password.");return;
            }
            onClose();
            account=emailText;passcode=pass.toString();load(0);
        }
        public boolean onClose(){secret.setText("");popScreen(this);return true;}
        protected boolean keyChar(char c,int status,int time){
            if(c=='\n'||c=='\r'){if(email.isFocus())secret.setFocus();else submit();return true;}
            return super.keyChar(c,status,time);
        }
    }
    private final class Home extends FullScreen {
        Home(){super(DEFAULT_MENU|DEFAULT_CLOSE);}
        private int down,last;
        private boolean drag;
        private int bar(){return font.getHeight()+12;}
        private int height(int index){return ((String)rows.elementAt(index)).indexOf('\n')<0?bar():bar()+font.getHeight();}
        private void move(int delta){
            cursor=Math.max(0,Math.min(rows.size()-1,cursor+delta));
            invalidate();
        }
        public boolean onClose(){
            if(active!=null&&!report){
                active.cancel();active=null;status="";
                if(!listing)reset();else invalidate();
            }else if(report||listing){listener=null;reset();}else System.exit(0);
            return true;
        }
        protected void makeMenu(Menu menu,int instance){
            if(listing&&active==null){
                menu.add(new MenuItem("Compose (C)",11,2){public void run(){compose(null);}});
                if(selected()!=null)menu.add(new MenuItem("Reply (R)",12,3){public void run(){compose(selected());}});
                menu.add(new MenuItem("Refresh (F)",13,4){public void run(){load(0);}});
            }else if(!report&&active==null){
                menu.add(new MenuItem("Test SMTP 465 only",13,4){public void run(){start(465,null,null);}});
                menu.add(new MenuItem("Test SMTP 587 only",14,5){public void run(){start(587,null,null);}});
            }
            if(active==null)menu.add(new MenuItem(report?"Details":"Select",10,1){public void run(){activateRow();}});
            menu.add(new MenuItem(active!=null?"Cancel":listing?"Sign out":report?"Back":"Exit",20,2){public void run(){onClose();}});
        }
        protected boolean navigationMovement(int dx,int dy,int status,int time){
            if(dy!=0)move(dy<0?-1:1);
            return true;
        }
        protected boolean navigationClick(int status,int time){activateRow();return true;}
        protected boolean keyChar(char c,int status,int time){
            if(listing&&active==null&&(c=='c'||c=='C'))compose(null);
            else if(listing&&active==null&&(c=='f'||c=='F'))load(0);
            else if(selected()!=null&&(c=='r'||c=='R'))compose(selected());
            else if(c=='\n'||c=='\r'||c==' ')activateRow();
            else if(c=='t'||c=='T')move(-rows.size());
            else if(c=='b'||c=='B')move(rows.size());
            else return super.keyChar(c,status,time);
            return true;
        }
        protected boolean touchEvent(TouchEvent event){
            int y=event.getY(1);
            switch(event.getEvent()){
                case TouchEvent.DOWN:down=last=y;drag=false;break;
                case TouchEvent.MOVE:
                    if(y>=0&&Math.abs(last-y)>bar()/2){drag=true;move(y<last?1:-1);last=y;}
                    break;
                case TouchEvent.UP:
                    if(drag||down<bar())break;
                    if(down>=getHeight()-bar()){
                        int x=event.getX(1);
                        if(x>=getWidth()-font.getAdvance("Sign out")-30)onClose();
                        else if(listing&&active==null&&x>=0){
                            if(x<font.getAdvance("C Compose  ")+12)compose(null);
                            else if(x<font.getAdvance("C Compose   R Reply  ")+12){if(selected()!=null)compose(selected());}
                            else load(0);
                        }
                        break;
                    }
                    int top=bar();
                    for(int i=first;i<rows.size();i++){
                        top+=height(i);
                        if(down<top){cursor=i;invalidate();activateRow();break;}
                    }
                    break;
                default:return super.touchEvent(event);
            }
            return true;
        }
        private void gradient(Graphics g,int y,int h,int a,int b){
            for(int i=0;i<h;i++){
                int color=0;
                for(int shift=0;shift<24;shift+=8)
                    color|=((((a>>shift)&255)*(h-1-i)+((b>>shift)&255)*i)/(h-1))<<shift;
                g.setColor(color);g.drawLine(0,y+i,getWidth()-1,y+i);
            }
        }
        private void label(Graphics g,String s,int y,int width,int color){
            label(g,s,13,y,width,color);
        }
        private void label(Graphics g,String s,int x,int y,int width,int color){
            if(font.getAdvance(s)>width){
                int len=0,n=font.getAdvance("...");
                while(len<s.length()&&(n+=font.getAdvance(s.charAt(len)))<=width)len++;
                s=s.substring(0,len)+"...";
            }
            g.setColor(color);g.drawText(s,x,y);
        }
        protected void paint(Graphics g){
            int h=getHeight(),w=getWidth(),b=bar(),n=rows.size();
            g.setFont(font);g.setColor(0x0c0d0f);g.fillRect(0,0,w,h);
            gradient(g,0,b,0x414347,0x151619);
            String right=listing?""+inbox.count:report?(n==0?"":(cursor+1)+" / "+n):VERSION;
            int x=w-13-font.getAdvance(right);
            label(g,listing?"BoldMail / Inbox":report?"BoldMail / Results":"BoldMail",6,x-24,0xebedef);
            g.setColor(0xc3c8ce);g.drawText(right,x,6);
            first=Math.min(first,cursor);
            int used=0;
            for(int i=first;i<=cursor&&i<n;i++)used+=height(i);
            while(used>h-2*b&&first<cursor)used-=height(first++);
            int y=b;
            for(int i=first;i<n&&y<h-b;i++){
                boolean focus=i==cursor;
                int rh=height(i);
                if(focus){
                    gradient(g,y,rh,0x167ed1,0x004689);
                    g.setColor(0x67b9ff);g.drawLine(0,y,w-1,y);
                }
                String s=(String)rows.elementAt(i);
                int split=s.indexOf('\n');
                int available=w-26;
                if(listing&&i<inbox.items.size()){
                    String date=((Message)inbox.items.elementAt(i)).date;
                    int comma=date.indexOf(',');
                    if(comma>=0)date=date.substring(comma+1).trim();
                    int space=date.indexOf(' ');
                    if(space>0&&space<=2&&date.length()>=space+4){
                        date=date.substring(0,space+4);
                        int width=font.getAdvance(date);
                        label(g,date,w-13-width,y+6,width,focus?0xffffff:0xbfc6ce);
                        available-=width+16;
                    }
                }
                label(g,split<0?s:s.substring(0,split),y+6,available,focus?0xffffff:0xebedef);
                if(split>=0)label(g,s.substring(split+1),y+6+font.getHeight(),w-26,focus?0xffffff:0xbfc6ce);
                y+=rh;
                g.setColor(0x292b2d);g.drawLine(0,y-1,w-1,y-1);
            }
            gradient(g,h-b,b,0x333539,0x121315);
            String action=active!=null?"Cancel":listing?"Sign out":report?"Back":"Exit";
            x=w-13-font.getAdvance(action);
            label(g,status.length()>0?status:listing?"C Compose   R Reply   F Refresh":(active!=null?"Testing / ":"")+routes[mode],h-b+6,x-24,0xebedef);
            g.drawText(action,x,h-b+6);
        }
    }
}
