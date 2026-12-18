import com.android.apksig.*;
import java.io.File;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.List;
class PackageApp {
 public static void main(String[] args)throws Exception{
  var pass="android".toCharArray();
  var keys=KeyStore.getInstance(new File(args[0]),pass);
  var entry=(KeyStore.PrivateKeyEntry)keys.getEntry("androiddebugkey",new KeyStore.PasswordProtection(pass));
  var signer=new ApkSigner.SignerConfig.Builder("local",entry.getPrivateKey(),List.of((X509Certificate)entry.getCertificate())).build();
  var out=new File("PawPal.apk");
  new ApkSigner.Builder(List.of(signer)).setInputApk(new File("build/resources.apk")).setOutputApk(out).build().sign();
  var report=new ApkVerifier.Builder(out).build().verify();
  if(!report.isVerified())throw new IllegalStateException(report.getErrors().toString());
  System.out.println("APK verified. v2="+report.isVerifiedUsingV2Scheme()+", v3="+report.isVerifiedUsingV3Scheme());
 }
}
