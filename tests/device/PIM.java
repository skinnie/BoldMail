package javax.microedition.pim;
public class PIM {
    public static final int CONTACT_LIST=1,READ_ONLY=1;
    public static String requested;
    public String[] listPIMLists(int type){return new String[]{"Work","Personal"};}
    public PIMList openPIMList(int kind,int mode,String name){
        requested=name;
        return openPIMList(kind,mode);
    }
    public static PIM getInstance(){return new PIM();}
    public PIMList openPIMList(int kind,int mode){
        if(kind!=CONTACT_LIST||mode!=READ_ONLY)throw new AssertionError();
        return new PIMList();
    }
}
