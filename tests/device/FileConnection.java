package javax.microedition.io.file;
import java.io.*;
import java.util.*;
public class FileConnection {
    public static Map<String,ByteArrayOutputStream> files=new HashMap<>();
    private final String url;
    public FileConnection(String s){url=s;}
    public boolean exists(){return files.containsKey(url);}
    public void mkdir(){create();}
    public void create(){files.put(url,new ByteArrayOutputStream());}
    public void delete()throws IOException{files.remove(url);}
    public OutputStream openOutputStream(){return files.get(url);}
    public void close(){}
}
