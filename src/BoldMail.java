import boldhttps.*;
import java.util.Vector;
import net.rim.device.api.ui.*;
import net.rim.device.api.ui.container.*;
import net.rim.device.api.ui.component.*;

public final class BoldMail extends UiApplication {
    private static final String VERSION="0.2.1";
    private final Font font=Font.getDefault().derive(Font.PLAIN,Math.max(21,Math.min(24,Font.getDefault().getHeight())));
    private final String[] routes={"Wi-Fi only","Mobile data (2G/3G)","Auto (Wi-Fi first)"};
    private final Vector rows=new Vector();
    private final Home home=new Home();
    private final MailPrefs prefs=new MailPrefs();
    private int cursor,first,tool=-1;
    private static final String[] ACTIONS={"Compose","Reply","Forward"};
    private String showText(String raw){return Emoji.display(raw,prefs.labels);}
    private void savePrefs(){if(!prefs.save())Dialog.alert("Settings could not be saved.");}
    private int bg(){return prefs.light?0xf4f6f7:0x0c0d0f;}
    private int ink(){return prefs.light?0x0e151b:0xebedef;}
    private int dim(){return prefs.light?0x52616c:0xbfc6ce;}
    private int edge(){return prefs.light?0xd9dfe4:0x292b2d;}
    private boolean report;
    private Probe active;

