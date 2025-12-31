package dev.xw.androidtoolkit;

import dev.xw.androidtoolkit.R;

import static android.content.pm.PackageManager.PERMISSION_GRANTED;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import android.view.MenuItem;
import com.google.android.material.navigation.NavigationBarView;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Toast;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.color.DynamicColors;
import dev.xw.androidtoolkit.util.AgreementManager;
import dev.xw.androidtoolkit.util.AppShortcutsManager;
import dev.xw.androidtoolkit.util.AutoUpdateManager;
import dev.xw.androidtoolkit.util.MonetColorUtils;
import dev.xw.androidtoolkit.util.NoticeManager;
import dev.xw.androidtoolkit.util.ThemeManager;
import rikka.shizuku.Shizuku;
import androidx.activity.OnBackPressedCallback;

public class MainActivity extends AppCompatActivity implements AgreementDialogFragment.AgreementListener {
    
    private static final String TAG = "MainActivity";
    private static final int REQUEST_CODE_SHIZUKU_PERMISSION = 1000;
    private boolean isShizukuChecked = false;
    private NavController navController;
    
    private final Shizuku.OnBinderReceivedListener BINDER_RECEIVED_LISTENER = () -> {
        if (Shizuku.isPreV11()) {
            Toast.makeText(this, "Shizuku pre-v11 不支持", Toast.LENGTH_SHORT).show();
        } else {
            checkShizukuPermission();
        }
    };

    private final Shizuku.OnBinderDeadListener BINDER_DEAD_LISTENER = () -> {
        Toast.makeText(this, "Shizuku 连接断开", Toast.LENGTH_SHORT).show();
    };

    private final Shizuku.OnRequestPermissionResultListener REQUEST_PERMISSION_RESULT_LISTENER = this::onRequestPermissionsResult;

    static {
        System.loadLibrary("androidtoolkit_native");
    }
    
    public static native String getCorrectSha256FromNative();
    public static native boolean checkPackageAndVersionNative(String packageName, int versionCode);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (!checkPackageAndVersionNative(getPackageName(), BuildConfig.VERSION_CODE)) {
            android.os.Process.killProcess(android.os.Process.myPid());
            return;
        }
        if (BuildConfig.ENABLE_SIGNATURE_CHECK) {
            String correctSha256 = getCorrectSha256FromNative();
            String currentSha256 = dev.xw.androidtoolkit.util.ApplicationUtils.getApkSignatureSHA256(this);
            if (!correctSha256.equalsIgnoreCase(currentSha256)) {
                android.os.Process.killProcess(android.os.Process.myPid());
                return;
            }
        }
        
        // 应用莫奈取色主题
        ThemeManager themeManager = ThemeManager.getInstance(this);
        
        // 如果启用了动态颜色且设备支持，应用Material You
        if (themeManager.isUseDynamicColors() && MonetColorUtils.isMonetAvailable()) {
            DynamicColors.applyToActivityIfAvailable(this);
        } else {
            // 否则使用预定义主题
            themeManager.applyTheme(this);
        }
        
        // 主题变更标记将在handleAutoUpdateCheck中处理
        
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 检查用户是否已同意协议
        if (!AgreementManager.isAgreementAccepted(this)) {
            showAgreementDialog();
            return; // 等待用户同意协议后再继续初始化
        }
        
