package dev.xw.androidtoolkit;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.hjq.device.compat.DeviceBrand;
import com.hjq.device.compat.DeviceOs;

@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {
    
    private static final String OLD_PACKAGE_NAME = "com.vapp.app";
    private static final String PREF_NAME = "app_preferences";
    private static final String KEY_HUAWEI_WARNING_SHOWN = "huawei_warning_shown";
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // 检查是否为华为/荣耀设备
        if (isHuaweiOrHonorDevice()) {
            // 检查是否已经提示过
            SharedPreferences prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
            boolean hasShownWarning = prefs.getBoolean(KEY_HUAWEI_WARNING_SHOWN, false);
            
            if (!hasShownWarning) {
                // 首次检测到，显示提示
                showUnsupportedDeviceDialog();
                return;
            } else {
                // 已经提示过，直接继续
                continueToMainActivity();
                return;
            }
        }
        
        // 检查是否安装了旧版本应用
        if (isOldVersionInstalled()) {
            showUninstallOldVersionDialog();
            return;
        }
        
        // 如果是Android 12及以上版本，直接跳转到MainActivity
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            startMainActivity();
            return;
        }
        
        // Android 12以下版本显示自定义启动画面
        setContentView(R.layout.activity_splash);
        
        // 延迟1秒后跳转到MainActivity
        new Handler(Looper.getMainLooper()).postDelayed(this::startMainActivity, 1000);
    }
    
    /**
     * 检查是否为华为或荣耀设备
     */
    private boolean isHuaweiOrHonorDevice() {
        // 检查品牌
        boolean isHuaweiOrHonor = DeviceBrand.isHuaWei() || DeviceBrand.isHonor();
        
        // 检查系统（作为额外验证）
        boolean isHuaweiOs = DeviceOs.isHarmonyOs() || 
                            DeviceOs.isZytOnHarmonyOsNext() || 
                            DeviceOs.isMagicOs() || 
                            DeviceOs.isEmui();
        
        return isHuaweiOrHonor || isHuaweiOs;
    }
    
    /**
     * 显示不支持设备的对话框（MD3风格）
     * 允许用户继续使用，并且只提示一次
     */
    private void showUnsupportedDeviceDialog() {
        new MaterialAlertDialogBuilder(this)
            .setTitle("设备提示")
            .setMessage("检测到您使用的是华为/荣耀设备，部分功能可能无法正常使用。\n\n您可以继续使用应用，但请注意功能限制。")
            .setCancelable(false)  // 禁止点击外部关闭
            .setPositiveButton("知道了", (dialog, which) -> {
                // 保存已提示标记
                SharedPreferences prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
                prefs.edit().putBoolean(KEY_HUAWEI_WARNING_SHOWN, true).apply();
                
                // 继续启动主界面
                continueToMainActivity();
            })
            .show();
    }
    
    /**
     * 继续启动主界面
     */
    private void continueToMainActivity() {
        // 如果是Android 12及以上版本，直接跳转到MainActivity
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            startMainActivity();
            return;
        }
        
        // Android 12以下版本显示自定义启动画面
        setContentView(R.layout.activity_splash);
        
        // 延迟1秒后跳转到MainActivity
        new Handler(Looper.getMainLooper()).postDelayed(this::startMainActivity, 1000);
    }
    
    private void startMainActivity() {
        // 直接启动主界面，不再自动检查更新
        startMainActivityDirectly();
    }
    
    void startMainActivityDirectly() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
    
    /**
     * 检查是否安装了旧版本应用
     */
    private boolean isOldVersionInstalled() {
        try {
            getPackageManager().getPackageInfo(OLD_PACKAGE_NAME, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }
    
    /**
     * 显示卸载旧版本应用的对话框（MD3风格）
     */
    private void showUninstallOldVersionDialog() {
        new MaterialAlertDialogBuilder(this)
            .setTitle("检测到旧版本")
            .setMessage("检测到您安装了旧版本的应用（" + OLD_PACKAGE_NAME + "），请先卸载旧版本后再使用新版本。")
            .setCancelable(false)  // 禁止点击外部关闭
            .setPositiveButton("确定", (dialog, which) -> {
                // 点击确定按钮，退出应用
                finish();
                // 完全退出应用进程
                System.exit(0);
            })
            .show();
    }

} 