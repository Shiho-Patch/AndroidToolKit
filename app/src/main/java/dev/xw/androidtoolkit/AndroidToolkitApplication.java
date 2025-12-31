package dev.xw.androidtoolkit;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.google.android.material.color.DynamicColors;
import dev.xw.androidtoolkit.util.ApplicationUtils;
import dev.xw.androidtoolkit.util.ThemeManager;
import org.lsposed.hiddenapibypass.HiddenApiBypass;

public class AndroidToolkitApplication extends Application {
    private static final String TAG = "AndroidToolkitApp";
    private static final String PREF_NAME = "androidtoolkit_prefs";
    
    private static final String KEY_WRITE_SETTINGS_CHECKED = "write_settings_checked";
    private static final String KEY_USAGE_STATS_CHECKED = "usage_stats_checked";
    private static final String KEY_FIRST_INSTALL_CHECKED = "first_install_checked";

    @Override
    public void onCreate() {
        super.onCreate();
        
        // 初始化HiddenApiBypass，绕过Android隐藏API限制
        // 这是WiFi密码获取等功能必需的
        try {
            HiddenApiBypass.addHiddenApiExemptions("L");
            Log.i(TAG, "HiddenApiBypass初始化成功");
        } catch (Exception e) {
            Log.e(TAG, "HiddenApiBypass初始化失败", e);
        }
        
        ApplicationUtils.setApplication(this);
        
        // 初始化主题管理器
        ThemeManager themeManager = ThemeManager.getInstance(this);
        themeManager.initTheme(this);
        
        // 如果启用了动态颜色且设备支持，应用Material You
        if (themeManager.isUseDynamicColors() && dev.xw.androidtoolkit.util.MonetColorUtils.isMonetAvailable()) {
            DynamicColors.applyToActivitiesIfAvailable(this);
        }
    }

    public boolean isWriteSettingsChecked() {
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_WRITE_SETTINGS_CHECKED, false);
    }

    public void setWriteSettingsChecked(boolean checked) {
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_WRITE_SETTINGS_CHECKED, checked).apply();
    }

    public boolean isUsageStatsChecked() {
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_USAGE_STATS_CHECKED, false);
    }

    public void setUsageStatsChecked(boolean checked) {
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_USAGE_STATS_CHECKED, checked).apply();
    }

    public boolean isFirstInstallChecked() {
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_FIRST_INSTALL_CHECKED, false);
    }

    public void setFirstInstallChecked() {
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_FIRST_INSTALL_CHECKED, true).apply();
    }
}
