package javax.microedition.pim;
public class Contact {
    public static final int NAME=1,EMAIL=2,FORMATTED_NAME=3,NAME_GIVEN=1,NAME_FAMILY=0;
    int index;
    Contact(int i){index=i;}
    public String[] getStringArray(int key,int i){return new String[]{"Santos","Marta "+index};}
    public int countValues(int key){return key==EMAIL?2:1;}
    public String getString(int key,int i){return i==1?"invalid":"mail"+index+"@example.invalid";}
}
