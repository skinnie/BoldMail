import javax.microedition.pim.*;
import java.util.*;
import boldhttps.Message;

final class AddressBook {
    static String part(String[] parts,int index){
        return index>=0&&index<parts.length&&parts[index]!=null?parts[index]:"";
    }
    static String[] books(){
        try{
            String[] names=PIM.getInstance().listPIMLists(PIM.CONTACT_LIST);
            if(names!=null)return names;
        }catch(Exception ignored){}
        return new String[0];
    }
    static Vector lookup(String term,String book)throws PIMException{
        Vector results=new Vector();
        PIM pim=PIM.getInstance();
        PIMList list=book==null?pim.openPIMList(PIM.CONTACT_LIST,PIM.READ_ONLY):
            pim.openPIMList(PIM.CONTACT_LIST,PIM.READ_ONLY,book);
        try{
            if(!list.isSupportedField(Contact.EMAIL))return results;
            Enumeration all=list.items();
            String query=term.toLowerCase();
            while(all.hasMoreElements()&&results.size()<50){
                Contact item=(Contact)all.nextElement();
                int n=item.countValues(Contact.EMAIL);
                if(n==0)continue;
                String name="";
                if(list.isSupportedField(Contact.FORMATTED_NAME)&&item.countValues(Contact.FORMATTED_NAME)>0)
                    name=item.getString(Contact.FORMATTED_NAME,0);
                if(name.length()==0&&list.isSupportedField(Contact.NAME)&&item.countValues(Contact.NAME)>0){
                    String[] parts=item.getStringArray(Contact.NAME,0);
                    name=(part(parts,Contact.NAME_GIVEN)+" "+part(parts,Contact.NAME_FAMILY)).trim();
                }
                for(int i=0;i<n&&results.size()<50;i++){
                    String email=item.getString(Contact.EMAIL,i).trim();
                    if(Message.address(email)&&(name.toLowerCase().indexOf(query)>=0||email.toLowerCase().indexOf(query)>=0))
                        results.addElement(new String[]{name,email});
                }
            }
        }finally{list.close();}
        return results;
    }
}
