import boldhttps.*;
import java.util.Vector;
import net.rim.device.api.ui.*;
import net.rim.device.api.ui.container.*;
import net.rim.device.api.ui.component.*;

public final class BoldMail extends UiApplication {
    private static final String VERSION="0.0.4";
    private final Font font=Font.getDefault().derive(Font.PLAIN,Math.max(29,Math.min(36,Font.getDefault().getHeight())));
    private final String[] routes={"Wi-Fi only","Mobile data (2G/3G)","Auto (Wi-Fi first)"};
    private final Vector rows=new Vector();
    private final Home home=new Home();
    private int mode,cursor,first;
    private boolean report;
    private Probe active;

    public static void main(String[] args){new BoldMail().enterEventDispatcher();}
    private BoldMail(){reset();pushScreen(home);}
    private void reset(){
        if(active!=null)active.cancel();
        active=null;
        report=false;
        cursor=first=0;
        rows.removeAllElements();
        rows.addElement("Test connections\nIMAP and SMTP without signing in");
        rows.addElement("Check inbox\nCount and five latest headers");
        rows.addElement("Network\n"+routes[mode]);
        rows.addElement("Test SMTP 465 only");
        rows.addElement("Test SMTP 587 only");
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
        if(report){
            if(rows.size()>0)Dialog.alert((String)rows.elementAt(cursor));
        }else if(cursor==0)start(0,null,null);
        else if(cursor==1)pushScreen(new Login());
        else if(cursor==2){
            int next=(mode+1)%routes.length;
            if(next!=0&&Dialog.ask(Dialog.D_YES_NO,"Allow carrier data charges for "+routes[next]+"?")!=Dialog.YES)return;
            mode=next;
            rows.setElementAt("Network\n"+routes[mode],2);
            home.invalidate();
        }else if(cursor==3||cursor==4)start(cursor==3?465:587,null,null);
        else System.exit(0);
    }
    private final class Login extends MainScreen {
        private final EditField email=new EditField("Email: ","",254,EditField.FILTER_EMAIL);
        private final PasswordEditField secret=new PasswordEditField("App password: ","",24,0);
        Login(){
            setTitle("BoldMail / Check inbox");
            setFont(font);
            add(new LabelField("Use a test account. Enter a Google app password only. Nothing is saved."));
            add(email);add(secret);
            ButtonField go=new ButtonField("Check inbox",ButtonField.CONSUME_CLICK);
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
            start(993,emailText,pass.toString());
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
            if(report){listener=null;reset();}else System.exit(0);
            return true;
        }
        protected void makeMenu(Menu menu,int instance){
            menu.add(new MenuItem(report?"Details":"Select",10,1){public void run(){activateRow();}});
            menu.add(new MenuItem(active!=null?"Cancel":report?"Back":"Exit",20,2){public void run(){onClose();}});
        }
        protected boolean navigationMovement(int dx,int dy,int status,int time){
            if(dy!=0)move(dy<0?-1:1);
            return true;
        }
        protected boolean navigationClick(int status,int time){activateRow();return true;}
        protected boolean keyChar(char c,int status,int time){
            if(c=='\n'||c=='\r'||c==' ')activateRow();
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
                    if(down>=getHeight()-bar()){onClose();break;}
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
            if(font.getAdvance(s)>width){
                int len=0,n=font.getAdvance("...");
                while(len<s.length()&&(n+=font.getAdvance(s.charAt(len)))<=width)len++;
                s=s.substring(0,len)+"...";
            }
            g.setColor(color);g.drawText(s,13,y);
        }
        protected void paint(Graphics g){
            int h=getHeight(),w=getWidth(),b=bar(),n=rows.size();
            g.setFont(font);g.setColor(0x0c0d0f);g.fillRect(0,0,w,h);
            gradient(g,0,b,0x414347,0x151619);
            String right=report?(n==0?"":(cursor+1)+" / "+n):VERSION;
            int x=w-13-font.getAdvance(right);
            label(g,report?"BoldMail / Results":"BoldMail Probe",6,x-24,0xebedef);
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
                label(g,split<0?s:s.substring(0,split),y+6,w-26,focus?0xffffff:0xebedef);
                if(split>=0)label(g,s.substring(split+1),y+6+font.getHeight(),w-26,focus?0xffffff:0xbfc6ce);
                y+=rh;
                g.setColor(0x292b2d);g.drawLine(0,y-1,w-1,y-1);
            }
            gradient(g,h-b,b,0x333539,0x121315);
            String action=active!=null?"Cancel":report?"Back":"Exit";
            x=w-13-font.getAdvance(action);
            label(g,(active!=null?"Testing / ":"")+routes[mode],h-b+6,x-24,0xebedef);
            g.drawText(action,x,h-b+6);
        }
    }
}
