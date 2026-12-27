import boldhttps.*;
import java.util.Arrays;

public final class DisplayTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        for(int i=0;i<Emoji.names.length;i++){
            String input="Olá! "+Emoji.symbols[i]+" \ud83d\ude80";
            byte[] unicode=input.getBytes("UTF-8");
            check(Arrays.equals(unicode,Utf8.encode(input)));
            check(Utf8.decode(unicode).equals(input));
            check(Emoji.display(input,false).equals(input));
            check(Emoji.display(input,true).equals("Olá! "+Emoji.label(i)+" [U+1F680]"));
        }
        boolean[] support=new boolean[Emoji.symbols.length];
        String sample=Emoji.symbols[0]+" "+Emoji.symbols[4]+" "+Emoji.symbols[5];
        check(Emoji.render(sample,support).equals("[Smile] [Heart] [Thumbs up]"));
        support[4]=true;
        check(Emoji.render(sample,support).equals("[Smile] "+Emoji.symbols[4]+" [Thumbs up]"));
        check(Emoji.render(sample,null).equals("[Smile] [Heart] [Thumbs up]"));
        MailTask inbox=new MailTask();
        Message a=new Message(),b=new Message();
        a.from="Marta";a.subject="Train tickets";a.unread=true;
        b.from="João";b.subject="Coffee";b.flagged=true;
        inbox.items.addElement(a);inbox.items.addElement(b);inbox.count=2182;
        check(InboxSearch.filter(inbox," mArTa ",1).items.firstElement()==a);
        check(InboxSearch.filter(inbox,"TRAIN",2).count==0);
        check(InboxSearch.filter(inbox,"",2).items.firstElement()==b);
        check(InboxSearch.filter(inbox,"coffee",0).count==1);
        check(inbox.count==2182&&inbox.items.size()==2);
        Stamp stamp=new Stamp("Mon,  7 Dec 2026 10:20:30 +0000");
        check(stamp.day.equals("7 Dec 2026")&&stamp.time.equals("10:20"));
        check(new Stamp("unknown").day.equals(""));
        System.out.println("Local inbox search, Unicode, emoji fallback and timestamp tests passed");
    }
}
