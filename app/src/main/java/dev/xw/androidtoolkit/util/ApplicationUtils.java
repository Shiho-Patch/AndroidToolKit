package dev.xw.androidtoolkit.util;

import android.app.Application;
import android.content.Context;
import android.os.Build;

public class ApplicationUtils {

    private static Application sApplication;

    public static void setApplication(Application application) {
        sApplication = application;
    }

    public static Application getApplication() {
        return sApplication;
    }

    public static String getProcessName() {
        return android.os.Process.myProcessName();
    }

    /**
     * 获取当前应用的签名 SHA256 指纹
     */
    public static String getApkSignatureSHA256(Context context) {
        try {
            android.content.pm.PackageManager pm = context.getPackageManager();
            String pkgName = context.getPackageName();
            android.content.pm.PackageInfo packageInfo = pm.getPackageInfo(pkgName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES);
            if (packageInfo.signingInfo != null) {
                android.content.pm.SigningInfo signingInfo = packageInfo.signingInfo;
                android.content.pm.Signature[] signatures = signingInfo.getApkContentsSigners();
                if (signatures.length > 0) {
                    java.security.cert.Certificate cert = getCertificateFromSignature(signatures[0]);
                    if (cert != null) {
                        return getSHA256FromCert((java.security.cert.X509Certificate) cert);
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private static java.security.cert.Certificate getCertificateFromSignature(android.content.pm.Signature signature) {
        try {
            java.io.ByteArrayInputStream input = new java.io.ByteArrayInputStream(signature.toByteArray());
            java.security.cert.CertificateFactory cf = java.security.cert.CertificateFactory.getInstance("X509");
            return cf.generateCertificate(input);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private static String getSHA256FromCert(java.security.cert.X509Certificate cert) {
        try {
            byte[] encoded = cert.getEncoded();
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA256");
            byte[] digest = md.digest(encoded);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02X:", b));
            }
            if (sb.length() > 0) sb.setLength(sb.length() - 1); // 去掉最后一个冒号
            return sb.toString();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
} 