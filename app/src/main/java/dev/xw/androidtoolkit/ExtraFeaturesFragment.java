package dev.xw.androidtoolkit;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.navigation.Navigation;
import android.os.Handler;
import rikka.shizuku.Shizuku;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import rikka.shizuku.ShizukuRemoteProcess;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.Build;
import android.os.BatteryManager;
import android.content.Context;
import android.content.IntentFilter;
import android.widget.Toast;
import rikka.shizuku.ShizukuBinderWrapper;
import rikka.shizuku.SystemServiceHelper;
import android.os.IPowerManager;
import dev.xw.androidtoolkit.util.ShizukuShellUtils;
import dev.xw.androidtoolkit.util.ShizukuStatusHelper;
import dev.xw.androidtoolkit.util.BatteryUtils;
import dev.xw.androidtoolkit.util.MusicWidgetUtils;
import com.google.android.material.card.MaterialCardView;
import android.content.Intent;
import android.content.ComponentName;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.net.Uri;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import dev.xw.androidtoolkit.util.MonetColorUtils;
import dev.xw.androidtoolkit.util.ThemeManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import dev.xw.androidtoolkit.util.WindowInsetsUtils;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.text.Editable;
import android.text.TextWatcher;
import com.google.android.material.checkbox.MaterialCheckBox;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import dev.xw.androidtoolkit.model.PartitionInfo;
import dev.xw.androidtoolkit.adapter.PartitionAdapter;
import dev.xw.androidtoolkit.util.ScreenLockUtils;
import com.google.android.material.slider.Slider;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import com.hjq.device.compat.DeviceBrand;
import android.content.SharedPreferences;

public class ExtraFeaturesFragment extends Fragment {
    private TextView tvShizukuStatus;
    private TextView tvShizukuVersion;
    private ImageView ivShizukuStatusIcon;
    private TextView tvStatusTitle;
    
    // 需要根据Shizuku状态控制的功能项
    private View layoutScreenLockControl;
    private View layoutMusicWidget;
    private View layoutBatterySpoof;
    private View layoutShellExecutor;
    private View layoutReboot;
    private View layoutAppManager;
    private View layoutPartitionManager;
    private View layoutWifiPassword;
    private View layoutClockSeconds;
    private MaterialSwitch switchClockSeconds;
    private View dividerWifiClock;
    
    // 需要根据包存在状态控制的功能项
    private View layoutVersionTest;
    private View layoutBackgroundStyle;
    private View layoutDetailedDeviceInfo;
    private View layout5gDev;
    private View layoutEngineerMenu;
    
    // 设备改名功能项（依赖Shizuku）
    private View layoutDeviceRename;
    
    // vivo专属功能区域
    private TextView tvVivoFeaturesTitle;
    private View cardVivoFeaturesGroup1;
    private View cardVivoFeaturesGroup2;
    private View cardVivoFeaturesGroup3;
    private TextView tvGeneralFeaturesTitle;
    
    // xiaomi专属功能区域
    private TextView tvXiaomiFeaturesTitle;
    private View cardXiaomiFeaturesGroup1;
    private View layoutBlockSystemUpdate;
    private MaterialSwitch switchBlockSystemUpdate;
    
    // 用于异步加载应用列表
    private ExecutorService executor;
    private Handler mainHandler;
    
    // 连续点击计数器和时间戳
    private int clickCount = 0;
    private long lastClickTime = 0;
    private static final int CLICK_THRESHOLD = 5; // 需要点击5次
    private static final long CLICK_TIMEOUT = 2000; // 2秒内
    
    // vivo专属功能是否强制显示
    private boolean forceShowVivoFeatures = false;
    
    // xiaomi专属功能是否强制显示
    private boolean forceShowXiaomiFeatures = false;

    private final Shizuku.OnBinderReceivedListener BINDER_RECEIVED_LISTENER = () -> {
        // 切换到UI线程执行，并添加适当延迟确保状态稳定
        if (mainHandler != null) {
            mainHandler.postDelayed(this::updateShizukuStatus, 100);
        }
    };
    
    private final Shizuku.OnBinderDeadListener BINDER_DEAD_LISTENER = () -> {
        // 切换到UI线程执行
        if (mainHandler != null) {
            mainHandler.post(this::updateShizukuStatus);
        }
    };
    
    private final Shizuku.OnRequestPermissionResultListener REQUEST_PERMISSION_RESULT_LISTENER = (requestCode, grantResult) -> {
        // 切换到UI线程执行，并添加适当延迟确保权限状态稳定
        if (mainHandler != null) {
            mainHandler.postDelayed(this::updateShizukuStatus, 200);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_extra_features, container, false);
        
        // 初始化异步处理相关组件
        executor = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());
        
        // 应用优化的WindowInsets处理，减少底部边距避免过多空白
        WindowInsetsUtils.applyWindowInsets(
            view, 
            R.id.app_bar_layout, 
            R.id.scroll_view_extra_features, 
            "ExtraFeaturesFragment",
            WindowInsetsUtils.StandardInsetConfig.create()
                .setBottomNavBarHeightDp(0)        // 不需要为底部导航栏预留空间
                .setBottomExtraPaddingDp(8)        // 减少额外底部边距从24dp到8dp
        );
        
        // 初始化视图
        tvShizukuStatus = view.findViewById(R.id.tv_shizuku_status);
        tvShizukuVersion = view.findViewById(R.id.tv_shizuku_version);
        ivShizukuStatusIcon = view.findViewById(R.id.iv_shizuku_status_icon);
        tvStatusTitle = view.findViewById(R.id.tv_status_title);
        layoutScreenLockControl = view.findViewById(R.id.layout_screen_lock_control);
        layoutMusicWidget = view.findViewById(R.id.layout_music_widget);
        layoutBatterySpoof = view.findViewById(R.id.layout_battery_spoof);
        layoutShellExecutor = view.findViewById(R.id.layout_shell_executor);
        layoutReboot = view.findViewById(R.id.layout_reboot);
        layoutAppManager = view.findViewById(R.id.layout_app_manager);
        layoutPartitionManager = view.findViewById(R.id.layout_partition_manager);
        layoutWifiPassword = view.findViewById(R.id.layout_wifi_password);
        layoutClockSeconds = view.findViewById(R.id.layout_clock_seconds);
        switchClockSeconds = view.findViewById(R.id.switch_clock_seconds);
        dividerWifiClock = view.findViewById(R.id.divider_wifi_clock);
        layoutVersionTest = view.findViewById(R.id.layout_version_test);
        layoutBackgroundStyle = view.findViewById(R.id.layout_background_style);
        layoutDetailedDeviceInfo = view.findViewById(R.id.layout_detailed_device_info);
        layout5gDev = view.findViewById(R.id.layout_5g_dev);
        layoutEngineerMenu = view.findViewById(R.id.layout_engineer_menu);
        layoutDeviceRename = view.findViewById(R.id.layout_device_rename);
        View layoutDeviceInfo = view.findViewById(R.id.layout_device_info);
        View layoutStatusbarIcons = view.findViewById(R.id.layout_statusbar_icons);
        View layoutAudioFx = view.findViewById(R.id.layout_audio_fx);
        View layoutDeveloperOptions = view.findViewById(R.id.layout_developer_options);
        MaterialCardView cardShizukuStatus = view.findViewById(R.id.card_shizuku_status);
        
        // 初始化vivo专属功能区域视图
        tvVivoFeaturesTitle = view.findViewById(R.id.tv_vivo_features_title);
        cardVivoFeaturesGroup1 = view.findViewById(R.id.card_vivo_features_group1);
        cardVivoFeaturesGroup2 = view.findViewById(R.id.card_vivo_features_group2);
        cardVivoFeaturesGroup3 = view.findViewById(R.id.card_vivo_features_group3);
        tvGeneralFeaturesTitle = view.findViewById(R.id.tv_general_features_title);
        
        // 初始化xiaomi专属功能区域视图
        tvXiaomiFeaturesTitle = view.findViewById(R.id.tv_xiaomi_features_title);
        cardXiaomiFeaturesGroup1 = view.findViewById(R.id.card_xiaomi_features_group1);
        layoutBlockSystemUpdate = view.findViewById(R.id.layout_block_system_update);
        switchBlockSystemUpdate = view.findViewById(R.id.switch_block_system_update);

        // 注册Shizuku事件监听
        Shizuku.addBinderReceivedListenerSticky(BINDER_RECEIVED_LISTENER);
        Shizuku.addBinderDeadListener(BINDER_DEAD_LISTENER);
        Shizuku.addRequestPermissionResultListener(REQUEST_PERMISSION_RESULT_LISTENER);
        updateShizukuStatus(); // 初始化显示

        // Shizuku服务卡片点击事件
        cardShizukuStatus.setOnClickListener(v -> {
            // 检查Shizuku是否已安装
            if (ShizukuShellUtils.isShizukuInstalled(requireContext())) {
                // 已安装，打开Shizuku应用
                try {
                    Intent intent = requireContext().getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
                    if (intent != null) {
                        startActivity(intent);
                    } else {
                        showToast("打开Shizuku应用失败");
                    }
                } catch (Exception e) {
                    showToast("打开Shizuku应用失败: " + e.getMessage());
                }
            } else {
                // 未安装，显示下载询问对话框
                showShizukuDownloadDialog();
            }
        });

        // 设备信息点击事件
        layoutDeviceInfo.setOnClickListener(v -> {
            Navigation.findNavController(v).navigate(R.id.action_nav_extra_features_to_deviceInfoFragment);
        });

        // 重启选项点击事件
        layoutReboot.setOnClickListener(v -> {
            if (!ShizukuShellUtils.isShizukuAvailable()) {
                showShizukuUnavailableToast();
                return;
            }
            showRebootDialog();
        });

        // Shell执行器点击事件
        layoutShellExecutor.setOnClickListener(v -> {
            if (!ShizukuShellUtils.isShizukuAvailable()) {
                showShizukuUnavailableToast();
                return;
            }
            Navigation.findNavController(v).navigate(R.id.action_nav_extra_features_to_shizukuExecutorFragment);
        });

        // 应用管理点击事件
        layoutAppManager.setOnClickListener(v -> {
            if (!ShizukuShellUtils.isShizukuAvailable()) {
                showShizukuUnavailableToast();
                return;
            }
            Navigation.findNavController(v).navigate(R.id.action_nav_extra_features_to_appManagerFragment);
        });

