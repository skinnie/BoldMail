package boldhttps;
import java.io.*;

// Some CLDC converters encode UTF-16 halves separately. Handle supplementary
// characters explicitly on the mail wire and keep normal text on the native path.
public final class Utf8 {
    public static byte[] encode(String text)throws IOException{
        ByteArrayOutputStream out=null;
        int pos=0;
        for(int i=0;i<text.length();i++){
            int hi=text.charAt(i);
            if(hi<0xd800||hi>0xdfff)continue;
            if(out==null)out=new ByteArrayOutputStream(text.length()+4);
            out.write(text.substring(pos,i).getBytes("UTF-8"));
            int lo=i+1<text.length()?text.charAt(i+1):0;
            if(hi<=0xdbff&&lo>=0xdc00&&lo<=0xdfff){
                int cp=0x10000+((hi-0xd800)<<10)+lo-0xdc00;
                out.write(240|(cp>>18));out.write(128|((cp>>12)&63));
                out.write(128|((cp>>6)&63));out.write(128|(cp&63));
                i++;
            }else out.write('?');
            pos=i+1;
        }
        if(out==null)return text.getBytes("UTF-8");
        out.write(text.substring(pos).getBytes("UTF-8"));
        return out.toByteArray();
    }
    public static String decode(byte[] bytes)throws IOException{
        StringBuffer out=null;
        int pos=0;
        for(int i=0;i+3<bytes.length;i++){
            int b=bytes[i]&255;
            if(b<240||b>244)continue;
            int c=bytes[i+1]&255,d=bytes[i+2]&255,e=bytes[i+3]&255;
            if((c&192)!=128||(d&192)!=128||(e&192)!=128)continue;
            int code=((b&7)<<18)|((c&63)<<12)|((d&63)<<6)|(e&63);
            if(code<0x10000||code>0x10ffff)continue;
            if(out==null)out=new StringBuffer();
            out.append(new String(bytes,pos,i-pos,"UTF-8"));
            code-=0x10000;
            out.append((char)(0xd800+(code>>10))).append((char)(0xdc00+(code&1023)));
            i+=3;pos=i+1;
        }
        if(out==null)return new String(bytes,"UTF-8");
        return out.append(new String(bytes,pos,bytes.length-pos,"UTF-8")).toString();
    }
}
