import boldhttps.Utf8;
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
        Stamp stamp=new Stamp("Mon,  7 Dec 2026 10:20:30 +0000");
        check(stamp.day.equals("7 Dec 2026")&&stamp.time.equals("10:20"));
        check(new Stamp("unknown").day.equals(""));
        System.out.println("Unicode, emoji fallback and timestamp tests passed");
    }
}
