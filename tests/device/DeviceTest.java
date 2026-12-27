import boldhttps.*;
import java.util.*;
import javax.microedition.io.file.FileConnection;
import javax.microedition.pim.PIMList;
class DeviceTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        MailPrefs a=new MailPrefs();
        a.read();
        check(!a.labels&&a.primary().equals("")&&a.port==465&&a.mode==0);
        a.remember("A@example.invalid");a.remember("b@example.invalid");
        a.remember("a@example.invalid");
        a.card=a.compact=a.light=true;a.contacts=false;a.mode=2;a.port=587;
        check(a.save());
        MailPrefs b=new MailPrefs();b.read();
        check(b.primary().equals("a@example.invalid")&&b.accounts.size()==2);
        check(b.light&&b.compact&&b.card&&!b.contacts&&b.mode==2&&b.port==587);
        b.accounts.removeElementAt(0);check(b.save());
        MailPrefs c=new MailPrefs();c.read();check(c.primary().equals("b@example.invalid"));
        String text="Olá! "+Emoji.symbols[0];
        for(String root:new String[]{"SDCard/BlackBerry","store/home/user"}){
            String path="file:///"+root+"/BoldMail/test.txt";
            MailPrefs.export(b.folder(),"test.txt",text);
            try{MailPrefs.export(b.folder(),"test.txt","overwrite");throw new AssertionError();}
            catch(java.io.IOException expected){}
            check(FileConnection.files.get(path).toString("UTF-8").equals(text));
            b.card=false;
        }
        check(AddressBook.lookup("",null).size()==50&&PIMList.closed);
        check(AddressBook.books().length==2);
        Vector results=AddressBook.lookup("MaRTa 59","Personal");
        check("Personal".equals(javax.microedition.pim.PIM.requested));
        check(results.size()==1&&((String[])results.firstElement())[1].equals("mail59@example.invalid"));
        check(AddressBook.lookup("MAIL17@",null).size()==1&&PIMList.closed);
        MailTask page=new MailTask();
        page.validity="1";page.count=1;
        Message m=new Message();m.uid="12";m.validity="1";m.subject="Hi";m.partial=true;
        m.text=new String(new char[70000]).replace('\0','x')+text;
        page.items.addElement(m);
        MailStore.save("a@b",page,true);
        check(MailStore.load("b@c",true,false).size()==0);
        MailTask restored=(MailTask)MailStore.load("a@b",true,false).firstElement();
        Message copy=(Message)restored.items.firstElement();
        check(copy.partial&&copy.text.equals(m.text)&&copy.uid.equals("12"));
        MailCache cache=new MailCache();cache.put(restored);
        m.text="";cache.put(page);check(m.text.equals(copy.text));
        MailTask other=new MailTask();other.folder="Sent";other.validity="1";
        Message same=new Message();same.uid="12";other.items.addElement(same);cache.put(other);
        check(same.text.length()==0);
        MailTask changed=new MailTask();changed.validity="2";changed.count=1;
        Message newer=new Message();newer.uid="12";changed.items.addElement(newer);cache.put(changed);
        check(newer.text.length()==0&&cache.page("INBOX",0)==changed);
        cache.clear();check(cache.page("INBOX",0)==null);
        m.text="Forma&ccedil;&atilde;o";
        MailStore.save("a@b",page,true);
        MailTask current=(MailTask)MailStore.load("a@b",true,false).firstElement();
        check(((Message)current.items.firstElement()).text.equals(m.text));
        javax.microedition.rms.RecordStore snapshots=javax.microedition.rms.RecordStore.openRecordStore(MailStore.CACHE,true);
        byte[] legacy=snapshots.getRecord(page.record);
        snapshots.setRecord(page.record,legacy,0,legacy.length-1);
        snapshots.closeRecordStore();
        MailTask migratedPage=(MailTask)MailStore.load("a@b",true,false).firstElement();
        check(((Message)migratedPage.items.firstElement()).text.equals("Formação"));
        MailStore.load("a@b",true,true);check(MailStore.load("a@b",true,false).isEmpty());
        MailTask draft=new MailTask();draft.to="a@b";draft.subject="test";draft.body=text;draft.bcc="b@c";
        draft.fileName="a.bin";draft.file=new byte[]{0,1,-1};draft.state="Pending";
        MailStore.save("a@b",draft,false);
        draft.state="Check Sent";MailStore.save("a@b",draft,false);
        Vector queue=MailStore.load("a@b",false,false);check(queue.size()==1);
        MailTask pending=(MailTask)queue.firstElement();
        check(pending.state.equals("Check Sent")&&pending.file[2]==-1&&pending.body.equals(text)&&pending.bcc.equals("b@c"));
        MailTask item=(MailTask)MailStore.index("a@b").firstElement();
        check(item.file==null);MailStore.restoreFile("a@b",item);check(item.file[2]==-1);
        MailStore.remove(pending.record);check(MailStore.load("a@b",false,false).isEmpty());
        c.offline=true;c.interval=1;c.signature=text;c.template="hello";c.delay=2;c.preview=3;check(c.save());
        MailPrefs d=new MailPrefs();d.read();check(d.offline&&d.delay==2&&d.preview==3&&d.interval==1&&d.signature.equals(text));
        check(MailPrefs.parseMinutes("")==0&&MailPrefs.parseMinutes("0")==0&&MailPrefs.parseMinutes("1")==1);
        check(MailPrefs.parseMinutes("007")==7&&MailPrefs.parseMinutes("-1")==-1&&MailPrefs.parseMinutes("10000")==-1);
        check(MailPrefs.parseMinutes("1.5")==-1&&MailPrefs.parseMinutes("9999")==9999);
        d.interval=1440;check(d.save());
        MailPrefs custom=new MailPrefs();custom.read();check(custom.interval==1440);
        javax.microedition.rms.RecordStore db=javax.microedition.rms.RecordStore.openRecordStore("BoldMailPrefs1",true);
        int[] oldMinutes={0,5,15,30};
        for(int i=0;i<4;i++){
            byte[] old={1,0,0,0,0,1,0,0,0,0,0,0,2,(byte)i,1,1,0,1,0,0,0,0};
            db.setRecord(1,old,0,old.length);
            MailPrefs migrated=new MailPrefs();migrated.read();
            check(migrated.interval==oldMinutes[i]&&migrated.preview==2&&migrated.mark&&migrated.offline);
            check(migrated.save());MailPrefs again=new MailPrefs();again.read();check(again.interval==oldMinutes[i]);
        }
        db.closeRecordStore();
        System.out.println("Custom refresh and migration from all four old choices passed");
        System.out.println("Cache isolation, offline snapshot and Outbox recovery passed");
        System.out.println("Account, settings, contact and text export simulations passed");
    }
}
