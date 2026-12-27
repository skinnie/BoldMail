package javax.microedition.io;
import javax.microedition.io.file.FileConnection;
public class Connector {
    public static final int READ_WRITE=3;
    public static FileConnection open(String url,int mode){
        return new FileConnection(url);
    }
}
