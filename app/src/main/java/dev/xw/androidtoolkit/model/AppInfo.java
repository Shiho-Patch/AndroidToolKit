package dev.xw.androidtoolkit.model;

import android.content.pm.ApplicationInfo;

/**
 * 应用信息数据模型
 * 包含应用的基本信息、版本信息、权限信息等
 */
public class AppInfo {
    /** 应用包名 */
    public String packageName;
    
    /** 应用显示名称 */
    public String appName;
    
    /** 版本名称 */
    public String versionName;
    
    /** 版本号 */
    public int versionCode;
    
    /** 是否为系统应用 */
    public boolean isSystemApp;
    
    /** 应用图标 */
    public android.graphics.drawable.Drawable icon;
    
    /** 应用信息对象 */
    public ApplicationInfo applicationInfo;
    
    /** APK文件路径 */
    public String apkPath;
    
    /** 数据目录路径 */
    public String dataDir;
    
    /** APK文件大小（字节） */
    public long apkSize;
    
    /** 目标SDK版本 */
    public int targetSdkVersion;
    
    /** 最低SDK版本 */
    public int minSdkVersion;
    
    /** 安装时间 */
    public long installTime;
    
    /** 应用权限列表 */
    public String[] permissions;
    
    /** 是否已启用 */
    public boolean isEnabled;
    
    /** 是否已被双开 */
    public boolean isCloned = false;
    
    /** 是否禁用网络 */
    public boolean isNetworkBlocked = false;
    
    /** 应用UID */
    public int uid = -1;
    
    /**
     * 构造函数
     */
    public AppInfo() {
        // 设置默认值
        this.permissions = new String[0];
        this.isEnabled = true;
        this.isCloned = false;
        this.isNetworkBlocked = false;
        this.uid = -1;
    }
    
    /**
     * 获取版本信息的格式化字符串
     * @return 格式化的版本信息
     */
    public String getVersionString() {
        return String.format("v%s (%d)", versionName != null ? versionName : "未知", versionCode);
    }
    
    /**
     * 获取SDK信息的格式化字符串
     * @return 格式化的SDK信息
     */
    public String getSdkString() {
        if (minSdkVersion > 0) {
            return String.format("SDK %d→%d", minSdkVersion, targetSdkVersion);
        } else {
            return String.format("SDK 加载中→%d", targetSdkVersion);
        }
    }
    
    /**
     * 获取应用状态的格式化字符串
     * @return 状态字符串
     */
    public String getStatusString() {
        return isEnabled ? "已启用" : "已禁用";
    }
    
    /**
     * 获取双开状态的格式化字符串
     * @return 双开状态字符串
     */
    public String getCloneStatusString() {
        return isCloned ? "已双开" : "未双开";
    }
    
    /**
     * 获取网络状态的格式化字符串
     * @return 网络状态字符串
     */
    public String getNetworkStatusString() {
        return isNetworkBlocked ? "已禁用" : "已允许";
    }
    
    /**
     * 获取UID信息的格式化字符串
     * @return 格式化的UID信息
     */
    public String getUidString() {
        return uid >= 0 ? "UID: " + uid : "UID: 未知";
    }
    
    /**
     * 获取完整的应用信息字符串，用于复制到剪贴板
     * @return 完整的应用信息
     */
    public String getFullInfoString() {
        if (minSdkVersion > 0) {
            return String.format(
                "包名: %s\n应用名: %s\n版本: %s\nUID: %d\nSDK版本: 最低%d / 目标%d\n状态: %s\n双开状态: %s\n网络状态: %s",
                packageName,
                appName,
                getVersionString(),
                uid,
                minSdkVersion,
                targetSdkVersion,
                getStatusString(),
                getCloneStatusString(),
                getNetworkStatusString()
            );
        } else {
            return String.format(
                "包名: %s\n应用名: %s\n版本: %s\nUID: %d\nSDK版本: 目标%d\n状态: %s\n双开状态: %s\n网络状态: %s",
                packageName,
                appName,
                getVersionString(),
                uid,
                targetSdkVersion,
                getStatusString(),
                getCloneStatusString(),
                getNetworkStatusString()
            );
        }
    }
}
