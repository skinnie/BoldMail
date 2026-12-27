// Display the sender's date and time together. Leave malformed dates ungrouped.
final class Stamp {
    String day="",time="";
    Stamp(String raw){
        int comma=raw.indexOf(',');
        String s=raw.substring(comma+1).trim();
        String[] parts=new String[4];
        int i=0;
        for(int p=0;p<4;p++){
            while(i<s.length()&&s.charAt(i)==' ')i++;
            int start=i;
            while(i<s.length()&&s.charAt(i)!=' ')i++;
            if(start==i)return;
            parts[p]=s.substring(start,i);
        }
        if(parts[0].length()>2||parts[1].length()!=3||parts[2].length()>4)return;
        int colon=parts[3].indexOf(':');
        if(colon<1||colon>2||parts[3].length()<colon+3)return;
        day=parts[0]+" "+parts[1]+" "+parts[2];
        time=parts[3].substring(0,colon+3);
    }
}
