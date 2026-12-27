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
        System.out.println("Account, settings, contact and text export simulations passed");
    }
}
