package dev.xw.androidtoolkit.util;

import android.os.IBinder;
import android.os.RemoteException;
import android.os.ServiceManager;
import rikka.shizuku.ShizukuBinderWrapper;
import rikka.shizuku.SystemServiceHelper;

public class ShizukuSystemServerApi {
    
    public static IBinder getSystemService(String name) throws RemoteException {
        try {
            IBinder binder = SystemServiceHelper.getSystemService(name);
            if (binder == null) {
                throw new RemoteException("无法获取系统服务：" + name);
            }
            return new ShizukuBinderWrapper(binder);
        } catch (Exception e) {
            throw new RemoteException("获取系统服务失败：" + e.getMessage());
        }
    }

    public static IBinder getPackageService() throws RemoteException {
        return getSystemService("package");
    }
} 