        initializeApp();
    }
    
    /**
     * 初始化应用
     */
    private void initializeApp() {
        // Set up NavController
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            NavigationBarView bottomNav = findViewById(R.id.bottom_navigation);
            NavigationUI.setupWithNavController(bottomNav, navController);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {
                    if (!navController.popBackStack()) {
                        finish();
                    }
                }
            });
        }

        Shizuku.addBinderReceivedListenerSticky(BINDER_RECEIVED_LISTENER);
        Shizuku.addBinderDeadListener(BINDER_DEAD_LISTENER);
        Shizuku.addRequestPermissionResultListener(REQUEST_PERMISSION_RESULT_LISTENER);

        // 设置状态栏 - 延迟调用以确保主题已完全应用
        getWindow().getDecorView().post(() -> setupStatusBar());
        
        // 显示主内容
        showMainContent();
        
        // 延迟1秒后执行自动更新检查，确保页面完全加载
        performDelayedAutoUpdateCheck();
        
        // 延迟1.5秒后执行通知检查，避免与更新检查冲突
        performDelayedNoticeCheck();
        
        // 初始化动态快捷方式
        AppShortcutsManager.initializeDynamicShortcuts(this);
        
        // 处理App Shortcuts intent
        handleShortcutIntent(getIntent());
    }
    
    /**
     * 显示用户协议和隐私政策对话框
     */
    private void showAgreementDialog() {
        AgreementDialogFragment dialogFragment = new AgreementDialogFragment();
        dialogFragment.show(getSupportFragmentManager(), "AgreementDialog");
    }

    private void setupStatusBar() {
        // 设置为false，让Fragment中的WindowInsets监听器能够接收到完整的insets信息
        // Fragment会通过代码完整处理顶部和底部的安全边距
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        
        // 导航栏透明
        getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
        
        // 状态栏颜色和图标颜色由主题自动处理
        // 在themes.xml和themes_predefined.xml中已设置了状态栏颜色和图标颜色
    }
    
    // 使用MonetColorUtils.isColorLight()替代

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        setupStatusBar();
    }
    
    /**
     * 刷新当前主题
     * 通过重新创建Activity来应用主题变化
     */
    public void refreshTheme() {
        Log.d(TAG, "刷新主题");
        ThemeManager.getInstance(this).refreshTheme(this);
    }

    public void showMainContent() {
        findViewById(R.id.main_content_container).setVisibility(View.VISIBLE);

        // 如果NavController为空，重新设置
        if (navController == null) {
            NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                    .findFragmentById(R.id.nav_host_fragment);
            if (navHostFragment != null) {
                navController = navHostFragment.getNavController();
                NavigationBarView bottomNav = findViewById(R.id.bottom_navigation);
                NavigationUI.setupWithNavController(bottomNav, navController);
            }
        }

        // 强制刷新主题
        getDelegate().applyDayNight();
        // 不在这里调用setupStatusBar()，避免覆盖主题设置的状态栏颜色
        // setupStatusBar(); // 移除这个调用
    }

    public void hideBottomNavigation() {
        findViewById(R.id.bottom_navigation).setVisibility(View.GONE);
    }

    public void showBottomNavigation() {
        findViewById(R.id.bottom_navigation).setVisibility(View.VISIBLE);
    }



    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleShortcutIntent(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Shizuku.removeBinderReceivedListener(BINDER_RECEIVED_LISTENER);
        Shizuku.removeBinderDeadListener(BINDER_DEAD_LISTENER);
        Shizuku.removeRequestPermissionResultListener(REQUEST_PERMISSION_RESULT_LISTENER);
    }

    @Override
    public void onBackPressed() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            if (!navController.popBackStack()) {
                super.onBackPressed();
            }
        }
    }

    private void checkShizukuPermission() {
        if (Shizuku.isPreV11()) {
            Toast.makeText(this, "Shizuku pre-v11 不支持", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            if (Shizuku.checkSelfPermission() == PERMISSION_GRANTED) {
                Toast.makeText(this, "Shizuku 权限已授予", Toast.LENGTH_SHORT).show();
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                Toast.makeText(this, "用户拒绝了Shizuku权限", Toast.LENGTH_SHORT).show();
            } else {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU_PERMISSION);
            }
        } catch (Throwable e) {
            Toast.makeText(this, "Shizuku 权限检查失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void onRequestPermissionsResult(int requestCode, int grantResult) {
        if (requestCode == REQUEST_CODE_SHIZUKU_PERMISSION) {
            if (grantResult == PERMISSION_GRANTED) {
                Toast.makeText(this, "Shizuku 权限授予成功！", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Shizuku 权限被拒绝，部分功能可能无法使用", Toast.LENGTH_LONG).show();
            }
        }
    }
    
    /**
     * 用户同意协议的回调
     */
    @Override
    public void onAgree() {
        // 保存用户同意状态
        AgreementManager.setAgreementAccepted(this, true);
        // 初始化应用
        initializeApp();
    }
    
    /**
     * 用户不同意协议的回调
     */
    @Override
    public void onDisagree() {
        // 用户不同意协议，退出应用
        Toast.makeText(this, "您需要同意用户协议和隐私政策才能使用本应用", Toast.LENGTH_LONG).show();
        finish();
    }
    

    
    /**
     * 延迟执行自动更新检查
     * 在页面完全加载1秒后执行，提升用户体验
     */
    private void performDelayedAutoUpdateCheck() {
        // 使用Handler延迟1秒后执行自动更新检查
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            performAutoUpdateCheck();
        }, 1000);
    }
    
    /**
     * 执行自动更新检查
     * 通过AutoUpdateManager的会话标记机制自动防止重复检查
     */
    private void performAutoUpdateCheck() {
        try {
            Log.d(TAG, "尝试执行自动更新检查");
            AutoUpdateManager.getInstance(this).performAutoUpdateCheck(this);
        } catch (Exception e) {
            Log.e(TAG, "自动更新检查出错", e);
        }
    }
    
    /**
     * 延迟执行通知检查
     * 在页面完全加载1.5秒后执行，避免与更新检查冲突
     */
    private void performDelayedNoticeCheck() {
        // 使用Handler延迟1.5秒后执行通知检查
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            performNoticeCheck();
        }, 1500);
    }
    
    /**
     * 执行通知检查
     * 通过NoticeManager的会话标记机制自动防止重复检查
     */
    private void performNoticeCheck() {
        try {
            Log.d(TAG, "尝试执行通知检查");
            NoticeManager.getInstance(this).performNoticeCheck(this);
        } catch (Exception e) {
            Log.e(TAG, "通知检查出错", e);
        }
    }
    
    /**
     * 处理App Shortcuts的Intent
     */
    private void handleShortcutIntent(Intent intent) {
        if (intent == null || navController == null) {
            return;
        }
        
        Uri data = intent.getData();
        if (data != null) {
            String scheme = data.getScheme();
            String host = data.getHost();
            
            if ("androidtoolkit".equals(scheme)) {
                Log.d(TAG, "处理快捷方式: " + host);
                
                // 延迟导航以确保界面已完全初始化
                getWindow().getDecorView().post(() -> {
                    try {
                        switch (host) {
                            case "quickcommand":
                                // 导航到快速命令页面 - 直接导航
                                navController.navigate(R.id.shizukuExecutorFragment);
                                // 报告快捷方式使用
                                AppShortcutsManager.reportShortcutUsed(this, AppShortcutsManager.SHORTCUT_QUICK_COMMAND);
                                break;
                                
                            case "developeroptions":
                                // 开发者选项功能 - 直接启动外部Activity
                                try {
                                    Intent developerIntent = new Intent();
                                    developerIntent.setComponent(new ComponentName("com.android.settings", "com.android.settings.Settings$DevelopmentSettingsActivity"));
                                    // developerIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    startActivity(developerIntent);
                                    // 报告快捷方式使用
                                    AppShortcutsManager.reportShortcutUsed(this, AppShortcutsManager.SHORTCUT_DEVELOPER_OPTIONS);
                                } catch (Exception e) {
                                    Toast.makeText(this, "打开开发者选项失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                }
                                break;
                                
                            case "appmanager":
                                // APP管理功能 - 直接导航到APP管理页面
                                navController.navigate(R.id.appManagerFragment);
                                // 报告快捷方式使用
                                AppShortcutsManager.reportShortcutUsed(this, AppShortcutsManager.SHORTCUT_APP_MANAGER);
                                break;
                                
                            case "backgroundstyle":
                                // 后台样式修改功能 - 直接启动外部Activity
                                try {
                                    Intent backgroundStyleIntent = new Intent();
                                    backgroundStyleIntent.setComponent(new ComponentName("com.vivo.recents", "com.vivo.recents.settings.RecentSettingsActivity"));
                                    // backgroundStyleIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                    startActivity(backgroundStyleIntent);
                                    // 报告快捷方式使用
                                    AppShortcutsManager.reportShortcutUsed(this, AppShortcutsManager.SHORTCUT_BACKGROUND_STYLE);
                                } catch (Exception e) {
                                    Toast.makeText(this, "打开后台样式设置失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                }
                                break;
                                
                            default:
                                Log.w(TAG, "未知的快捷方式: " + host);
                                break;
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "处理快捷方式时出错: " + e.getMessage(), e);
                    }
                });
            }
        }
    }
} 