        // 分区管理点击事件
        layoutPartitionManager.setOnClickListener(v -> {
            if (!ShizukuShellUtils.isShizukuAvailable()) {
                showShizukuUnavailableToast();
                return;
            }
            showPartitionManagerDialog();
        });

        // 锁屏控制点击事件
        layoutScreenLockControl.setOnClickListener(v -> {
            if (!ShizukuShellUtils.isShizukuAvailable()) {
                showShizukuUnavailableToast();
                return;
            }
            showScreenLockControlDialog();
        });

        // 原子随身听点击事件
        layoutMusicWidget.setOnClickListener(v -> {
            if (!ShizukuShellUtils.isShizukuAvailable()) {
                showShizukuUnavailableToast();
                return;
            }
            if (!isPackageInstalled("com.vivo.musicwidgetmix")) {
                showToast("您的设备不支持原子随身听功能 (缺少系统组件)");
                return;
            }
            showMusicWidgetDialog();
        });
        
        // 电量伪装点击事件
        layoutBatterySpoof.setOnClickListener(v -> {
            if (!ShizukuShellUtils.isShizukuAvailable()) {
                showShizukuUnavailableToast();
                return;
            }
            showBatterySpoofDialog();
        });

        // 状态栏图标点击事件
        layoutStatusbarIcons.setOnClickListener(v -> {
            if (!ShizukuShellUtils.isShizukuAvailable()) {
                showShizukuUnavailableToast();
                return;
            }
            showStatusbarIconsDialog();
        });

        // 版本测试点击事件
        layoutVersionTest.setOnClickListener(v -> 
            launchActivityWithDialCode("com.vos.user.vit", "com.vos.user.vit.VersionTestScreen", "版本测试", null, "*#225#")
        );

        // 开发者选项点击事件
        layoutDeveloperOptions.setOnClickListener(v -> 
            launchActivity("com.android.settings", "com.android.settings.Settings$DevelopmentSettingsActivity", "开发者选项",null)
        );
        
        // 后台样式修改点击事件
        layoutBackgroundStyle.setOnClickListener(v -> 
            launchActivity("com.vivo.recents", "com.vivo.recents.settings.RecentSettingsActivity", "后台样式设置",null)
        );

        // 深空音效点击事件
        layoutAudioFx.setOnClickListener(v -> 
            launchActivity("com.vivo.audiofx", "com.vivo.audiofx.controlpanel.MainActivity", "深空音效", intent -> {
                intent.putExtra("android.media.extra.AUDIO_SESSION", 0);
                intent.putExtra("android.media.extra.PACKAGE_NAME", requireContext().getPackageName());
                intent.putExtra("android.media.extra.CONTENT_TYPE", 0);
            })
        );

        // 详细设备信息点击事件
        layoutDetailedDeviceInfo.setOnClickListener(v -> 
            launchActivityWithDialCode("com.vos.user.vit", "com.vos.user.vit.ImageImeiInfo", "详细设备信息", null, "*#09#")
        );

        // 5G开关选项点击事件
        layout5gDev.setOnClickListener(v -> 
            launchActivityWithDialCode("com.android.phone", "com.android.phone.ShowOrHideOnly2G", "5G开关选项", null, "*#*#2288#*#*")
        );

        // 工程菜单点击事件
        layoutEngineerMenu.setOnClickListener(v -> 
            launchActivityWithDialCode("com.vos.user.vit", "com.vos.user.vit.EngineerMode", "工程菜单", null, "*#228#")
        );

