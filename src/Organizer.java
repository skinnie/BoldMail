import javax.microedition.pim.*;


final class Organizer {
    static void save(int kind,String title,String notes,long when)throws Exception{
        int type=kind==0?PIM.EVENT_LIST:PIM.TODO_LIST;
        PIMList list=PIM.getInstance().openPIMList(type,PIM.READ_WRITE);
        try{
            PIMItem item;
            int subject,note;
            if(kind==0){
                item=((EventList)list).createEvent();
                item.addDate(Event.START,PIMItem.ATTR_NONE,when);
                item.addDate(Event.END,PIMItem.ATTR_NONE,when+3600000);
                subject=Event.SUMMARY;note=Event.NOTE;
            }else{
                item=((ToDoList)list).createToDo();
                subject=ToDo.SUMMARY;note=ToDo.NOTE;
            }
            item.addString(subject,PIMItem.ATTR_NONE,title);
            if(notes.length()>0)item.addString(note,PIMItem.ATTR_NONE,notes);
            item.commit();
        }finally{try{list.close();}catch(Exception ignored){}}
    }
}
