package boldhttps;

import java.io.*;
import org.bouncycastle.util.encoders.Base64;

public final class Message {
    public String uid="",validity="",from="",subject="",date="",reply="",id="",text="";
    public boolean unread,flagged;
    public static boolean address(String s){
        int at=s.indexOf('@');
        if(at<1||at!=s.lastIndexOf('@')||at>=s.length()-1||s.length()>254)return false;
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(!(c>='a'&&c<='z'||c>='A'&&c<='Z'||c>='0'&&c<='9'||"@._+-".indexOf(c)>=0))return false;
        }
        return true;
    }
    static String field(String header,String key){
        String data="\n"+header+"\n";
        int pos=data.toLowerCase().indexOf("\n"+key+":");
        if(pos<0)return "";
        pos+=key.length()+2;
        StringBuffer result=new StringBuffer();
        for(int i=pos;i<data.length();i++){
            char c=data.charAt(i);
            if(c=='\n'){
                if(i+1==data.length()||" \t".indexOf(data.charAt(i+1))<0)break;
            }else if(c!='\r')result.append(c<32?' ':c);
        }
        return result.toString().trim();
    }
    static String param(String s,String key){
        int i=s.toLowerCase().indexOf(key+"=");
        if(i<0)return "";
        s=s.substring(i+key.length()+1).trim();
        boolean q=s.startsWith("\"");
        int end=q?s.indexOf('"',1):s.indexOf(';');
        return s.substring(q?1:0,end<0?s.length():end).trim();
    }
    static String decode(String raw,String charset,String encoding)throws IOException{
        byte[] bytes;
        if(encoding.equals("base64"))bytes=Base64.decode(raw);
        else if(encoding.equals("quoted-printable")){
            ByteArrayOutputStream buf=new ByteArrayOutputStream();
            for(int i=0;i<raw.length();i++){
                char c=raw.charAt(i);
                if(c=='='&&i+1<raw.length()){
                    if(raw.charAt(i+1)=='\n'){i++;continue;}
                    if(raw.startsWith("\r\n",i+1)){i+=2;continue;}
                    if(i+2<raw.length()){
                        int a=Character.digit(raw.charAt(i+1),16),b=Character.digit(raw.charAt(i+2),16);
                        if(a>=0&&b>=0){buf.write(a*16+b);i+=2;continue;}
                    }
                }
                buf.write(c);
            }
            bytes=buf.toByteArray();
        }else bytes=raw.getBytes("ISO-8859-1");
        if(charset.length()==0||charset.equalsIgnoreCase("us-ascii"))charset="UTF-8";
        if(charset.equalsIgnoreCase("UTF-8")||charset.equalsIgnoreCase("UTF8"))return Utf8.decode(bytes);
        try{return new String(bytes,charset);}
        catch(UnsupportedEncodingException e){return new String(bytes,"ISO-8859-1");}
    }
    static String words(String s){
        StringBuffer result=new StringBuffer();
        int pos=0;
        for(;;){
            int a=s.indexOf("=?",pos);
            if(a<0)break;
            int b=s.indexOf('?',a+2),end=s.indexOf("?=",b+3);
            if(b<0||end<b+3||s.charAt(b+2)!='?')break;
            try{
                String data=s.substring(b+3,end);
                boolean q=Character.toLowerCase(s.charAt(b+1))=='q';
                String value=decode(q?data.replace('_',' '):data,s.substring(a+2,b),q?"quoted-printable":"base64");
                String gap=s.substring(pos,a);
                if(pos==0||gap.trim().length()>0)result.append(gap);
                result.append(value);
                pos=end+2;
            }catch(Exception e){break;}
        }
        String v=result.append(s.substring(pos)).toString();
        try{if(pos==0)v=decode(v,"UTF-8","");}catch(Exception ignored){}
        return v.replace('\r',' ').replace('\n',' ');
    }
    static String mailbox(String s){
        int a=s.lastIndexOf('<'),b=s.indexOf('>',a+1);
        if(a>=0&&b>a)s=s.substring(a+1,b).trim();
        return address(s)?s:"";
    }
    void headers(String raw){
        String sender=field(raw,"from");
        from=words(sender);
        subject=words(field(raw,"subject"));
        date=field(raw,"date");
        String target=field(raw,"reply-to");
        reply=mailbox(target.length()==0?sender:target);
        String ref=field(raw,"message-id");
        if(ref.startsWith("<")&&ref.endsWith(">")&&ref.length()<240&&address(ref.substring(1,ref.length()-1)))id=ref;
    }
    private static String html(String s){
        StringBuffer out=new StringBuffer();
        boolean hide=false;
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c=='<'){
                int end=s.indexOf('>',i+1);
                if(end<0)break;
                String tag=s.substring(i+1,Math.min(end,i+18)).toLowerCase();
                if(tag.startsWith("style")||tag.startsWith("script")||tag.startsWith("head"))hide=true;
                if(tag.startsWith("/style")||tag.startsWith("/script")||tag.startsWith("/head"))hide=false;
                if(tag.startsWith("br")||tag.equals("/p")||tag.equals("/div")||tag.equals("/tr"))out.append('\n');
                i=end;
            }else if(!hide){
                if(c=='&'){
                    String[] keys={"&amp;","&lt;","&gt;","&quot;","&nbsp;","&#39;"};
                    for(int k=0;k<keys.length;k++)if(s.startsWith(keys[k],i)){
                        c="&<>\" '".charAt(k);i+=keys[k].length()-1;break;
                    }
                }
                out.append(c);
            }
        }
        return out.toString().trim();
    }
    private static String part(String raw,int depth,boolean allowHtml)throws IOException{
        if(depth>5)return "";
        int cut=raw.indexOf("\r\n\r\n");
        if(cut<0)return "";
        String header=raw.substring(0,cut),data=raw.substring(cut+4);
        String type=field(header,"content-type"),kind=type.toLowerCase();
        if(field(header,"content-disposition").toLowerCase().startsWith("attachment"))return "";
        if(kind.startsWith("multipart/")){
            String boundary=param(type,"boundary");
            if(boundary.length()==0)return "";
            String sep="--"+boundary;
            int start=data.indexOf(sep);
            while(start>=0){
                start+=sep.length();
                if(data.startsWith("--",start))break;
                int next=data.indexOf("\r\n"+sep,start);
                String value=part(data.substring(start,next<0?data.length():next),depth+1,allowHtml);
                if(value.length()>0)return value;
                if(next<0)break;
                start=next+2;
            }
            return "";
        }
        boolean web=kind.startsWith("text/html");
        if(kind.length()>0&&!kind.startsWith("text/plain")&&!(web&&allowHtml))return "";
        String enc=field(header,"content-transfer-encoding").toLowerCase();
        if(enc.equals("base64")){
            StringBuffer compact=new StringBuffer();
            for(int i=0;i<data.length();i++)if(data.charAt(i)>32)compact.append(data.charAt(i));
            data=compact.toString().substring(0,compact.length()/4*4);
        }
        String value=decode(data,param(type,"charset"),enc);
        return web?html(value):value.trim();
    }
    static String preview(String raw)throws IOException{
        String value=part(raw,0,false);
        if(value.length()==0)value=part(raw,0,true);
        if(value.length()==0)value="No readable text in this preview.";
        if(raw.length()==49152)value+="\n\n[Preview limited to 48 KiB of message source]";
        return value;
    }
    static String encodedSubject(String s)throws IOException{
        StringBuffer result=new StringBuffer();
        for(int i=0;i<s.length();){
            int end=Math.min(i+15,s.length());
            if(end<s.length()&&s.charAt(end-1)>=0xd800&&s.charAt(end-1)<=0xdbff)end--;
            if(i>0)result.append("\r\n ");
            result.append("=?UTF-8?B?").append(Base64.toBase64String(Utf8.encode(s.substring(i,end)))).append("?=");
            i=end;
        }
        return result.toString();
    }
}