        // WiFi密码查看点击事件
        layoutWifiPassword.setOnClickListener(v -> {
            if (!ShizukuShellUtils.isShizukuAvailable()) {
                showShizukuUnavailableToast();
                return;
            }
            
            // 检查Android版本
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
                showToast("WiFi密码查看功能需要Android 10或更高版本");
                return;
            }
            
            // 导航到WiFi密码查看页面
            Navigation.findNavController(v).navigate(R.id.action_nav_extra_features_to_wifiPasswordFragment);
        });

        // 时钟显秒功能初始化和点击事件
        initClockSecondsFeature();
        
        // 阻止系统包下载功能初始化和点击事件
        initBlockSystemUpdateFeature();

        // 设备改名点击事件
        layoutDeviceRename.setOnClickListener(v -> {
            if (!ShizukuShellUtils.isShizukuAvailable()) {
                showShizukuUnavailableToast();
                return;
            }
            showDeviceRenameDialog();
        });
        
        // 通用功能标题点击事件（隐藏功能：连续点击显示vivo和xiaomi专属功能）
        tvGeneralFeaturesTitle.setOnClickListener(v -> {
            long currentTime = System.currentTimeMillis();
            
            // 如果距离上次点击超过2秒，重置计数器
            if (currentTime - lastClickTime > CLICK_TIMEOUT) {
                clickCount = 0;
            }
            
            clickCount++;
            lastClickTime = currentTime;
            
            // 如果达到点击次数阈值
            if (clickCount >= CLICK_THRESHOLD) {
                clickCount = 0;
                forceShowVivoFeatures = !forceShowVivoFeatures;
                forceShowXiaomiFeatures = !forceShowXiaomiFeatures;
                
                // 更新vivo和xiaomi专属功能的显示状态
                updateVivoFeaturesVisibility();
                updateXiaomiFeaturesVisibility();
                
                String message = forceShowVivoFeatures ? 
                    "已强制显示专属功能" : "已恢复默认显示模式";
                showToast(message);
            }
        });
        
        // 初始化vivo专属功能的显示状态
        updateVivoFeaturesVisibility();
        
        // 初始化xiaomi专属功能的显示状态
        updateXiaomiFeaturesVisibility();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        // Fragment可见时立即更新状态
        updateShizukuStatus();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // 移除所有监听器
        Shizuku.removeBinderReceivedListener(BINDER_RECEIVED_LISTENER);
        Shizuku.removeBinderDeadListener(BINDER_DEAD_LISTENER);
        Shizuku.removeRequestPermissionResultListener(REQUEST_PERMISSION_RESULT_LISTENER);
        
        // 清理待执行的任务
        if (mainHandler != null) {
            mainHandler.removeCallbacks(this::updateShizukuStatus);
        }
        
        // 关闭线程池
        if (executor != null) {
            executor.shutdown();
        }
    }

    private void updateShizukuStatus() {
        // 确保在UI线程中执行，并且Fragment仍然有效
        if (tvShizukuStatus == null || getContext() == null || !isAdded()) {
            Log.d("ExtraFeaturesFragment", "updateShizukuStatus: Fragment不可用或视图未初始化");
            return;
        }
        
        try {
            // 更新状态文本
            String status = ShizukuShellUtils.getShizukuStatus();
            tvShizukuStatus.setText(status);
            Log.d("ExtraFeaturesFragment", "Shizuku状态更新: " + status);
            
            // 更新版本号
            String version = ShizukuShellUtils.getShizukuVersion(requireContext());
            tvShizukuVersion.setText(version);
            
            // 更新状态图标和标题
            int statusCode = ShizukuStatusHelper.getShizukuStatusCode();
            ShizukuStatusHelper.setStatusUI(requireContext(), ivShizukuStatusIcon, tvStatusTitle, statusCode);
            
            Log.d("ExtraFeaturesFragment", "Shizuku状态码: " + statusCode + ", 版本: " + version);
        } catch (Exception e) {
            Log.e("ExtraFeaturesFragment", "更新Shizuku状态时出错", e);
            // 设置错误状态
            if (tvShizukuStatus != null) {
                tvShizukuStatus.setText("状态检查失败");
            }
        }
        
        // 更新功能项的启用/禁用状态
        updateShizukuDependentFeatures();
    }
    
    /**
     * 更新依赖Shizuku的功能项启用/禁用状态
     */
    private void updateShizukuDependentFeatures() {
        boolean shizukuAvailable = ShizukuShellUtils.isShizukuAvailable();
        
        // 更新只依赖Shizuku的功能项状态
        setFeatureEnabled(layoutScreenLockControl, shizukuAvailable);
        setFeatureEnabled(layoutBatterySpoof, shizukuAvailable);
        setFeatureEnabled(layoutShellExecutor, shizukuAvailable);
        setFeatureEnabled(layoutReboot, shizukuAvailable);
        setFeatureEnabled(layoutAppManager, shizukuAvailable);
        setFeatureEnabled(layoutPartitionManager, shizukuAvailable);
        setFeatureEnabled(layoutDeviceRename, shizukuAvailable);
        
        // WiFi密码查看功能需要Shizuku和Android 10+
        boolean wifiPasswordAvailable = shizukuAvailable && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q;
        setFeatureEnabled(layoutWifiPassword, wifiPasswordAvailable);
        
        // 时钟显秒功能需要Shizuku，并且对小米设备隐藏
        boolean clockSecondsAvailable = shizukuAvailable && !isXiaomiDevice();
        setFeatureEnabled(layoutClockSeconds, clockSecondsAvailable);
        // 对小米设备完全隐藏时钟显秒功能
        if (isXiaomiDevice() && layoutClockSeconds != null) {
            layoutClockSeconds.setVisibility(View.GONE);
            // 同时隐藏WiFi密码查看和时钟显秒之间的分割线
            if (dividerWifiClock != null) {
                dividerWifiClock.setVisibility(View.GONE);
            }
        } else if (layoutClockSeconds != null) {
            layoutClockSeconds.setVisibility(View.VISIBLE);
            // 显示分割线
            if (dividerWifiClock != null) {
                dividerWifiClock.setVisibility(View.VISIBLE);
            }
        }
        
        // 阻止系统包下载功能需要Shizuku
        setFeatureEnabled(layoutBlockSystemUpdate, shizukuAvailable);
        
        // 当Shizuku可用时，刷新阻止系统包下载功能的状态
        if (shizukuAvailable && switchBlockSystemUpdate != null) {
            refreshBlockSystemUpdateStatus();
        } else if (switchBlockSystemUpdate != null) {
            // Shizuku不可用时，确保开关为关闭状态
            // 临时移除监听器，避免触发弹窗
            switchBlockSystemUpdate.setOnCheckedChangeListener(null);
            switchBlockSystemUpdate.setChecked(false);
            // 重新设置监听器
            setupBlockSystemUpdateListener();
        }
        
        // 更新同时依赖Shizuku和特定包的功能项状态
        boolean musicWidgetPackageAvailable = isPackageInstalled("com.vivo.musicwidgetmix");
        boolean musicWidgetAvailable = shizukuAvailable && musicWidgetPackageAvailable;
        setFeatureEnabled(layoutMusicWidget, musicWidgetAvailable);
        
        // 更新只依赖特定包的功能项状态
        boolean versionTestAvailable = isPackageInstalled("com.vos.user.vit");
        boolean backgroundStyleAvailable = isPackageInstalled("com.vivo.recents");
        boolean detailedDeviceInfoAvailable = isPackageInstalled("com.vos.user.vit");
        boolean fiveGDevAvailable = isPackageInstalled("com.android.phone");
        boolean engineerMenuAvailable = isPackageInstalled("com.vos.user.vit");
        
        setFeatureEnabled(layoutVersionTest, versionTestAvailable);
        setFeatureEnabled(layoutBackgroundStyle, backgroundStyleAvailable);
        setFeatureEnabled(layoutDetailedDeviceInfo, detailedDeviceInfoAvailable);
        setFeatureEnabled(layout5gDev, fiveGDevAvailable);
        setFeatureEnabled(layoutEngineerMenu, engineerMenuAvailable);
        
        Log.d("ExtraFeaturesFragment", "Shizuku依赖功能项状态更新: " + 
              (shizukuAvailable ? "启用" : "禁用"));
        Log.d("ExtraFeaturesFragment", "原子随身听功能状态: " + 
              (musicWidgetAvailable ? "启用" : "禁用") + 
              " (Shizuku: " + (shizukuAvailable ? "可用" : "不可用") + 
              ", 包: " + (musicWidgetPackageAvailable ? "存在" : "不存在") + ")");
        Log.d("ExtraFeaturesFragment", "版本测试功能状态: " + 
              (versionTestAvailable ? "启用" : "禁用 (包不存在)"));
        Log.d("ExtraFeaturesFragment", "后台样式修改功能状态: " + 
              (backgroundStyleAvailable ? "启用" : "禁用 (包不存在)"));
    }
    
    /**
     * 检查指定包名的应用是否存在
     * @param packageName 要检查的包名
     * @return true表示应用存在，false表示应用不存在
     */
    private boolean isPackageInstalled(String packageName) {
        try {
            requireContext().getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        } catch (Exception e) {
            Log.e("ExtraFeaturesFragment", "检查包是否存在时出错: " + packageName, e);
            return false;
        }
    }

    /**
     * 设置功能项的启用/禁用状态
     * @param view 功能项视图
     * @param enabled 是否启用
     */
    private void setFeatureEnabled(View view, boolean enabled) {
        if (view == null) return;
        
        // 设置点击状态
        view.setClickable(enabled);
        view.setFocusable(enabled);
        
        // 设置视觉效果
        if (enabled) {
            // 启用状态：完全不透明
            view.setAlpha(1.0f);
            // 恢复选择背景效果
            android.util.TypedValue outValue = new android.util.TypedValue();
            requireContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
            view.setBackgroundResource(outValue.resourceId);
        } else {
            // 禁用状态：半透明，无背景效果
            view.setAlpha(0.5f);
            view.setBackground(null);
        }
    }

    private void showRebootDialog() {
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            showToast("Shizuku不可用，无法使用重启相关功能");
            return;
        }
        
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_reboot_picker, null);
        
        // 获取控件
        MaterialCardView cardNormal = dialogView.findViewById(R.id.card_reboot_normal);
        MaterialCardView cardShutdown = dialogView.findViewById(R.id.card_reboot_shutdown);
        MaterialCardView cardFastboot = dialogView.findViewById(R.id.card_reboot_fastboot);
        MaterialCardView cardRecovery = dialogView.findViewById(R.id.card_reboot_recovery);
        
        com.google.android.material.radiobutton.MaterialRadioButton radioNormal = dialogView.findViewById(R.id.radio_reboot_normal);
        com.google.android.material.radiobutton.MaterialRadioButton radioShutdown = dialogView.findViewById(R.id.radio_reboot_shutdown);
        com.google.android.material.radiobutton.MaterialRadioButton radioFastboot = dialogView.findViewById(R.id.radio_reboot_fastboot);
        com.google.android.material.radiobutton.MaterialRadioButton radioRecovery = dialogView.findViewById(R.id.radio_reboot_recovery);
        
        // 默认选中第一个选项（普通重启）
        selectRebootMode(0, radioNormal, radioShutdown, radioFastboot, radioRecovery, cardNormal, cardShutdown, cardFastboot, cardRecovery);
        
        // 设置点击事件
        cardNormal.setOnClickListener(v -> {
            selectRebootMode(0, radioNormal, radioShutdown, radioFastboot, radioRecovery, cardNormal, cardShutdown, cardFastboot, cardRecovery);
        });
        
        cardShutdown.setOnClickListener(v -> {
            selectRebootMode(1, radioShutdown, radioNormal, radioFastboot, radioRecovery, cardShutdown, cardNormal, cardFastboot, cardRecovery);
        });
        
        cardFastboot.setOnClickListener(v -> {
            selectRebootMode(2, radioFastboot, radioNormal, radioShutdown, radioRecovery, cardFastboot, cardNormal, cardShutdown, cardRecovery);
        });
        
        cardRecovery.setOnClickListener(v -> {
            selectRebootMode(3, radioRecovery, radioNormal, radioShutdown, radioFastboot, cardRecovery, cardNormal, cardShutdown, cardFastboot);
        });
        
        // 为单选按钮也添加点击事件，确保直接点击按钮时也能正确更新状态
        radioNormal.setOnClickListener(v -> {
            selectRebootMode(0, radioNormal, radioShutdown, radioFastboot, radioRecovery, cardNormal, cardShutdown, cardFastboot, cardRecovery);
        });
        
        radioShutdown.setOnClickListener(v -> {
            selectRebootMode(1, radioShutdown, radioNormal, radioFastboot, radioRecovery, cardShutdown, cardNormal, cardFastboot, cardRecovery);
        });
        
        radioFastboot.setOnClickListener(v -> {
            selectRebootMode(2, radioFastboot, radioNormal, radioShutdown, radioRecovery, cardFastboot, cardNormal, cardShutdown, cardRecovery);
        });
        
        radioRecovery.setOnClickListener(v -> {
            selectRebootMode(3, radioRecovery, radioNormal, radioShutdown, radioFastboot, cardRecovery, cardNormal, cardShutdown, cardFastboot);
        });
        
        // 创建并显示对话框
        new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .setPositiveButton("执行", (dialog, which) -> {
                    int selectedMode = getSelectedRebootMode(radioNormal, radioShutdown, radioFastboot, radioRecovery);
                    if (selectedMode != -1) {
                        // 直接执行重启
                        performReboot(selectedMode);
                    } else {
                        showToast("请选择一个重启模式");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }
    
    /**
     * 选择重启模式
     */
    private void selectRebootMode(int mode, com.google.android.material.radiobutton.MaterialRadioButton selectedRadio,
                                 com.google.android.material.radiobutton.MaterialRadioButton radio1,
                                 com.google.android.material.radiobutton.MaterialRadioButton radio2,
                                 com.google.android.material.radiobutton.MaterialRadioButton radio3,
                                 MaterialCardView selectedCard,
                                 MaterialCardView card1,
                                 MaterialCardView card2,
                                 MaterialCardView card3) {
        
        // 更新单选按钮状态
        selectedRadio.setChecked(true);
        radio1.setChecked(false);
        radio2.setChecked(false);
        radio3.setChecked(false);
        
        // 更新卡片选择状态
        updateRebootCardSelection(selectedCard, true);
        updateRebootCardSelection(card1, false);
        updateRebootCardSelection(card2, false);
        updateRebootCardSelection(card3, false);
    }
    
    /**
     * 更新重启卡片选择状态
     */
    private void updateRebootCardSelection(MaterialCardView card, boolean isSelected) {
        if (isSelected) {
            card.setStrokeColor(getColorFromAttribute(com.google.android.material.R.attr.colorPrimary));
            card.setCardBackgroundColor(getColorFromAttribute(com.google.android.material.R.attr.colorPrimaryContainer));
        } else {
            card.setStrokeColor(android.graphics.Color.TRANSPARENT);
            card.setCardBackgroundColor(getColorFromAttribute(com.google.android.material.R.attr.colorSurfaceContainerHigh));
        }
    }
    
    /**
     * 通用的启动Activity方法（带Intent配置）
     * @param packageName 目标应用包名
     * @param className 目标Activity类名
     * @param featureName 功能名称，用于Toast提示
     * @param intentConfigurator Intent配置器，用于添加额外参数
     */
    private void launchActivity(String packageName, String className, String featureName, 
                               java.util.function.Consumer<Intent> intentConfigurator) {
        launchActivityWithDialCode(packageName, className, featureName, intentConfigurator, null);
    }
    
    /**
     * 通用的启动Activity方法（带Intent配置和拨号暗码备用）
     * @param packageName 目标应用包名
     * @param className 目标Activity类名
     * @param featureName 功能名称，用于Toast提示
     * @param intentConfigurator Intent配置器，用于添加额外参数
     * @param dialCode 备用拨号暗码，当Activity打开失败时尝试使用
     */
    private void launchActivityWithDialCode(String packageName, String className, String featureName, 
                                           java.util.function.Consumer<Intent> intentConfigurator, String dialCode) {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName(packageName, className));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            
            // 如果有配置器，执行配置
            if (intentConfigurator != null) {
                intentConfigurator.accept(intent);
            }
            
            startActivity(intent);
        } catch (Exception e) {
            // 第一种方法失败，尝试使用拨号暗码
            if (dialCode != null && !dialCode.isEmpty()) {
                Log.d("ExtraFeaturesFragment", "打开" + featureName + "失败，尝试使用拨号暗码: " + dialCode);
                if (tryDialCode(dialCode, featureName)) {
                    return; // 拨号暗码成功，直接返回
                }
            }
            // 拨号暗码也失败或不存在，显示错误提示
            showToast("打开" + featureName + "失败: " + e.getMessage());
        }
    }
    
    /**
     * 尝试使用拨号暗码打开功能
     * @param dialCode 拨号暗码
     * @param featureName 功能名称
     * @return true表示成功，false表示失败
     */
    private boolean tryDialCode(String dialCode, String featureName) {
        try {
            Log.d("ExtraFeaturesFragment", "尝试拨号暗码: " + dialCode);
            
            // 对 # 字符进行编码处理
            String encodedHash = Uri.encode("#");
            String encodedDialCode = dialCode.replace("#", encodedHash);
            
            // 构建拨号URI
            Uri uri = Uri.parse("tel:" + encodedDialCode);
            Intent intent = new Intent(Intent.ACTION_DIAL, uri);
            startActivity(intent);
            
            Log.d("ExtraFeaturesFragment", "拨号暗码启动成功: " + uri);
            
            return true;
        } catch (Exception e) {
            Log.e("ExtraFeaturesFragment", "拨号暗码打开失败: " + dialCode, e);
            return false;
        }
    }
    
    /**
     * 获取选中的重启模式
     */
    private int getSelectedRebootMode(com.google.android.material.radiobutton.MaterialRadioButton radioNormal,
                                     com.google.android.material.radiobutton.MaterialRadioButton radioShutdown,
                                     com.google.android.material.radiobutton.MaterialRadioButton radioFastboot,
                                     com.google.android.material.radiobutton.MaterialRadioButton radioRecovery) {
        if (radioNormal.isChecked()) return 0;
        if (radioShutdown.isChecked()) return 1;
        if (radioFastboot.isChecked()) return 2;
        if (radioRecovery.isChecked()) return 3;
        return -1;
    }
    
    /**
     * 从当前主题获取颜色属性
     */
    private int getColorFromAttribute(int attributeId) {
        android.util.TypedValue typedValue = new android.util.TypedValue();
        requireContext().getTheme().resolveAttribute(attributeId, typedValue, true);
        return typedValue.data;
    }

    private void showBatterySpoofDialog() {
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            showToast("Shizuku不可用，无法使用电量伪装");
            return;
        }

        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_battery_spoof, null);
        com.google.android.material.slider.Slider slider = dialogView.findViewById(R.id.slider_battery);
        TextView tvValue = dialogView.findViewById(R.id.tv_battery_value);
        
        // 获取当前系统电量，确保至少为1%
        int currentBattery = BatteryUtils.getCurrentBatteryLevel(requireContext());
        if (currentBattery < 1) {
            currentBattery = 1;
        }
        slider.setValue(currentBattery);
        tvValue.setText("电量: " + currentBattery + "%");
        slider.addOnChangeListener((s, value, fromUser) -> tvValue.setText("电量: " + (int) value + "%"));

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .setNegativeButton("还原", (d, w) -> {
                    boolean ok = BatteryUtils.resetBattery(requireContext());
                    showToast(ok ? "已还原电量状态" : "还原失败");
                })
                .setPositiveButton("确定", (d, w) -> {
                    int level = (int) slider.getValue();
                    // 确保电量至少为1%
                    if (level < 1) {
                        level = 1;
                    }
                    boolean ok = BatteryUtils.setBatteryLevel(requireContext(), level);
                    showToast(ok ? ("电量已设为 " + level + "%") : "设置失败");
                })
                .show();
    }

    private void performReboot(int mode) {
        new Thread(() -> {
            try {
                IBinder binder = SystemServiceHelper.getSystemService(Context.POWER_SERVICE);
                IPowerManager powerManager = IPowerManager.Stub.asInterface(new ShizukuBinderWrapper(binder));
                switch (mode) {
                    case 0: // 普通重启
                        powerManager.reboot(false, null, false);
                        break;
                    case 1: // 关机
                        ShizukuShellUtils.executeShellCommand(
                                getContext(),
                                new String[]{"setprop", "sys.powerctl", "shutdown"}
                        );
                        break;
                    case 2: // fastboot
                        powerManager.reboot(false, "bootloader", false);
                        break;
                    case 3: // recovery
                        ShizukuShellUtils.executeShellCommand(
                            getContext(), 
                            new String[]{"setprop", "sys.powerctl", "reboot,recovery"}
                        );
                        break;
                }
            } catch (Exception e) {
                showToast("操作失败: " + e.getMessage());
                e.printStackTrace();
            }
        }).start();
    }

    private void showToast(String msg) {
        if (getActivity() != null) {
            getActivity().runOnUiThread(() -> Toast.makeText(getContext(), msg, Toast.LENGTH_LONG).show());
        }
    }
    
    private void showMusicWidgetDialog() {
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            showToast("Shizuku不可用，无法使用原子随身听功能");
            return;
        }
        
        if (!isPackageInstalled("com.vivo.musicwidgetmix")) {
            showToast("您的设备不支持原子随身听功能 (缺少系统组件)");
            return;
        }
        
        // 创建对话框
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_music_widget, null);
        RecyclerView recyclerView = dialogView.findViewById(R.id.rv_app_list);
        TextInputEditText etSearch = dialogView.findViewById(R.id.et_search_app);
        LinearLayout loadingContainer = dialogView.findViewById(R.id.loading_container);
        TextView tvLoadingText = dialogView.findViewById(R.id.tv_loading_text);
        TextView tvLoadingProgress = dialogView.findViewById(R.id.tv_loading_progress);
        
        // 设置RecyclerView
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        AppCheckboxAdapter adapter = new AppCheckboxAdapter();
        recyclerView.setAdapter(adapter);
        
        // 创建对话框
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .setNeutralButton("修复", (dialog, which) -> {
                    // 默认音乐应用列表
                    List<String> defaultMusicApps = new ArrayList<>();
                    defaultMusicApps.add("com.android.bbkmusic");
                    defaultMusicApps.add("com.netease.cloudmusic");
                    defaultMusicApps.add("com.kugou.android");
                    // defaultMusicApps.add("com.meizu.media.music");
                    defaultMusicApps.add("com.salt.music");
                    
                    // 设置默认列表
                    boolean success = MusicWidgetUtils.setMusicWidgetList(requireContext(), defaultMusicApps);
                    showToast(success ? "已修复随身听列表" : "修复失败");
                })
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", (dialog, which) -> {
                    // 保存选中的应用包名
                    List<String> selectedPackages = adapter.getSelectedPackages();
                    boolean success = MusicWidgetUtils.setMusicWidgetList(requireContext(), selectedPackages);
                    showToast(success ? "随身听列表已更新" : "更新失败");
                });
        
        // 显示对话框
        builder.show();
        
        // 设置搜索功能
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            
            @Override
            public void afterTextChanged(Editable s) {
                adapter.filterApps(s.toString());
            }
        });
        
        // 异步加载应用列表
        loadAppsAsync(adapter, recyclerView, loadingContainer, tvLoadingText, tvLoadingProgress);
    }
    
    private void loadAppsAsync(AppCheckboxAdapter adapter, RecyclerView recyclerView, 
                              LinearLayout loadingContainer, TextView tvLoadingText, TextView tvLoadingProgress) {
        // 显示加载中
        loadingContainer.setVisibility(View.VISIBLE);
        recyclerView.setVisibility(View.GONE);
        
        // 获取当前随身听列表
        List<String> currentMusicWidgetList = MusicWidgetUtils.getMusicWidgetList(requireContext());
        
        executor.execute(() -> {
            try {
                // 获取已安装的应用列表
                PackageManager pm = requireContext().getPackageManager();
                List<PackageInfo> pkgs = pm.getInstalledPackages(0);
                List<AppItem> appItems = new ArrayList<>();
                int totalApps = pkgs.size();
                
                mainHandler.post(() -> tvLoadingText.setText("正在扫描已安装应用..."));
                
                for (int i = 0; i < pkgs.size(); i++) {
                    PackageInfo pkg = pkgs.get(i);
                    if (pkg == null || pkg.applicationInfo == null) continue;
                    
                    AppItem item = new AppItem();
                    item.packageName = pkg.packageName;
                    item.appName = pm.getApplicationLabel(pkg.applicationInfo).toString();
                    item.isSystemApp = (pkg.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                    item.isSelected = currentMusicWidgetList.contains(item.packageName);
                    
                    appItems.add(item);
                    
                    // 更新进度
                    final int currentProgress = i + 1;
                    mainHandler.post(() -> {
                        tvLoadingProgress.setText(currentProgress + "/" + totalApps);
                    });
                }
                
                // 按照是否已选中和应用名称排序
                Collections.sort(appItems, (a, b) -> {
                    if (a.isSelected != b.isSelected) {
                        return a.isSelected ? -1 : 1;
                    }
                    return a.appName.compareToIgnoreCase(b.appName);
                });
                
                // 更新UI
                mainHandler.post(() -> {
                    adapter.setData(appItems);
                    loadingContainer.setVisibility(View.GONE);
                    recyclerView.setVisibility(View.VISIBLE);
                });
                
            } catch (Exception e) {
                mainHandler.post(() -> {
                    showToast("加载应用列表失败: " + e.getMessage());
                    loadingContainer.setVisibility(View.GONE);
                });
            }
        });
    }
    
    // 应用项数据类
    private static class AppItem {
        String packageName;
        String appName;
        boolean isSystemApp;
        boolean isSelected;
    }
    
    // 应用列表适配器
    private class AppCheckboxAdapter extends RecyclerView.Adapter<AppCheckboxAdapter.ViewHolder> {
        private List<AppItem> allApps = new ArrayList<>();
        private List<AppItem> filteredApps = new ArrayList<>();
        
        public void setData(List<AppItem> apps) {
            this.allApps = new ArrayList<>(apps);
            this.filteredApps = new ArrayList<>(apps);
            notifyDataSetChanged();
        }
        
        public void filterApps(String query) {
            query = query.toLowerCase().trim();
            filteredApps.clear();
            
            if (query.isEmpty()) {
                filteredApps.addAll(allApps);
            } else {
                for (AppItem app : allApps) {
                    if (app.appName.toLowerCase().contains(query) || 
                        app.packageName.toLowerCase().contains(query)) {
                        filteredApps.add(app);
                    }
                }
            }
            
            notifyDataSetChanged();
        }
        
        public List<String> getSelectedPackages() {
            List<String> selectedPackages = new ArrayList<>();
            for (AppItem app : allApps) {
                if (app.isSelected) {
                    selectedPackages.add(app.packageName);
                }
            }
            return selectedPackages;
        }
        
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_app_checkbox, parent, false);
            return new ViewHolder(view);
        }
        
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            AppItem app = filteredApps.get(position);
            
            // 设置应用图标
            try {
                holder.ivIcon.setImageDrawable(requireContext().getPackageManager()
                        .getApplicationIcon(app.packageName));
            } catch (PackageManager.NameNotFoundException e) {
                holder.ivIcon.setImageDrawable(requireContext().getPackageManager()
                        .getDefaultActivityIcon());
            }
            
            // 设置应用名称和包名
            holder.tvName.setText(app.appName);
            holder.tvPackage.setText(app.packageName);
            
            // 设置复选框状态
            holder.checkbox.setChecked(app.isSelected);
            
            // 设置点击事件
            View.OnClickListener clickListener = v -> {
                app.isSelected = !app.isSelected;
                holder.checkbox.setChecked(app.isSelected);
            };
            
            holder.itemView.setOnClickListener(clickListener);
            holder.checkbox.setOnClickListener(v -> {
                app.isSelected = holder.checkbox.isChecked();
            });
        }
        
        @Override
        public int getItemCount() {
            return filteredApps.size();
        }
        
        class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivIcon;
            TextView tvName;
            TextView tvPackage;
            MaterialCheckBox checkbox;
            
            ViewHolder(View itemView) {
                super(itemView);
                ivIcon = itemView.findViewById(R.id.iv_app_icon);
                tvName = itemView.findViewById(R.id.tv_app_name);
                tvPackage = itemView.findViewById(R.id.tv_package_name);
                checkbox = itemView.findViewById(R.id.checkbox);
            }
        }
    }
    
    /**
     * 显示Shizuku下载询问对话框
     */
    private void showShizukuDownloadDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("检测到未安装Shizuku")
                .setMessage("Shizuku是一个强大的系统权限管理工具，可以为应用提供系统级权限。\n\n您是否需要前往官网下载Shizuku？")
                .setPositiveButton("前往下载", (dialog, which) -> {
                    // 跳转到Shizuku官网
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        intent.setData(Uri.parse("https://shizuku.rikka.app/zh-hans/introduction/"));
                        startActivity(intent);
                    } catch (Exception e) {
                        showToast("无法打开网页，请手动访问：https://shizuku.rikka.app/zh-hans/introduction/");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /**
     * 显示Shizuku不可用的提示信息
     */
    private void showShizukuUnavailableToast() {
        String message;
        if (!ShizukuShellUtils.isShizukuInstalled(requireContext())) {
            message = "Shizuku未安装，此功能需要Shizuku支持";
        } else if (!rikka.shizuku.Shizuku.pingBinder()) {
            message = "Shizuku服务未连接，请启动Shizuku";
        } else {
            message = "Shizuku权限未授予，请在Shizuku中授予权限";
        }
        showToast(message);
    }

    /**
     * 显示分区管理对话框
     */
    private void showPartitionManagerDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_partition_manager, null);
        
        RecyclerView rvPartitions = dialogView.findViewById(R.id.rv_partitions);
        TextInputLayout tilSearch = dialogView.findViewById(R.id.til_search);
        TextInputEditText etSearch = dialogView.findViewById(R.id.et_search);
        
        // 设置RecyclerView
        rvPartitions.setLayoutManager(new LinearLayoutManager(requireContext()));
        List<PartitionInfo> partitionList = new ArrayList<>();
        PartitionAdapter adapter = new PartitionAdapter(requireContext(), partitionList);
        rvPartitions.setAdapter(adapter);
        
        // 设置搜索功能
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            
            @Override
            public void afterTextChanged(Editable s) {
                String query = s.toString();
                adapter.filter(query);
                updatePartitionStatus(tilSearch, adapter, query);
            }
        });
        
        // 创建对话框，使用标准按钮
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .setNegativeButton("刷新", null) // 先设置为null，在onShow中处理
                .setPositiveButton("关闭", null);
        
        android.app.Dialog dialog = builder.create();
        
        // 在对话框显示后，设置刷新按钮的点击监听器，以便可以控制是否关闭对话框
        dialog.setOnShowListener(d -> {
            android.widget.Button btnRefresh = ((androidx.appcompat.app.AlertDialog) d).getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE);
            btnRefresh.setOnClickListener(v -> {
                // 刷新分区信息
                etSearch.setText(""); // 清空搜索框
                loadPartitionInfo(tilSearch, rvPartitions, adapter);
                // 不关闭对话框，保持打开状态
            });
        });
        
        dialog.show();
        
        // 初始加载分区信息
        loadPartitionInfo(tilSearch, rvPartitions, adapter);
    }



    /**
     * 加载分区信息
     */
    private void loadPartitionInfo(TextInputLayout tilSearch, RecyclerView rvPartitions, PartitionAdapter adapter) {
        tilSearch.setHint("正在获取分区信息...");
        rvPartitions.setVisibility(View.GONE);
        
        
        // 在后台线程执行命令
        executor.execute(() -> {
            try {
                // 使用稳定可靠的方法获取分区信息
                String command = "for link in /dev/block/by-name/*; do target=$(readlink \"$link\"); partition=${link##*/}; echo $partition $target; done";
                ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(requireContext(), "sh", "-c", command);
                
                List<PartitionInfo> partitions = new ArrayList<>();
                
                if (result.isSuccess()) {
                    String output = result.getOutput();
                    if (output != null && !output.trim().isEmpty()) {
                        String[] lines = output.trim().split("\n");
                        for (String line : lines) {
                            line = line.trim();
                            if (!line.isEmpty()) {
                                String[] parts = line.split("\\s+", 2);
                                if (parts.length >= 2) {
                                    partitions.add(new PartitionInfo(parts[0], parts[1]));
                                }
                            }
                        }
                    }
                }
                
                // 排序分区列表
                partitions.sort((p1, p2) -> p1.getName().compareToIgnoreCase(p2.getName()));
                
                
                // 切换到UI线程更新界面
                mainHandler.post(() -> {
                    if (partitions.isEmpty()) {
                        tilSearch.setHint("获取分区信息失败或设备不支持");
                        rvPartitions.setVisibility(View.GONE);
                    } else {
                        adapter.updatePartitions(partitions);
                        updatePartitionStatus(tilSearch, adapter, "");
                        rvPartitions.setVisibility(View.VISIBLE);
                    }
                });
                
            } catch (Exception e) {
                Log.e("ExtraFeaturesFragment", "获取分区信息失败", e);
                mainHandler.post(() -> {
                    tilSearch.setHint("获取分区信息失败: " + e.getMessage());
                    rvPartitions.setVisibility(View.GONE);
                });
            }
        });
    }

    /**
     * 更新分区状态显示
     */
    private void updatePartitionStatus(TextInputLayout tilSearch, PartitionAdapter adapter, String searchQuery) {
        int totalCount = adapter.getTotalCount();
        int filteredCount = adapter.getFilteredCount();
        
        if (totalCount == 0) {
            tilSearch.setHint("获取分区信息失败或设备不支持");
            return;
        }
        
        StringBuilder statusText = new StringBuilder();
        
        if (searchQuery.isEmpty()) {
            // 没有搜索，显示总数
            statusText.append("搜索分区 (找到 ").append(totalCount).append(" 个分区)");
        } else {
            // 有搜索，显示搜索结果
            if (filteredCount > 0) {
                statusText.append("搜索分区 (搜索到 ").append(filteredCount).append(" 个分区");
                if (filteredCount != totalCount) {
                    statusText.append("，共 ").append(totalCount).append(" 个");
                }
                statusText.append(")");
            } else {
                statusText.append("搜索分区 (未找到匹配项，共 ").append(totalCount).append(" 个分区)");
            }
        }
        
        tilSearch.setHint(statusText.toString());
    }
    
    /**
     * 显示锁屏控制对话框
     */
    private void showScreenLockControlDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_screen_lock_control, null);
        
        TextView tvCurrentTimeout = dialogView.findViewById(R.id.tv_current_timeout);
        Slider sliderTimeout = dialogView.findViewById(R.id.slider_timeout);
        
        // 定义超时时间范围和步长
        final int MIN_TIMEOUT_MS = 15000;
        final int MAX_TIMEOUT_MS = 3600000;
        final int TIMEOUT_STEP_MS = 15000;
        
        // 显示加载状态
        tvCurrentTimeout.setText("正在获取系统设置...");
        sliderTimeout.setEnabled(false);
        
        // 创建对话框
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", null); // 先设为null，稍后启用
        
        androidx.appcompat.app.AlertDialog dialog = builder.create();
        dialog.show();
        
        // 获取确定按钮引用，初始状态禁用
        MaterialButton positiveButton = (MaterialButton) dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE);
        positiveButton.setEnabled(false);
        
        // 异步获取系统真实的锁屏超时设置
        new Thread(() -> {
            try {
                Thread.sleep(200); // 短暂延迟让用户看到加载状态
                int systemTimeout = ScreenLockUtils.getScreenTimeout(requireContext());
                
                // 切换到主线程更新UI
                if (mainHandler != null) {
                    mainHandler.post(() -> {
                        loadAndDisplaySystemTimeout(tvCurrentTimeout, sliderTimeout, positiveButton, 
                                systemTimeout, MIN_TIMEOUT_MS, MAX_TIMEOUT_MS, TIMEOUT_STEP_MS);
                    });
                }
            } catch (InterruptedException e) {
                if (mainHandler != null) {
                    mainHandler.post(() -> {
                        loadAndDisplaySystemTimeout(tvCurrentTimeout, sliderTimeout, positiveButton, 
                                -1, MIN_TIMEOUT_MS, MAX_TIMEOUT_MS, TIMEOUT_STEP_MS);
                    });
                }
            }
        }).start();
        
        // 设置确定按钮点击事件
        positiveButton.setOnClickListener(v -> {
            int timeoutMs = (int) sliderTimeout.getValue();
            boolean success = ScreenLockUtils.setScreenTimeout(requireContext(), timeoutMs);
            showToast(success ? "超时设置已应用" : "设置失败");
            dialog.dismiss();
        });
    }
    
    /**
     * 加载并显示系统超时设置
     */
    private void loadAndDisplaySystemTimeout(TextView tvCurrentTimeout, Slider sliderTimeout, 
            MaterialButton positiveButton, int systemTimeout, int minTimeout, int maxTimeout, int stepSize) {
        
        if (systemTimeout >= 0) {
            // 显示从系统获取的真实设置
            String realTimeText = formatTimeout(systemTimeout);
            tvCurrentTimeout.setText("系统当前设置: " + realTimeText);
            
            // 调整到滑块可接受的范围和步长
            int adjustedTimeout = Math.max(minTimeout, Math.min(systemTimeout, maxTimeout));
            int steps = Math.round((float) adjustedTimeout / stepSize);
            adjustedTimeout = steps * stepSize;
            
            // 设置滑块初始值
            sliderTimeout.setValue(adjustedTimeout);
            
            // 如果系统设置超出滑块范围，显示提示
            if (systemTimeout != adjustedTimeout) {
                showToast("系统设置(" + realTimeText + ")已调整到最接近的可选值");
            }
        } else {
            // 无法获取系统设置时的处理
            tvCurrentTimeout.setText("无法获取系统设置，使用默认值");
            sliderTimeout.setValue(60000); // 默认1分钟
        }
        
        // 启用滑块和确定按钮
        sliderTimeout.setEnabled(true);
        positiveButton.setEnabled(true);
        
        // 设置滑块变化监听 - 实时更新显示
        sliderTimeout.addOnChangeListener((slider, value, fromUser) -> {
            if (fromUser) {
                int timeoutMs = (int) value;
                String timeText = formatTimeout(timeoutMs);
                tvCurrentTimeout.setText("当前设置: " + timeText);
            }
        });
    }
    
    /**
     * 格式化超时时间显示
     */
    private String formatTimeout(int timeoutMs) {
        if (timeoutMs < 60000) {
            // 小于1分钟，显示秒
            return String.format(Locale.getDefault(), "%d秒", TimeUnit.MILLISECONDS.toSeconds(timeoutMs));
        } else {
            // 大于等于1分钟，显示分钟
            return String.format(Locale.getDefault(), "%d分钟", TimeUnit.MILLISECONDS.toMinutes(timeoutMs));
        }
    }
    
    /**
     * 显示设备改名对话框
     */
    private void showDeviceRenameDialog() {
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            showToast("Shizuku不可用，无法使用设备改名功能");
            return;
        }
        
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_device_rename, null);
        TextInputEditText etDeviceName = dialogView.findViewById(R.id.et_device_name);
        
        // 尝试获取当前设备名称
        new Thread(() -> {
            try {
                ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(
                    requireContext(), 
                    "settings", "get", "global", "vivo_user_define_device_name"
                );
                
                if (result.isSuccess() && result.getOutput() != null && !result.getOutput().trim().isEmpty()) {
                    String currentName = result.getOutput().trim();
                    if (!currentName.equals("null")) {
                        mainHandler.post(() -> etDeviceName.setText(currentName));
                    }
                }
            } catch (Exception e) {
                Log.e("ExtraFeaturesFragment", "获取当前设备名称失败", e);
            }
        }).start();
        
        // 创建并显示对话框
        new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .setPositiveButton("确定", (dialog, which) -> {
                    String deviceName = etDeviceName.getText().toString().trim();
                    if (deviceName.isEmpty()) {
                        showToast("设备名称不能为空");
                        return;
                    }
                    
                    // 在后台线程执行命令
                    new Thread(() -> {
                        try {
                            boolean success = ShizukuShellUtils.executeShellCommand(
                                requireContext(),
                                "settings", "put", "global", "vivo_user_define_device_name", deviceName
                            );
                            
                            mainHandler.post(() -> {
                                if (success) {
                                    showToast("设备名称已设置为：" + deviceName);
                                } else {
                                    showToast("设置失败");
                                }
                            });
                        } catch (Exception e) {
                            mainHandler.post(() -> {
                                showToast("设置失败: " + e.getMessage());
                            });
                        }
                    }).start();
                })
                .setNegativeButton("取消", null)
                .show();
    }
    
    /**
     * 初始化时钟显秒功能
     */
    private void initClockSecondsFeature() {
        // 获取当前时钟显秒状态
        new Thread(() -> {
            try {
                ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(
                    requireContext(),
                    "settings", "get", "secure", "clock_seconds"
                );
                
                boolean isEnabled = false;
                if (result.isSuccess() && result.getOutput() != null) {
                    String output = result.getOutput().trim();
                    isEnabled = "1".equals(output);
                }
                
                boolean finalIsEnabled = isEnabled;
                mainHandler.post(() -> {
                    if (switchClockSeconds != null) {
                        switchClockSeconds.setChecked(finalIsEnabled);
                    }
                });
            } catch (Exception e) {
                Log.e("ExtraFeaturesFragment", "获取时钟显秒状态失败", e);
            }
        }).start();
        
        // 设置开关点击事件
        if (switchClockSeconds != null) {
            switchClockSeconds.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!ShizukuShellUtils.isShizukuAvailable()) {
                    // 恢复原状态
                    buttonView.setChecked(!isChecked);
                    showShizukuUnavailableToast();
                    return;
                }
                
                // 在后台线程执行命令
                new Thread(() -> {
                    try {
                        String value = isChecked ? "1" : "0";
                        boolean success = ShizukuShellUtils.executeShellCommand(
                            requireContext(),
                            "settings", "put", "secure", "clock_seconds", value
                        );
                        
                        mainHandler.post(() -> {
                            if (success) {
                                // showToast(isChecked ? "时钟显秒已开启" : "时钟显秒已关闭");
                                Log.d("ExtraFeaturesFragment", "时钟显秒已开启");
                            } else {
                                // 设置失败，恢复原状态
                                buttonView.setChecked(!isChecked);
                                showToast("设置失败");
                            }
                        });
                    } catch (Exception e) {
                        mainHandler.post(() -> {
                            // 设置失败，恢复原状态
                            buttonView.setChecked(!isChecked);
                            showToast("设置失败: " + e.getMessage());
                        });
                    }
                }).start();
            });
        }
        
        // 设置布局点击事件（点击整个布局也能切换开关）
        if (layoutClockSeconds != null) {
            layoutClockSeconds.setOnClickListener(v -> {
                if (!ShizukuShellUtils.isShizukuAvailable()) {
                    showShizukuUnavailableToast();
                    return;
                }
                
                if (switchClockSeconds != null) {
                    switchClockSeconds.toggle();
                }
            });
        }
    }
    
    /**
     * 检测设备是否为vivo/iqoo机型
     * 使用 device-compat 库进行精准判断
     */
    private boolean isVivoDevice() {
        // 使用 device-compat 库的 DeviceBrand 类进行判断
        return DeviceBrand.isVivo();
    }
    
    /**
     * 检测设备是否为xiaomi/redmi机型
     * 使用 device-compat 库进行精准判断
     */
    private boolean isXiaomiDevice() {
        // 使用 device-compat 库的 DeviceBrand 类进行判断
        // 同时检查小米和红米品牌
        return DeviceBrand.isXiaoMi() || DeviceBrand.isRedMi();
    }
    
    /**
     * 更新vivo专属功能的显示状态
     */
    private void updateVivoFeaturesVisibility() {
        // 如果强制显示或者是vivo设备，则显示vivo专属功能
        boolean shouldShow = forceShowVivoFeatures || isVivoDevice();
        
        int visibility = shouldShow ? View.VISIBLE : View.GONE;
        
        if (tvVivoFeaturesTitle != null) {
            tvVivoFeaturesTitle.setVisibility(visibility);
        }
        if (cardVivoFeaturesGroup1 != null) {
            cardVivoFeaturesGroup1.setVisibility(visibility);
        }
        if (cardVivoFeaturesGroup2 != null) {
            cardVivoFeaturesGroup2.setVisibility(visibility);
        }
        if (cardVivoFeaturesGroup3 != null) {
            cardVivoFeaturesGroup3.setVisibility(visibility);
        }
        
        Log.d("ExtraFeaturesFragment", "Vivo专属功能显示状态: " + 
              (shouldShow ? "显示" : "隐藏") + 
              " (设备类型: " + (isVivoDevice() ? "Vivo/iQOO" : "非Vivo") + 
              ", 强制显示: " + forceShowVivoFeatures + ")");
    }
    
    /**
     * 更新xiaomi专属功能的显示状态
     */
    private void updateXiaomiFeaturesVisibility() {
        // 如果强制显示或者是xiaomi设备，则显示xiaomi专属功能
        boolean shouldShow = forceShowXiaomiFeatures || isXiaomiDevice();
        
        int visibility = shouldShow ? View.VISIBLE : View.GONE;
        
        if (tvXiaomiFeaturesTitle != null) {
            tvXiaomiFeaturesTitle.setVisibility(visibility);
        }
        if (cardXiaomiFeaturesGroup1 != null) {
            cardXiaomiFeaturesGroup1.setVisibility(visibility);
        }
        
        Log.d("ExtraFeaturesFragment", "Xiaomi专属功能显示状态: " + 
              (shouldShow ? "显示" : "隐藏") + 
              " (设备类型: " + (isXiaomiDevice() ? "Xiaomi/Redmi" : "非Xiaomi") + 
              ", 强制显示: " + forceShowXiaomiFeatures + ")");
    }
    
    /**
     * 初始化阻止系统包下载功能
     */
    private void initBlockSystemUpdateFeature() {
        // 只有在Shizuku可用时才获取当前状态
        if (ShizukuShellUtils.isShizukuAvailable()) {
            refreshBlockSystemUpdateStatus();
        } else {
            // Shizuku不可用时，确保开关为关闭状态
            if (switchBlockSystemUpdate != null) {
                switchBlockSystemUpdate.setChecked(false);
            }
        }
        
        // 设置开关点击事件
        setupBlockSystemUpdateListener();
        
        // 设置布局点击事件（点击整个布局也能切换开关）
        if (layoutBlockSystemUpdate != null) {
            layoutBlockSystemUpdate.setOnClickListener(v -> {
                if (!ShizukuShellUtils.isShizukuAvailable()) {
                    showShizukuUnavailableToast();
                    return;
                }
                
                if (switchBlockSystemUpdate != null) {
                    switchBlockSystemUpdate.toggle();
                }
            });
        }
    }
    
    /**
     * 刷新阻止系统包下载功能的状态
     * 仅在Shizuku可用时调用
     */
    private void refreshBlockSystemUpdateStatus() {
        new Thread(() -> {
            try {
                boolean isEnabled = checkBlockSystemUpdateStatus();
                
                mainHandler.post(() -> {
                    if (switchBlockSystemUpdate != null) {
                        // 临时移除监听器，避免触发弹窗
                        switchBlockSystemUpdate.setOnCheckedChangeListener(null);
                        switchBlockSystemUpdate.setChecked(isEnabled);
                        // 重新设置监听器
                        setupBlockSystemUpdateListener();
                    }
                });
            } catch (Exception e) {
                Log.e("ExtraFeaturesFragment", "获取阻止系统包下载状态失败", e);
                // 发生异常时，默认设置为关闭状态
                mainHandler.post(() -> {
                    if (switchBlockSystemUpdate != null) {
                        // 临时移除监听器，避免触发弹窗
                        switchBlockSystemUpdate.setOnCheckedChangeListener(null);
                        switchBlockSystemUpdate.setChecked(false);
                        // 重新设置监听器
                        setupBlockSystemUpdateListener();
                    }
                });
            }
        }).start();
    }
    
    /**
     * 检查阻止系统包下载状态
     */
    private boolean checkBlockSystemUpdateStatus() {
        try {
            // 检查两个文件是否存在
            String file1 = "/storage/emulated/0/Download/downloaded_rom";
            String file2 = "/storage/emulated/0/downloaded_rom";
            
            ShizukuShellUtils.CommandResult result1 = ShizukuShellUtils.executeShellCommandWithOutput(
                requireContext(),
                "test", "-f", file1
            );
            
            ShizukuShellUtils.CommandResult result2 = ShizukuShellUtils.executeShellCommandWithOutput(
                requireContext(),
                "test", "-f", file2
            );
            
            // 如果任一文件存在，则认为功能已开启
            return result1.isSuccess() || result2.isSuccess();
        } catch (Exception e) {
            Log.e("ExtraFeaturesFragment", "检查阻止系统包下载状态失败", e);
            return false;
        }
    }
    
    /**
     * 执行阻止系统包下载开关操作
     * @param enable 是否开启
     */
    private void executeBlockSystemUpdateChange(boolean enable) {
        // 在后台线程执行命令
        new Thread(() -> {
            try {
                boolean success = setBlockSystemUpdateStatus(enable);
                
                mainHandler.post(() -> {
                    if (success) {
                        // 更新开关状态，临时移除监听器避免重复触发
                        if (switchBlockSystemUpdate != null) {
                            switchBlockSystemUpdate.setOnCheckedChangeListener(null);
                            switchBlockSystemUpdate.setChecked(enable);
                            // 重新设置监听器
                            setupBlockSystemUpdateListener();
                        }
                        Log.d("ExtraFeaturesFragment", enable ? "阻止系统包下载已开启" : "阻止系统包下载已关闭");
                    } else {
                        // 设置失败，恢复原状态
                        if (switchBlockSystemUpdate != null) {
                            switchBlockSystemUpdate.setOnCheckedChangeListener(null);
                            switchBlockSystemUpdate.setChecked(!enable);
                            // 重新设置监听器
                            setupBlockSystemUpdateListener();
                        }
                        showToast("设置失败");
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    // 设置失败，恢复原状态
                    if (switchBlockSystemUpdate != null) {
                        switchBlockSystemUpdate.setOnCheckedChangeListener(null);
                        switchBlockSystemUpdate.setChecked(!enable);
                        // 重新设置监听器
                        setupBlockSystemUpdateListener();
                    }
                    showToast("设置失败: " + e.getMessage());
                });
            }
        }).start();
    }
    
    /**
     * 设置阻止系统包下载开关的监听器
     */
    private void setupBlockSystemUpdateListener() {
        if (switchBlockSystemUpdate != null) {
            switchBlockSystemUpdate.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (!ShizukuShellUtils.isShizukuAvailable()) {
                    // 恢复原状态
                    buttonView.setChecked(!isChecked);
                    showShizukuUnavailableToast();
                    return;
                }
                
                // 直接执行开关操作
                executeBlockSystemUpdateChange(isChecked);
            });
        }
    }
    
    /**
     * 设置阻止系统包下载状态
     */
    private boolean setBlockSystemUpdateStatus(boolean enable) {
        try {
            String file1 = "/storage/emulated/0/Download/downloaded_rom";
            String file2 = "/storage/emulated/0/downloaded_rom";
            
            if (enable) {
                // 创建文件并添加内容
                String content = "downloaded_rom_block_update";
                
                // 确保目录存在
                String dir1 = "/storage/emulated/0/Download";
                String dir2 = "/storage/emulated/0";
                
                // 创建目录（如果不存在）
                ShizukuShellUtils.executeShellCommand(
                    requireContext(),
                    "mkdir", "-p", dir1
                );
                
                // 创建文件并写入内容
                boolean success1 = ShizukuShellUtils.executeShellCommand(
                    requireContext(),
                    "sh", "-c", "echo '" + content + "' > " + file1
                );
                
                boolean success2 = ShizukuShellUtils.executeShellCommand(
                    requireContext(),
                    "sh", "-c", "echo '" + content + "' > " + file2
                ); 
                
                return success1 && success2;
            } else {
                // 删除文件
                boolean success1 = ShizukuShellUtils.executeShellCommand(
                    requireContext(),
                    "rm", "-f", file1
                );
                
                boolean success2 = ShizukuShellUtils.executeShellCommand(
                    requireContext(),
                    "rm", "-f", file2
                );
                
                return success1 && success2;
            }
        } catch (Exception e) {
            Log.e("ExtraFeaturesFragment", "设置阻止系统包下载状态失败", e);
            return false;
        }
    }
    
    
    /**
     * 显示状态栏图标选择对话框
     */
    private void showStatusbarIconsDialog() {
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            showToast("Shizuku不可用，无法使用状态栏图标功能");
            return;
        }
        
        // 创建对话框
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_statusbar_icons, null);
        RecyclerView recyclerView = dialogView.findViewById(R.id.rv_icon_list);
        TextInputEditText etSearch = dialogView.findViewById(R.id.et_search_icon);
        MaterialCheckBox checkboxSelectAll = dialogView.findViewById(R.id.checkbox_select_all);
        TextView tvSelectedCount = dialogView.findViewById(R.id.tv_selected_count);
        
        // 设置RecyclerView
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        StatusbarIconAdapter adapter = new StatusbarIconAdapter();
        recyclerView.setAdapter(adapter);
        
        // 设置全选复选框和计数更新监听
        adapter.setOnSelectionChangedListener(() -> {
            int selectedCount = adapter.getSelectedCount();
            int totalCount = adapter.getTotalCount();
            tvSelectedCount.setText("已选 " + selectedCount + "/" + totalCount);
            
            // 更新全选框状态（不触发监听器）
            checkboxSelectAll.setOnCheckedChangeListener(null);
            if (selectedCount == 0) {
                checkboxSelectAll.setChecked(false);
            } else if (selectedCount == totalCount) {
                checkboxSelectAll.setChecked(true);
            } else {
                checkboxSelectAll.setChecked(false);
            }
            checkboxSelectAll.setOnCheckedChangeListener((buttonView, isChecked) -> {
                adapter.selectAll(isChecked);
            });
        });
        
        // 全选复选框点击事件
        checkboxSelectAll.setOnCheckedChangeListener((buttonView, isChecked) -> {
            adapter.selectAll(isChecked);
        });
        
        // 整行点击事件
        dialogView.findViewById(R.id.layout_select_all).setOnClickListener(v -> {
            checkboxSelectAll.toggle();
        });
        
        // 创建对话框
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .setNeutralButton("重置", (dialog, which) -> {
                    // 重置为默认隐藏列表：rotate,headset
                    boolean success = executeIconBlacklistCommand("rotate,headset");
                    showToast(success ? "已重置为默认隐藏列表" : "重置失败");
                })
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", (dialog, which) -> {
                    // 保存选中的图标
                    List<String> selectedIcons = adapter.getSelectedIcons();
                    String iconList = android.text.TextUtils.join(",", selectedIcons);
                    boolean success = executeIconBlacklistCommand(iconList);
                    showToast(success ? "状态栏图标设置已更新" : "更新失败");
                });
        
        // 显示对话框
        builder.show();
        
        // 设置搜索功能
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            
            @Override
            public void afterTextChanged(Editable s) {
                adapter.filterIcons(s.toString());
            }
        });
        
        // 加载图标列表
        loadStatusbarIcons(adapter);
    }
    
    /**
     * 执行状态栏图标黑名单命令
     */
    private boolean executeIconBlacklistCommand(String iconList) {
        try {
            boolean success = ShizukuShellUtils.executeShellCommand(
                requireContext(),
                "settings", "put", "secure", "icon_blacklist", iconList
            );
            
            Log.d("ExtraFeaturesFragment", "状态栏图标黑名单设置: " + iconList + ", 结果: " + success);
            return success;
        } catch (Exception e) {
            Log.e("ExtraFeaturesFragment", "设置状态栏图标黑名单失败", e);
            return false;
        }
    }
    
    /**
     * 获取当前状态栏图标黑名单
     */
    private List<String> getCurrentIconBlacklist() {
        try {
            ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(
                requireContext(),
                "settings", "get", "secure", "icon_blacklist"
            );
            
            if (result.isSuccess() && result.getOutput() != null && !result.getOutput().trim().isEmpty()) {
                String output = result.getOutput().trim();
                if (!output.equals("null")) {
                    return java.util.Arrays.asList(output.split(","));
                }
            }
        } catch (Exception e) {
            Log.e("ExtraFeaturesFragment", "获取状态栏图标黑名单失败", e);
        }
        
        return new ArrayList<>();
    }
    
    /**
     * 加载状态栏图标列表
     */
    private void loadStatusbarIcons(StatusbarIconAdapter adapter) {
        // 获取当前黑名单
        List<String> currentBlacklist = getCurrentIconBlacklist();
        
        // 创建图标列表
        List<StatusbarIconItem> iconItems = new ArrayList<>();
        
        // 定义所有可用的状态栏图标
        String[][] icons = {
            {"rotate", getString(R.string.status_bar_rotate)},
            {"data_saver", getString(R.string.status_bar_data_saver)},
            {"managed_profile", getString(R.string.status_bar_managed_profile)},
            {"moto_mode", getString(R.string.status_bar_moto_mode)},
            {"dsd", getString(R.string.status_bar_dsd)},
            {"hifi", getString(R.string.status_bar_hifi)},
            {"vivo_headset", getString(R.string.status_bar_vivo_headset)},
            {"headset", getString(R.string.status_bar_headset)},
            {"headphone", getString(R.string.status_bar_headphone)},
            {"tty", getString(R.string.status_bar_tty)},
            {"speakerphone", getString(R.string.status_bar_speakerphone)},
            {"cast", getString(R.string.status_bar_cast)},
            {"cameragesture", getString(R.string.status_bar_cameragesture)},
            {"cameratoggle", getString(R.string.status_bar_cameratoggle)},
            {"smart_pause", getString(R.string.status_bar_smart_pause)},
            {"alarm", getString(R.string.status_bar_alarm)},
            {"alarm_clock", getString(R.string.status_bar_alarm_clock)},
            {"performance_mode", getString(R.string.status_bar_performance_mode)},
            {"location", getString(R.string.status_bar_location)},
            {"record", getString(R.string.status_bar_record)},
            {"screen_record", getString(R.string.status_bar_screen_record)},
            {"stealth_mode", getString(R.string.status_bar_stealth_mode)},
            {"camera", getString(R.string.status_bar_camera)},
            {"microphone", getString(R.string.status_bar_microphone)},
            {"mute", getString(R.string.status_bar_mute)},
            {"volume", getString(R.string.status_bar_volume)},
            {"zen", getString(R.string.status_bar_zen)},
            {"monster_mode", getString(R.string.status_bar_monster_mode)},
            {"bluetooth", getString(R.string.status_bar_bluetooth)},
            {"vpn", getString(R.string.status_bar_vpn)},
            {"volte", getString(R.string.status_bar_volte)},
            {"network_speed", getString(R.string.status_bar_network_speed)},
            {"hd", getString(R.string.status_bar_hd)},
            {"high_def", getString(R.string.status_bar_high_def)},
            {"disable_sim_1", getString(R.string.status_bar_disable_sim_1)},
            {"mobile", getString(R.string.status_bar_mobile)},
            {"disable_sim_2", getString(R.string.status_bar_disable_sim_2)},
            {"airplane", getString(R.string.status_bar_airplane)},
            {"no_sim", getString(R.string.status_bar_no_sim)},
            {"wifi_deputy", getString(R.string.status_bar_wifi_deputy)},
            {"wifi", getString(R.string.status_bar_wifi)},
            {"vowifi", getString(R.string.status_bar_vowifi)},
            {"satellite", getString(R.string.status_bar_satellite)},
            {"demo_mode", getString(R.string.status_bar_demo_mode)},
            {"battery", getString(R.string.status_bar_battery)},
            {"hotspot", getString(R.string.status_bar_hotspot)},
            {"sync_failing", getString(R.string.status_bar_sync_failing)},
            {"sync_active", getString(R.string.status_bar_sync_active)},
            {"cdma_eri", getString(R.string.status_bar_cdma_eri)},
            {"clock", getString(R.string.status_bar_clock)},
            {"data_connection", getString(R.string.status_bar_data_connection)},
            {"ethernet", getString(R.string.status_bar_ethernet)},
            {"gps", getString(R.string.status_bar_gps)},
            {"ime", getString(R.string.status_bar_ime)},
            {"nfc", getString(R.string.status_bar_nfc)},
            {"phone_evdo_signal", getString(R.string.status_bar_phone_evdo_signal)},
            {"phone_signal", getString(R.string.status_bar_phone_signal)},
            {"call_strength", getString(R.string.status_bar_call_strength)},
            {"secure", getString(R.string.status_bar_secure)},
            {"sensors_off", getString(R.string.status_bar_sensors_off)},
            {"work", getString(R.string.status_bar_work)},
            {"su", getString(R.string.status_bar_su)},
            {"case", getString(R.string.status_bar_case)},
            {"no_calling", getString(R.string.status_bar_no_calling)},
            {"connected_display", getString(R.string.status_bar_connected_display)}
        };
        
        for (String[] icon : icons) {
            StatusbarIconItem item = new StatusbarIconItem();
            item.key = icon[0];
            item.name = icon[1];
            item.isSelected = currentBlacklist.contains(icon[0]);
            iconItems.add(item);
        }
        
        // 排序：已选中的排在前面，相同状态按名称排序
        Collections.sort(iconItems, (a, b) -> {
            if (a.isSelected != b.isSelected) {
                return a.isSelected ? -1 : 1;
            }
            return a.name.compareToIgnoreCase(b.name);
        });
        
        adapter.setData(iconItems);
    }
    
    // 状态栏图标项数据类
    private static class StatusbarIconItem {
        String key;
        String name;
        boolean isSelected;
    }
    
    // 状态栏图标列表适配器
    private class StatusbarIconAdapter extends RecyclerView.Adapter<StatusbarIconAdapter.ViewHolder> {
        private List<StatusbarIconItem> allIcons = new ArrayList<>();
        private List<StatusbarIconItem> filteredIcons = new ArrayList<>();
        private Runnable onSelectionChangedListener;
        
        public void setData(List<StatusbarIconItem> icons) {
            this.allIcons = new ArrayList<>(icons);
            this.filteredIcons = new ArrayList<>(icons);
            notifyDataSetChanged();
            notifySelectionChanged();
        }
        
        public void setOnSelectionChangedListener(Runnable listener) {
            this.onSelectionChangedListener = listener;
        }
        
        private void notifySelectionChanged() {
            if (onSelectionChangedListener != null) {
                onSelectionChangedListener.run();
            }
        }
        
        public void selectAll(boolean select) {
            for (StatusbarIconItem icon : allIcons) {
                icon.isSelected = select;
            }
            notifyDataSetChanged();
            notifySelectionChanged();
        }
        
        public int getSelectedCount() {
            int count = 0;
            for (StatusbarIconItem icon : allIcons) {
                if (icon.isSelected) {
                    count++;
                }
            }
            return count;
        }
        
        public int getTotalCount() {
            return allIcons.size();
        }
        
        public void filterIcons(String query) {
            query = query.toLowerCase().trim();
            filteredIcons.clear();
            
            if (query.isEmpty()) {
                filteredIcons.addAll(allIcons);
            } else {
                for (StatusbarIconItem icon : allIcons) {
                    if (icon.name.toLowerCase().contains(query) || 
                        icon.key.toLowerCase().contains(query)) {
                        filteredIcons.add(icon);
                    }
                }
                
                // 搜索结果中也让已选中的排在前面
                Collections.sort(filteredIcons, (a, b) -> {
                    if (a.isSelected != b.isSelected) {
                        return a.isSelected ? -1 : 1;
                    }
                    return a.name.compareToIgnoreCase(b.name);
                });
            }
            
            notifyDataSetChanged();
        }
        
        public List<String> getSelectedIcons() {
            List<String> selectedIcons = new ArrayList<>();
            for (StatusbarIconItem icon : allIcons) {
                if (icon.isSelected) {
                    selectedIcons.add(icon.key);
                }
            }
            return selectedIcons;
        }
        
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_statusbar_icon_checkbox, parent, false);
            return new ViewHolder(view);
        }
        
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            StatusbarIconItem icon = filteredIcons.get(position);
            
            // 设置图标名称和键值
            holder.tvName.setText(icon.name);
            holder.tvKey.setText(icon.key);
            
            // 设置复选框状态
            holder.checkbox.setChecked(icon.isSelected);
            
            // 设置点击事件
            View.OnClickListener clickListener = v -> {
                icon.isSelected = !icon.isSelected;
                holder.checkbox.setChecked(icon.isSelected);
                notifySelectionChanged();
            };
            
            holder.itemView.setOnClickListener(clickListener);
            holder.checkbox.setOnClickListener(v -> {
                icon.isSelected = holder.checkbox.isChecked();
                notifySelectionChanged();
            });
        }
        
        @Override
        public int getItemCount() {
            return filteredIcons.size();
        }
        
        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName;
            TextView tvKey;
            MaterialCheckBox checkbox;
            
            ViewHolder(View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_icon_name);
                tvKey = itemView.findViewById(R.id.tv_icon_key);
                checkbox = itemView.findViewById(R.id.checkbox);
            }
        }
    }
    
    /**
     * 获取电池健康状态文本
     */
    private String getBatteryHealthText(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD:
                return "良好";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                return "过热";
            case BatteryManager.BATTERY_HEALTH_DEAD:
                return "损坏";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                return "过压";
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE:
                return "未知故障";
            case BatteryManager.BATTERY_HEALTH_COLD:
                return "过冷";
            case BatteryManager.BATTERY_HEALTH_UNKNOWN:
            default:
                return "未知";
        }
    }
    
    /**
     * 获取电源类型文本
     */
    private String getBatteryPluggedText(int plugged) {
        switch (plugged) {
            case BatteryManager.BATTERY_PLUGGED_AC:
                return "交流电源";
            case BatteryManager.BATTERY_PLUGGED_USB:
                return "USB充电";
            case BatteryManager.BATTERY_PLUGGED_WIRELESS:
                return "无线充电";
            case 0:
                return "未连接";
            default:
                return "未知";
        }
    }
    
    /**
     * 获取充电状态详情文本（Android 14+）
     */
    private String getChargingStatusText(int chargingStatus) {
        // Android 14+ 充电状态常量
        // BATTERY_CHARGING_STATE_CHARGEABLE = 1
        // BATTERY_CHARGING_STATE_CHARGING = 2
        // BATTERY_CHARGING_STATE_DISCHARGING = 3
        // BATTERY_CHARGING_STATE_NOT_CHARGING = 4
        // BATTERY_CHARGING_STATE_FULL = 5
        switch (chargingStatus) {
            case 1:
                return "可充电";
            case 2:
                return "正在充电";
            case 3:
                return "正在放电";
            case 4:
                return "未充电";
            case 5:
                return "已充满";
            default:
                return "未知";
        }
    }
    
    /**
     * 获取容量等级文本（Android 15+）
     */
    private String getCapacityLevelText(int capacityLevel) {
        // Android 15+ 容量等级常量
        // BATTERY_CAPACITY_LEVEL_UNSUPPORTED = -1
        // BATTERY_CAPACITY_LEVEL_UNKNOWN = 0
        // BATTERY_CAPACITY_LEVEL_CRITICAL = 1
        // BATTERY_CAPACITY_LEVEL_LOW = 2
        // BATTERY_CAPACITY_LEVEL_NORMAL = 3
        // BATTERY_CAPACITY_LEVEL_HIGH = 4
        // BATTERY_CAPACITY_LEVEL_FULL = 5
        switch (capacityLevel) {
            case -1:
                return "不支持";
            case 0:
                return "未知";
            case 1:
                return "危急";
            case 2:
                return "低";
            case 3:
                return "正常";
            case 4:
                return "高";
            case 5:
                return "满";
            default:
                return "未知";
        }
    }
} 