package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.util.Log;
import androidx.fragment.app.FragmentActivity;
import dev.xw.androidtoolkit.UpdateDialogFragment;

/**
 * 自动更新管理器
 * 负责应用每次启动时的自动检查更新功能
 * 如果启用自动检查，每次应用启动都会检查更新
 */
public class AutoUpdateManager {
    private static final String TAG = "AutoUpdateManager";
    private static final String PREFS_NAME = "auto_update_prefs";
    private static final String KEY_AUTO_CHECK_ENABLED = "auto_check_enabled";
    private static final String KEY_LAST_VERSION_CODE = "last_version_code";
    
    // 默认启用自动检查
    private static final boolean DEFAULT_AUTO_CHECK_ENABLED = true;
    
    private static AutoUpdateManager instance;
    private final Context context;
    private final SharedPreferences preferences;
    
    // 会话级别的检查标记，防止同一次应用启动中重复检查
    private static boolean hasCheckedInCurrentSession = false;
    
    private AutoUpdateManager(Context context) {
        this.context = context.getApplicationContext();
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        
        // 检查是否是新版本首次运行，如果是则强制开启自动检查更新
        checkAndForceEnableForNewVersion();
    }
    
    /**
     * 检查是否是新版本首次运行，如果是则强制开启自动检查更新
     */
    private void checkAndForceEnableForNewVersion() {
        try {
            PackageInfo pInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            int currentVersionCode = pInfo.versionCode;
            int lastVersionCode = preferences.getInt(KEY_LAST_VERSION_CODE, -1);
            
            if (lastVersionCode != currentVersionCode) {
                Log.d(TAG, "检测到新版本首次运行 (版本码: " + lastVersionCode + " -> " + currentVersionCode + ")，强制开启自动检查更新");
                
                // 强制开启自动检查更新
                preferences.edit()
                        .putBoolean(KEY_AUTO_CHECK_ENABLED, true)
                        .putInt(KEY_LAST_VERSION_CODE, currentVersionCode)
                        .apply();
                
                Log.d(TAG, "已强制开启自动检查更新功能");
            }
        } catch (PackageManager.NameNotFoundException e) {
            Log.e(TAG, "无法获取版本信息，跳过版本检查", e);
        }
    }
    
    /**
     * 获取单例实例
     */
    public static synchronized AutoUpdateManager getInstance(Context context) {
        if (instance == null) {
            instance = new AutoUpdateManager(context);
        }
        return instance;
    }
    
    /**
     * 检查是否应该进行自动更新检查
     * 检查是否启用了自动检查，且当前会话中尚未检查过
     */
    public boolean shouldCheckForUpdate() {
        if (!isAutoCheckEnabled()) {
            Log.d(TAG, "自动检查更新已禁用");
            return false;
        }
        
        if (hasCheckedInCurrentSession) {
            Log.d(TAG, "当前会话已检查过更新，跳过重复检查");
            return false;
        }
        
        Log.d(TAG, "自动检查更新已启用，执行检查");
        return true;
    }
    
    /**
     * 执行自动更新检查
     * 在应用启动时调用，如果启用自动检查则进行更新检查
     */
    public void performAutoUpdateCheck(FragmentActivity activity) {
        if (!shouldCheckForUpdate()) {
            return;
        }
        
        if (!NetworkUtils.isNetworkAvailable(context)) {
            Log.d(TAG, "网络不可用，跳过自动更新检查");
            return;
        }
        
        Log.d(TAG, "开始自动检查更新...");
        
        try {
            PackageInfo pInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            int currentVersionCode = pInfo.versionCode;
            
            // 标记当前会话已经检查过更新
            hasCheckedInCurrentSession = true;
            
            NetworkUtils.checkUpdate()
                .thenAccept(updateInfo -> {
                    // 检查Activity是否仍然有效且未销毁
                    if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                        activity.runOnUiThread(() -> {
                            // 再次检查Activity状态，因为UI线程切换可能有延迟
                            if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                                if (updateInfo.versionCode > currentVersionCode) {
                                    Log.d(TAG, "发现新版本: " + updateInfo.versionName);
                                    // 显示更新对话框
                                    UpdateDialogFragment.newInstance(updateInfo)
                                            .show(activity.getSupportFragmentManager(), "auto_update_dialog");
                                } else {
                                    Log.d(TAG, "当前已是最新版本");
                                }
                            }
                        });
                    }
                })
                .exceptionally(throwable -> {
                    Log.e(TAG, "自动检查更新失败", throwable);
                    return null;
                });
        } catch (PackageManager.NameNotFoundException e) {
            Log.e(TAG, "获取版本信息失败", e);
        }
    }
    
    /**
     * 获取是否启用自动检查
     */
    public boolean isAutoCheckEnabled() {
        return preferences.getBoolean(KEY_AUTO_CHECK_ENABLED, DEFAULT_AUTO_CHECK_ENABLED);
    }
    
    /**
     * 设置是否启用自动检查
     */
    public void setAutoCheckEnabled(boolean enabled) {
        preferences.edit()
                .putBoolean(KEY_AUTO_CHECK_ENABLED, enabled)
                .apply();
        Log.d(TAG, "自动检查更新设置为: " + enabled);
    }

} 