    private String account,passcode,status="";
    private MailTask inbox,unfiltered;
    private int priorCursor,priorFirst;
    private void clearSearch(){
        if(unfiltered==null)return;
        list(unfiltered);
        unfiltered=null;cursor=priorCursor;first=priorFirst;
    }
    private final class Find extends MainScreen {
        private final EditField query=new EditField("From or subject: ","",100,TextField.NO_NEWLINE);
        private final ObjectChoiceField kind=new ObjectChoiceField("Show: ",new String[]{"All","Unread","Starred"},0);
        Find(){
            setTitle("Find on this page");setFont(font);
            add(query);add(kind);
            add(button("Find",new Runnable(){public void run(){findMatches();}}));
        }
        private void findMatches(){
            MailTask matches=InboxSearch.filter(unfiltered==null?inbox:unfiltered,query.getText(),kind.getSelectedIndex());
            if(matches.count==0){Dialog.alert("No matches on this page.");return;}
            if(unfiltered==null){unfiltered=inbox;priorCursor=cursor;priorFirst=first;}
            popScreen(this);list(matches);
        }
        public boolean onClose(){popScreen(this);return true;}
        protected boolean keyChar(char c,int flags,int time){
            if(query.isFocus()&&(c=='\n'||c=='\r')){findMatches();return true;}
            return super.keyChar(c,flags,time);
        }
    }
    private Stamp[] stamps;
    private boolean listing,sending;
    private boolean forwardAfterLoad;
    private Message selected(){
        return listing&&cursor<inbox.items.size()?(Message)inbox.items.elementAt(cursor):null;
    }
    private void list(MailTask page){
        listing=true;
        inbox=page;
        stamps=new Stamp[page.items.size()];
        cursor=first=0;tool=-1;
        rows.removeAllElements();
        for(int i=0;i<page.items.size();i++){
            Message m=(Message)page.items.elementAt(i);
            stamps[i]=new Stamp(m.date);
            String who=showText(m.from);
            int angle=who.indexOf('<');
            if(angle>0)who=who.substring(0,angle).trim();
            rows.addElement((who.length()==0?"Unknown sender":who)+"\n"+
                (m.subject.length()==0?"(No subject)":showText(m.subject)));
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
    private void action(int n){
        if(!listing||active!=null)return;
        Message item=selected();
        if(n==0)compose(null);
        else if(item==null)Dialog.alert("Select a message first.");
        else if(n==1)compose(item);
        else openMessage(true);
    }
    private void openMessage(boolean forward){
        forwardAfterLoad=forward;
        Message m=selected();
        if(m==null){
            load(inbox.count==0?0:inbox.offset+("Older messages".equals(rows.elementAt(cursor))?25:-25));
        }else if(m.text.length()>0)displayMessage(m);
        else{
            MailTask task=new MailTask();
            task.read=m;
            work(task,null);
        }
    }
    private void displayMessage(Message m){
        if(forwardAfterLoad){
            forwardAfterLoad=false;
            pushScreen(new Composer(m,true));
            m.text="";
        }else pushScreen(new Reader(m));
    }
    private void work(final MailTask task,final Composer draft){
        if(active!=null)return;
        final boolean submit=draft!=null;
        sending=submit;
        final int port=submit?prefs.port:993,network=prefs.mode;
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
                }else if(task.read!=null)displayMessage(task.read);
                else{
                    if(!listing&&rememberLogin){prefs.remember(username);savePrefs();}
                    unfiltered=null;list(task);
                }
                home.invalidate();
            }});}
        }}.start();
    }
    private void compose(Message original){
        if(active==null&&account!=null)pushScreen(new Composer(original,false));
    }
    private ButtonField button(String title,final Runnable task){
        ButtonField b=new ButtonField(title,ButtonField.CONSUME_CLICK);
        b.setFont(font);
        b.setChangeListener(new FieldChangeListener(){public void fieldChanged(Field f,int context){task.run();}});
        return b;
    }
    private final class Reader extends MainScreen {
        private final Message message;
        Reader(final Message m){
            message=m;
            setFont(font);
            setTitle(showText(m.subject.length()==0?"(No subject)":showText(m.subject)));
            add(new LabelField(showText(m.from)+"\n"+m.date));
            add(new SeparatorField());
            add(new RichTextField(showText(m.text),Field.READONLY|Field.FOCUSABLE){
                protected void paint(Graphics g){g.setColor(ink());super.paint(g);}
                protected void paintBackground(Graphics g){
                    g.setColor(bg());g.fillRect(0,0,getWidth(),getHeight());
                }
            });
            HorizontalFieldManager bar=new HorizontalFieldManager();
            for(int i=0;i<ACTIONS.length;i++){
                final int n=i;
                bar.add(button(ACTIONS[i],new Runnable(){public void run(){perform(n);}}));
                addMenuItem(new MenuItem(ACTIONS[i],10+i,1+i){public void run(){perform(n);}});
            }
            setStatus(bar);
            addMenuItem(new MenuItem("Save message as text",20,5){public void run(){exportMessage();}});
        }
        private void perform(int n){
            if(n==2)pushScreen(new Composer(message,true));
            else compose(n==0?null:message);
        }
        private void exportMessage(){
            final String folder=prefs.folder();
            if(Dialog.ask(Dialog.D_YES_NO,"Save an unencrypted text copy of this preview in "+folder+"?")!=Dialog.YES)return;
            final String name="Mail-"+System.currentTimeMillis()+".txt";
            final String data="From: "+message.from+"\r\nDate: "+message.date+"\r\nSubject: "+message.subject+"\r\n\r\n"+message.text;
            new Thread(){public void run(){
                String result;
                try{MailPrefs.export(folder,name,data);result="Saved "+folder+name;}
                catch(Exception e){result="Cannot write to "+folder+" Check storage permissions and free space.";}
                final String notice=result;
                invokeLater(new Runnable(){public void run(){Dialog.alert(notice);}});
            }}.start();
        }
        private void adjacent(int direction){
            int next=cursor+direction;
            if(next>=0&&next<inbox.items.size()){
                onClose();cursor=next;tool=-1;home.invalidate();openMessage(false);
            }
        }
        public boolean onClose(){message.text="";popScreen(this);return true;}
        protected boolean keyChar(char c,int status,int time){
            switch(Character.toLowerCase(c)){
                case 'c':perform(0);return true;
                case 'r':perform(1);return true;
                case 'f':perform(2);return true;
                case 'n':adjacent(1);return true;
                case 'p':adjacent(-1);return true;
            }
            return super.keyChar(c,status,time);
        }
    }
    private final class Composer extends MainScreen {
        private final EditField to,subject,body;
        private final String reference,original;
        Composer(Message m,boolean forward){
            setTitle(m==null?"Compose":forward?"Forward":"Reply");
            setFont(font);
            original=m==null||forward?"":m.reply;
            reference=m==null||forward?"":m.id;
            String title=m==null?"":m.subject;
            if(forward)title="Fwd: "+title;
            else if(m!=null&&!title.toLowerCase().startsWith("re:"))title="Re: "+title;
            to=new EmailAddressEditField("To: ",original,254);
            subject=new EditField("Subject: ",title.substring(0,Math.min(title.length(),200)),200,0);
            String text=forward?"\n\n----- Forwarded text -----\nFrom: "+m.from+"\nDate: "+m.date+
                "\nSubject: "+m.subject+"\n\n"+m.text:"";
            if(text.length()>15900)text=text.substring(0,15890)+"\n[Preview truncated]";
            body=new EditField("",text,16000,Field.USE_ALL_WIDTH);
            add(new LabelField("From: "+account));
            add(to);add(new SeparatorField());add(subject);add(new SeparatorField());
            if(forward)add(new LabelField("Text preview only. Attachments are excluded."));
            add(body);
            HorizontalFieldManager buttons=new HorizontalFieldManager();
            buttons.add(button("Send",new Runnable(){public void run(){submit();}}));
            if(prefs.contacts)buttons.add(button("Contacts",new Runnable(){public void run(){contacts();}}));
            buttons.add(button("Emoji",new Runnable(){public void run(){emoji();}}));
            setStatus(buttons);
            addMenuItem(new MenuItem("Send",10,1){public void run(){submit();}});
            if(m!=null&&original.length()>0)body.setFocus();
        }
        private final Vector emojiTokens=new Vector(),emojiValues=new Vector();
        private void contacts(){
            if(!sending)pushScreen(new Directory(to));
        }
        private void emoji(){
            if(!sending)pushScreen(new EmojiPicker(body,emojiTokens,emojiValues));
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
            for(int i=0;i<emojiTokens.size();i++){
                String token=(String)emojiTokens.elementAt(i);
                int p=task.body.indexOf(token);
                if(p>=0)task.body=task.body.substring(0,p)+(String)emojiValues.elementAt(i)+task.body.substring(p+token.length());
            }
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
    private boolean rememberLogin;
    private BoldMail(){
        try{prefs.read();}catch(Exception ignored){}
        reset();pushScreen(home);
    }
    private void reset(){
        if(active!=null)active.cancel();
        active=null;
        report=listing=false;account=passcode=null;inbox=unfiltered=null;stamps=null;status="";
        cursor=first=0;tool=-1;
        rows.removeAllElements();
        rows.addElement("Open inbox\n"+(prefs.primary().length()==0?"Sign in to Gmail":prefs.primary()));
        rows.addElement("Accounts\n"+(prefs.accounts.size()==0?"Add an account":prefs.accounts.size()+" saved"));
        rows.addElement("Settings\nAppearance, storage and connections");
        rows.addElement("Exit");
        home.invalidate();
    }
    private void start(final int port,final String user,final String password){
        report=true;
        rows.removeAllElements();
        cursor=first=0;tool=-1;
        final int network=prefs.mode;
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
        if(listing){if(tool>=0)action(tool);else openMessage(false);return;}
        if(report){
            if(rows.size()>0)Dialog.alert((String)rows.elementAt(cursor));
        }else if(cursor==0)pushScreen(new Login(prefs.primary()));
        else if(cursor==1)pushScreen(new Accounts());
        else if(cursor==2)pushScreen(new Settings());
        else System.exit(0);
    }
    private void refreshOptions(){
        if(listing){
            int old=cursor,top=first;
            list(inbox);cursor=old;first=top;
        }else reset();
        home.invalidate();
    }
    private final class Settings extends MainScreen {
        private final ObjectChoiceField theme=new ObjectChoiceField("Theme: ",new String[]{"Dark","Light"},prefs.light?1:0);
        private final ObjectChoiceField layoutChoice=new ObjectChoiceField("Inbox: ",new String[]{"Two lines","One line"},prefs.compact?1:0);
        private final ObjectChoiceField location=new ObjectChoiceField("Save text to: ",new String[]{"Phone memory","microSD card"},prefs.card?1:0);
        private final ObjectChoiceField network=new ObjectChoiceField("Network: ",routes,prefs.mode);
        private final ObjectChoiceField port=new ObjectChoiceField("Outgoing: ",new String[]{"SMTP 465","SMTP 587"},prefs.port==587?1:0);
        private final ObjectChoiceField emoji=new ObjectChoiceField("Emoji: ",new String[]{"Readable names","System font"},prefs.labels?0:1);
        private final CheckboxField contacts=new CheckboxField("Offer phone contacts",prefs.contacts);
        Settings(){
            setTitle("Settings");setFont(font);
            add(button("Accounts",new Runnable(){public void run(){
                if(listing&&Dialog.ask(Dialog.D_YES_NO,"Sign out and manage accounts?")!=Dialog.YES)return;
                if(!apply())return;
                if(listing)reset();
                pushScreen(new Accounts());
            }}));
            add(new SeparatorField());add(theme);add(layoutChoice);add(emoji);
            add(new LabelField("System font sample  "+Emoji.symbols[0]+"  "+Emoji.symbols[4]+"  "+Emoji.symbols[5]+"  "+Emoji.symbols[12]));
            add(contacts);
            add(new SeparatorField());add(location);add(network);add(port);
            add(button("Keyboard shortcuts",new Runnable(){public void run(){
                Dialog.alert("C   Compose\nR   Reply\nF   Forward\nS   Find on this page\nU   Next unread on page\nT / B   Top / bottom\nEnter   Open or select\nSpace   Page down\nN / P   Next / previous in reader\nMenu   Refresh and more\nBack   Return");
            }}));
            if(!listing)add(button("Test connections",new Runnable(){public void run(){if(apply())start(0,null,null);}}));
            add(new LabelField("Use Save message as text in the reader menu. Mail stays on Gmail unless you export it."));
            setStatus(button("Save settings",new Runnable(){public void run(){apply();}}));
        }
        private boolean apply(){
            int route=network.getSelectedIndex();
            if(route!=prefs.mode&&route!=0&&Dialog.ask(Dialog.D_YES_NO,"Allow carrier data charges on future connections?")!=Dialog.YES)return false;
            prefs.mode=route;prefs.port=port.getSelectedIndex()==1?587:465;
            prefs.light=theme.getSelectedIndex()==1;prefs.compact=layoutChoice.getSelectedIndex()==1;
            prefs.labels=emoji.getSelectedIndex()==0;prefs.card=location.getSelectedIndex()==1;
            prefs.contacts=contacts.getChecked();
            savePrefs();popScreen(this);refreshOptions();return true;
        }
        public boolean onClose(){popScreen(this);return true;}
    }
    private final class Accounts extends MainScreen {
        Accounts(){
            setTitle("Accounts");setFont(font);
            add(new LabelField("Choose a saved address to sign in or remove it. Only email addresses are saved."));
            for(int i=0;i<prefs.accounts.size();i++){
                final String address=(String)prefs.accounts.elementAt(i);
                add(button(address,new Runnable(){public void run(){
                    int choice=Dialog.ask(address,new String[]{"Open inbox","Make default","Remove","Cancel"},0);
                    if(choice<0||choice>2)return;
                    if(choice==2&&Dialog.ask(Dialog.D_YES_NO,"Remove this address from BoldMail?")!=Dialog.YES)return;
                    popScreen(Accounts.this);
                    if(choice==0){pushScreen(new Login(address));return;}
                    if(choice==1)prefs.remember(address);else prefs.accounts.removeElement(address);
                    savePrefs();reset();pushScreen(new Accounts());
                }}));
            }
            add(button("Add account",new Runnable(){public void run(){
                popScreen(Accounts.this);pushScreen(new Login(""));
            }}));
        }
        public boolean onClose(){popScreen(this);return true;}
    }
    private final class Directory extends MainScreen {
        private final EditField query=new EditField("Name or email: ","",90,0);
        private final VerticalFieldManager results=new VerticalFieldManager();
        private final EditField target;
        private boolean closed,searching;
        private final ObjectChoiceField books=new ObjectChoiceField("Address book: ",new String[]{"Default"},0);
        private String[] names=new String[0];
        Directory(EditField field){
            target=field;
            setTitle("Phone contacts");setFont(font);
            add(books);
            add(query);add(button("Search",new Runnable(){public void run(){search();}}));
            add(results);
            results.add(new LabelField("Search by name or address. Leave blank for the first 50 addresses."));
            discover();
        }
        private void discover(){
            searching=true;
            new Thread(){public void run(){
                final String[] available=AddressBook.books();
                invokeLater(new Runnable(){public void run(){
                    if(closed)return;
                    searching=false;
                    names=available;
                    if(names.length>0){
                        String[] choices=new String[names.length+1];
                        choices[0]="Default";
                        System.arraycopy(names,0,choices,1,names.length);
                        books.setChoices(choices);
                        books.setSelectedIndex(0);
                    }
                }});
            }}.start();
        }
        private void search(){
            if(searching)return;
            searching=true;results.deleteAll();results.add(new LabelField("Reading contacts..."));
            final String term=query.getText().trim();
            int choice=books.getSelectedIndex();
            final String book=choice>0?names[choice-1]:null;
            new Thread(){public void run(){
                Vector found=null;
                try{found=AddressBook.lookup(term,book);}catch(Exception ignored){}
                final Vector matches=found;
                invokeLater(new Runnable(){public void run(){
                    if(closed)return;
                    searching=false;results.deleteAll();
                    if(matches==null)results.add(new LabelField("Cannot read contacts. Check personal data permissions or type the email address."));
                    else if(matches.size()==0)results.add(new LabelField("No matching email addresses."));
                    else for(int i=0;i<matches.size();i++){
                        String[] entry=(String[])matches.elementAt(i);
                        final String email=entry[1];
                        if(entry[0].length()>0)results.add(new LabelField(entry[0]));
                        results.add(button(email,new Runnable(){public void run(){
                            target.setText(email);onClose();
                        }}));
                    }
                }});
            }}.start();
        }
        protected boolean keyChar(char c,int flags,int time){
            if(query.isFocus()&&(c=='\n'||c=='\r')){search();return true;}
            return super.keyChar(c,flags,time);
        }
        public boolean onClose(){closed=true;popScreen(this);return true;}
    }
    private final class EmojiPicker extends MainScreen {
        EmojiPicker(final EditField body,final Vector tokens,final Vector values){
            setTitle("Insert emoji");setFont(font);
            add(new LabelField("Choose a symbol to insert into the message."));
            for(int i=0;i<Emoji.names.length;i++){
                final int n=i;
                add(button((prefs.labels?"":Emoji.symbols[n]+"  ")+Emoji.names[n],new Runnable(){public void run(){
                    String text=prefs.labels?Emoji.label(n):Emoji.symbols[n];
                    if(body.getText().length()+text.length()>16000){Dialog.alert("Message is full.");return;}
                    popScreen(EmojiPicker.this);
                    body.setFocus();body.insert(text);
                    if(prefs.labels){tokens.addElement(text);values.addElement(Emoji.symbols[n]);}
                }}));
            }
        }
        public boolean onClose(){popScreen(this);return true;}
    }
    private final class Login extends MainScreen {
        private final EditField email=new EmailAddressEditField("Email: ","",254);
        private final PasswordEditField secret=new PasswordEditField("App password: ","",24,0);
        private final CheckboxField remember=new CheckboxField("Remember email address",true);
        Login(String address){
            setTitle("BoldMail / Open inbox");
            setFont(font);
            add(new LabelField("Use a Google app password. Sign out to clear this session."));
            email.setText(address);add(email);add(secret);add(remember);
            ButtonField go=new ButtonField("Open inbox",ButtonField.CONSUME_CLICK);
            go.setChangeListener(new FieldChangeListener(){public void fieldChanged(Field f,int context){submit();}});
            add(go);if(address.length()>0)secret.setFocus();
        }
        private void submit(){
            String emailText=email.getText().trim(),value=secret.getText();
            StringBuffer pass=new StringBuffer();
            for(int i=0;i<value.length();i++)if(value.charAt(i)!=' ')pass.append(value.charAt(i));
            if(!MailProtocol.valid(emailText,pass.toString())){
                Dialog.alert("Enter an email address and a 16-character app password.");return;
            }
            onClose();
            rememberLogin=remember.getChecked();account=emailText;passcode=pass.toString();load(0);
        }
        public boolean onClose(){secret.setText("");popScreen(this);return true;}
        protected boolean keyChar(char c,int status,int time){
            if(c=='\n'||c=='\r'){if(email.isFocus())secret.setFocus();else submit();return true;}
            return super.keyChar(c,status,time);
        }
    }
    private final class Home extends FullScreen {
        Home(){super(DEFAULT_MENU|DEFAULT_CLOSE);}
        private int down,last,touchX;
        private boolean drag;
        private int bar(){return Math.max(40,font.getHeight()+12);}
        private int foot(){return listing?Math.max(52,bar()):bar();}
        private int dayHeight(){return font.getHeight()+5;}
        private boolean item(int i){return listing&&i<inbox.items.size();}
        private int height(int index){
            if(item(index))return (prefs.compact?bar():font.getHeight()*2+13)+(newDay(index)?dayHeight():0);
            return ((String)rows.elementAt(index)).indexOf('\n')<0?bar():bar()+font.getHeight();
        }
        private boolean newDay(int i){
            return stamps[i].day.length()>0&&(i==0||!stamps[i].day.equals(stamps[i-1].day));
        }
        private void move(int delta){
            tool=-1;
            cursor=Math.max(0,Math.min(rows.size()-1,cursor+delta));invalidate();
        }
        public boolean onClose(){
            if(active!=null&&!report){
                active.cancel();active=null;status="";
                if(!listing)reset();else invalidate();
            }else if(tool>=0){tool=-1;invalidate();}
            else if(report){listener=null;reset();}
            else if(unfiltered!=null)clearSearch();
            else if(listing){requestBackground();}
            else System.exit(0);
            return true;
        }
        protected void makeMenu(Menu menu,int instance){
            if(active==null&&!report){
                if(listing){
                    for(int i=0;i<3;i++){
                        final int n=i;
                        menu.add(new MenuItem(ACTIONS[i],11+i,2+i){public void run(){action(n);}});
                    }
                    menu.add(new MenuItem("Find on this page",14,5){public void run(){pushScreen(new Find());}});
                    if(unfiltered!=null)menu.add(new MenuItem("Show whole page",16,6){public void run(){clearSearch();}});
                    menu.add(new MenuItem("Refresh",15,5){public void run(){load(0);}});
                    menu.add(new MenuItem("Sign out",30,10){public void run(){reset();}});
                }else{
                    menu.add(new MenuItem("Test SMTP 465",24,8){public void run(){start(465,null,null);}});
                    menu.add(new MenuItem("Test SMTP 587",25,9){public void run(){start(587,null,null);}});
                }
                menu.add(new MenuItem("Settings",19,6){public void run(){pushScreen(new Settings());}});
            }
            if(active==null)menu.add(new MenuItem(report?"Details":listing?"Open":"Select",10,1){
                public void run(){tool=-1;activateRow();}
            });
            menu.add(new MenuItem(active!=null?"Cancel":report||listing?"Back":"Exit",40,11){public void run(){onClose();}});
        }
        protected boolean navigationMovement(int dx,int dy,int flags,int time){
            if(listing&&active==null&&dx!=0&&dy==0){
                if(tool<0)tool=dx>0?0:2;
                else tool=(tool+(dx>0?1:2))%3;
                invalidate();
            }else if(tool>=0&&dy!=0){tool=-1;invalidate();}
            else if(dy!=0)move(dy<0?-1:1);
            return true;
        }
        protected boolean navigationClick(int flags,int time){activateRow();return true;}
        protected boolean keyChar(char c,int flags,int time){
            char k=Character.toLowerCase(c);
            if(listing&&active==null&&k=='c')action(0);
            else if(listing&&active==null&&k=='r')action(1);
            else if(listing&&active==null&&k=='f')action(2);
            else if(listing&&active==null&&k=='s')pushScreen(new Find());
            else if(listing&&active==null&&k=='u'){
                int count=inbox.items.size();
                for(int j=1;j<=count;j++){
                    int next=(cursor+j)%count;
                    if(((Message)inbox.items.elementAt(next)).unread){move(next-cursor);return true;}
                }
                Dialog.alert("No unread messages on this page.");
            }
            else if(c=='\n'||c=='\r')activateRow();
            else if(c==' ')move(Math.max(1,(getHeight()-bar()-foot())/(listing&&!prefs.compact?font.getHeight()*2+13:bar())-1));
            else if(k=='t')move(-rows.size());
            else if(k=='b')move(rows.size());
            else return super.keyChar(c,flags,time);
            return true;
        }
        protected boolean touchEvent(TouchEvent event){
            int y=event.getY(1);
            switch(event.getEvent()){
                case TouchEvent.DOWN:down=last=y;touchX=event.getX(1);drag=false;break;
                case TouchEvent.MOVE:
                    if(y>=0&&Math.abs(last-y)>bar()/2){drag=true;move(y<last?1:-1);last=y;}
                    break;
                case TouchEvent.UP:
                    if(drag||down<bar())break;
                    tool=-1;
                    if(down>=getHeight()-foot()){
                        if(active!=null||report)onClose();
                        else if(listing)action(Math.max(0,Math.min(2,touchX*3/getWidth())));
                        else if(touchX>getWidth()/2)onClose();
                        else pushScreen(new Settings());
                        break;
                    }
                    int top=bar();
                    for(int i=first;i<rows.size();i++){
                        if(item(i)&&newDay(i)&&down<top+dayHeight())break;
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
        private void label(Graphics g,String s,int x,int y,int width,int color){
            if(width<font.getAdvance("..."))return;
            if(font.getAdvance(s)>width){
                int len=0,n=font.getAdvance("...");
                while(len<s.length()&&(n+=font.getAdvance(s.charAt(len)))<=width)len++;
                s=s.substring(0,len)+"...";
            }
            g.setColor(color);g.drawText(s,x,y);
        }
        private void envelope(Graphics g,int x,int y,boolean unread){
            int line=unread?0xa5741a:0x75889c;
            if(!unread){
                g.setColor(0xa6b7c9);
                for(int i=0;i<10;i++)g.drawLine(x+14-i,y-5+i,x+14+i,y-5+i);
                g.setColor(0xe4ecf1);g.fillRect(x+4,y,20,16);
            }
            g.setColor(unread?0xffcb45:0xb6c4d2);
            g.fillRect(x,y+(unread?0:6),28,unread?20:14);
            g.setColor(line);g.drawRect(x,y+(unread?0:6),28,unread?20:14);
            g.drawLine(x,y+19,x+10,y+10);g.drawLine(x+27,y+19,x+17,y+10);
            if(unread){
                g.setColor(0xffe399);
                for(int j=0;j<12;j++)g.drawLine(x+1+j,y+1+j,x+26-j,y+1+j);
            }
            g.setColor(line);
            g.drawLine(x,y+(unread?0:6),x+14,y+13);g.drawLine(x+27,y+(unread?0:6),x+14,y+13);
        }
        protected void paint(Graphics g){
            int h=getHeight(),w=getWidth(),b=bar(),n=rows.size(),fh=font.getHeight();
            g.setFont(font);g.setColor(bg());g.fillRect(0,0,w,h);
            gradient(g,0,b,0x414347,0x151619);
            String right=listing?""+inbox.count+(unfiltered==null?" total":" found"):report?(n==0?"":(cursor+1)+" / "+n):VERSION;
            int x=w-13-font.getAdvance(right);
            label(g,listing?(unfiltered==null?"Inbox   ":"Search   ")+account:report?"Connection results":"BoldMail",12,(b-fh)/2,x-24,0xebedef);
            g.setColor(0xc3c8ce);g.drawText(right,x,(b-fh)/2);
            first=Math.min(first,cursor);
            int used=0;
            for(int i=first;i<=cursor&&i<n;i++)used+=height(i);
            while(used>h-b-foot()&&first<cursor)used-=height(first++);
            int y=b;
            for(int i=first;i<n&&y<h-foot();i++){
                boolean focus=i==cursor;
                int rh=height(i);
                if(item(i)&&newDay(i)){
                    String day=stamps[i].day;
                    gradient(g,y,dayHeight(),prefs.light?0xebeff3:0x303439,prefs.light?0xccd4dc:0x202327);
                    g.setColor(ink());g.drawText(day,(w-font.getAdvance(day))/2,y+2);
                    y+=dayHeight();rh-=dayHeight();
                }
                if(focus){
                    gradient(g,y,rh,0x167ed1,0x004689);
                    g.setColor(0x67b9ff);g.drawLine(0,y,w-1,y);
                }
                String s=(String)rows.elementAt(i);
                int split=s.indexOf('\n'),left=12,end=w-12;
                if(item(i)){
                    envelope(g,11,y+(rh-20)/2,((Message)inbox.items.elementAt(i)).unread);
                    left=51;
                    String stamp=stamps[i].time;
                    int width=font.getAdvance(stamp);
                    end-=width+13;
                    if(((Message)inbox.items.elementAt(i)).flagged){
                        end-=26;
                        int sy=y+(prefs.compact?(rh-fh)/2:5)+(fh-18)/2;
                        g.setColor(focus?0xffdc67:prefs.light?0xbf6500:0xffc048);
                        g.fillRect(end,sy,2,19);
                        for(int j=0;j<12;j++)g.drawLine(end+2,sy+j,end+17-j/2,sy+j);
                    }
                    g.setColor(focus?0xffffff:dim());g.drawText(stamp,w-12-width,y+(prefs.compact?(rh-fh)/2:5));
                }
                boolean single=item(i)&&prefs.compact;
                int top=y+(single||split<0?(rh-fh)/2:5);
                int col=single?left+(end-left)*2/5:end;
                label(g,split<0?s:s.substring(0,split),left,top,col-left,focus?0xffffff:ink());
                if(split>=0){
                    int sx=single?col+12:left;
                    label(g,s.substring(split+1),sx,single?top:top+fh+2,(single?end:w-12)-sx,focus?0xffffff:dim());
                }
                y+=rh;
                g.setColor(edge());g.drawLine(0,y-1,w-1,y-1);
            }
            int fy=h-foot(),ty=fy+(foot()-fh)/2;
            gradient(g,fy,foot(),0x373a3f,0x121315);
            if(listing&&active==null){
                for(int j=0;j<3;j++){
                    int start=w*j/3,stop=w*(j+1)/3;
                    if(tool==j){g.setColor(0x126ab0);g.fillRect(start,fy,stop-start,foot());}
                    g.setColor(0x55595f);g.drawLine(start,fy,start,h);
                    String text=ACTIONS[j];
                    g.setColor(j>0&&selected()==null?0x9ca5af:0xffffff);
                    g.drawText(text,(start+stop-font.getAdvance(text))/2,ty);
                }
            }else{
                String text=active!=null?"Cancel":report?"Back":"Exit";
                x=w-13-font.getAdvance(text);
                label(g,status.length()>0?status:report?routes[prefs.mode]:"Settings",13,ty,x-24,0xebedef);
                g.setColor(0xebedef);g.drawText(text,x,ty);
            }
        }
    }
}
