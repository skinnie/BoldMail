package boldhttps;

import java.io.*;
import java.util.*;
import org.bouncycastle.crypto.tls.*;

class Client extends DefaultTlsClient implements TlsAuthentication {
    private final String host;
    String failure;
    Client(String host){this.host=host;}
    public ProtocolVersion getMinimumVersion(){return ProtocolVersion.TLSv12;}
    public int[] getCipherSuites(){
        return new int[]{CipherSuite.TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,
                         CipherSuite.TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256};
    }
    public Hashtable getClientExtensions()throws IOException {
        Hashtable ext=super.getClientExtensions();
        if(ext==null)ext=new Hashtable();
        Vector names=new Vector();
        names.addElement(new ServerName((short)0,host));
        ext.put(TlsExtensionsUtils.EXT_server_name,
            TlsExtensionsUtils.createServerNameExtension(new ServerNameList(names)));
        return ext;
    }
    public TlsAuthentication getAuthentication(){return this;}
    public void notifyServerCertificate(Certificate chain)throws IOException {
        try{Trust.verify(chain,host);}
        catch(IOException e){failure=e.getMessage();throw e;}
    }
    public TlsCredentials getClientCredentials(CertificateRequest r){return null;}
}
