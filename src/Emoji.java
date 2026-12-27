// Named alternatives keep messages legible on fonts missing supplementary glyphs.
final class Emoji {
    static final String[] names={"Smile","Laugh","Wink","Love","Heart","Thumbs up","Thanks","Party","Fire","Wave","Sad","Surprise","Check","Sun","Coffee","Star"};
    static final String[] symbols={"\ud83d\ude0a","\ud83d\ude02","\ud83d\ude09","\ud83d\ude0d","\u2764","\ud83d\udc4d","\ud83d\ude4f","\ud83c\udf89","\ud83d\udd25","\ud83d\udc4b","\ud83d\ude22","\ud83d\ude2e","\u2705","\u2600","\u2615","\u2b50"};
    static String label(int i){return "["+names[i]+"]";}
    static String display(String value,boolean labels){
        return labels?render(value,null):value;
    }
    static String symbol(int i,boolean[] supported){
        return supported!=null&&supported[i]?symbols[i]:label(i);
    }
    static String render(String value,boolean[] supported){
        StringBuffer out=new StringBuffer();
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(c=='\ufe0f')continue;
            if(c>=0x2600){
                int j=0;
                for(;j<symbols.length;j++)if(value.startsWith(symbols[j],i))break;
                if(j<symbols.length){out.append(symbol(j,supported));i+=symbols[j].length()-1;continue;}
                if(c>=0xd800&&c<=0xdbff&&i+1<value.length()){
                    char lo=value.charAt(i+1);
                    if(lo>=0xdc00&&lo<=0xdfff){
                        int cp=0x10000+((c-0xd800)<<10)+lo-0xdc00;
                        if(cp>=0x1f000&&cp<=0x1faff){
                            out.append("[U+").append(Integer.toHexString(cp).toUpperCase()).append(']');i++;continue;
                        }
                    }
                }
            }
            out.append(c);
        }
        return out.toString();
    }
}
