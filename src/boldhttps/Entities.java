package boldhttps;

// Decode once, after stripping HTML. Never interpret decoded characters as markup.
public final class Entities {
    private static final String[] LATIN={
        "nbsp","iexcl","cent","pound","curren","yen","brvbar","sect",
        "uml","copy","ordf","laquo","not","shy","reg","macr",
        "deg","plusmn","sup2","sup3","acute","micro","para","middot",
        "cedil","sup1","ordm","raquo","frac14","frac12","frac34","iquest",
        "Agrave","Aacute","Acirc","Atilde","Auml","Aring","AElig","Ccedil",
        "Egrave","Eacute","Ecirc","Euml","Igrave","Iacute","Icirc","Iuml",
        "ETH","Ntilde","Ograve","Oacute","Ocirc","Otilde","Ouml","times",
        "Oslash","Ugrave","Uacute","Ucirc","Uuml","Yacute","THORN","szlig",
        "agrave","aacute","acirc","atilde","auml","aring","aelig","ccedil",
        "egrave","eacute","ecirc","euml","igrave","iacute","icirc","iuml",
        "eth","ntilde","ograve","oacute","ocirc","otilde","ouml","divide",
        "oslash","ugrave","uacute","ucirc","uuml","yacute","thorn","yuml"
    };
    private static final String[] COMMON={"amp","lt","gt","quot","apos","ndash","mdash","lsquo","rsquo","ldquo","rdquo","hellip","euro","bull","trade","ensp","emsp","thinsp"};
    private static final String CHARS="&<>\"'–—‘’“”…€•™   ";
    private static int code(String name){
        if(name.startsWith("#")){
            int base=name.startsWith("#x")||name.startsWith("#X")?16:10;
            int value=0;
            for(int i=base==16?2:1;i<name.length();i++){
                int digit=Character.digit(name.charAt(i),base);
                if(digit<0)return -1;
                value=value*base+digit;
                if(value>0x10ffff)return -1;
            }
            return value<32||value>=0xd800&&value<=0xdfff?-1:value;
        }
        for(int i=0;i<COMMON.length;i++)if(name.equals(COMMON[i]))return CHARS.charAt(i);
        for(int i=0;i<LATIN.length;i++)if(name.equals(LATIN[i]))return 160+i;
        return -1;
    }
    public static String decode(String text,boolean html){
        int start=0;
        StringBuffer result=null;
        for(int i=text.indexOf('&');i>=0;i=text.indexOf('&',i+1)){
            int end=i+1;
            while(end<text.length()&&end-i<=12&&text.charAt(end)!=';')end++;
            if(end>=text.length()||text.charAt(end)!=';')continue;
            int cp=code(text.substring(i+1,end));
            // Some senders put escaped accents in the plain alternative too.
            // Keep literal ASCII entities and query strings in plain text.
            if(cp<0||!html&&cp<160)continue;
            if(result==null)result=new StringBuffer(text.length());
            result.append(text.substring(start,i));
            if(cp==160)result.append(' ');
            else if(cp<=65535)result.append((char)cp);
            else{
                cp-=65536;
                result.append((char)(0xd800+(cp>>10))).append((char)(0xdc00+(cp&1023)));
            }
            i=end;start=end+1;
        }
        return result==null?text:result.append(text.substring(start)).toString();
    }
}
