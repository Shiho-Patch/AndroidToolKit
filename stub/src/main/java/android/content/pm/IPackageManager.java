package android.content.pm;

import android.os.Binder;
import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;

import androidx.annotation.RequiresApi;

public interface IPackageManager extends IInterface {

    IPackageInstaller getPackageInstaller()
            throws RemoteException;

    void setApplicationEnabledSetting(String packageName, int newState, int flags, int userId, String callingPackage) throws android.os.RemoteException;

    java.util.List<android.content.pm.PackageInfo> getInstalledPackages(int flags, int userId) throws android.os.RemoteException;

    abstract class Stub extends Binder implements IPackageManager {

        public static IPackageManager asInterface(IBinder obj) {
            throw new UnsupportedOperationException();
        }
    }
}
