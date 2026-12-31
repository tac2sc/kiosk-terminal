package local.kiosktmux;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.Base64;
final class Trust {
 static String fingerprint(byte[] key) throws Exception {return "SHA256:"+Base64.getEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(key));}
 static String read(File f) throws IOException {try(DataInputStream in=new DataInputStream(new FileInputStream(f))){if(f.length()>128)throw new IOException("Invalid trust record");byte[] b=new byte[(int)f.length()];in.readFully(b);return new String(b,"UTF-8");}}
 static synchronized boolean check(File dir,String endpoint,byte[] key) throws Exception {
  String name=Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(endpoint.getBytes("UTF-8")));
  File file=new File(dir,"ssh-trust-"+name); String actual=fingerprint(key);
  if(file.exists()) return actual.equals(read(file));
  File temp=File.createTempFile("ssh-trust-", ".tmp",dir);
  try {try(FileOutputStream out=new FileOutputStream(temp)){out.write(actual.getBytes("UTF-8"));out.getFD().sync();} if(!temp.renameTo(file))throw new IOException("Cannot persist SSH trust");return true;}finally{temp.delete();}
 }
}
