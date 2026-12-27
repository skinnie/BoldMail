package javax.microedition.pim;
public class PIM {
    public static final int CONTACT_LIST=1,READ_ONLY=1;
    public static PIM getInstance(){return new PIM();}
    public PIMList openPIMList(int kind,int mode){
        if(kind!=CONTACT_LIST||mode!=READ_ONLY)throw new AssertionError();
        return new PIMList();
    }
}
