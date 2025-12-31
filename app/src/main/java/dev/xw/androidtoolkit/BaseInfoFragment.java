package dev.xw.androidtoolkit;

import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.util.Log;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.app.ActivityManager;
import android.app.ActivityManager.MemoryInfo;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import java.io.File;
import java.lang.reflect.Method;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.TimeUnit;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import dev.xw.androidtoolkit.util.WindowInsetsUtils;
import com.hjq.device.compat.DeviceBrand;
import com.hjq.device.compat.DeviceMarketName;
import com.hjq.device.compat.DeviceOs;

public class BaseInfoFragment extends Fragment {
    
    private MaterialToolbar toolbar;
    private MaterialCardView cardDeviceOverview, cardStorageProgress, cardMemoryProgress, cardManufacturer, cardBuildId, cardOriginalInfo;
    private LinearLayout containerOriginalInfo, containerDeviceInfo, containerBuildInfo;
    private TextView tvDeviceName, tvDeviceModel, tvAndroidVersion, tvOsVersion;
    
    // 开机时长实时更新相关
    private Handler uptimeHandler;
    private Runnable uptimeUpdateRunnable;
    private TextView tvUptime;

    @Nullable
        @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_base_info, container, false);
        
        // 应用优化的WindowInsets处理，减少底部边距避免过多空白
        WindowInsetsUtils.applyWindowInsets(
            view, 
            R.id.app_bar_layout, 
            R.id.scroll_view_base_info, 
            "BaseInfoFragment",
            WindowInsetsUtils.StandardInsetConfig.create()
                .setBottomNavBarHeightDp(0)        // 不需要为底部导航栏预留空间
                .setBottomExtraPaddingDp(8)        // 减少额外底部边距从24dp到8dp
        );
        
        initViews(view);
        setupDeviceOverviewInfo();
        setupProgressCards();
        setupCategorizedInfo();
        
        return view;
    }
    
    private void initViews(View view) {
        toolbar = view.findViewById(R.id.toolbar);
        
        // 获取视图
        cardDeviceOverview = view.findViewById(R.id.card_device_overview);
        cardStorageProgress = view.findViewById(R.id.card_storage_progress);
        cardMemoryProgress = view.findViewById(R.id.card_memory_progress);
        cardManufacturer = view.findViewById(R.id.card_manufacturer);
        cardBuildId = view.findViewById(R.id.card_build_id);
        cardOriginalInfo = view.findViewById(R.id.card_original_info);
        
        // 获取新的信息容器
        containerOriginalInfo = view.findViewById(R.id.container_original_info);
        containerDeviceInfo = view.findViewById(R.id.container_device_info);
        containerBuildInfo = view.findViewById(R.id.container_build_info);
        
        // 获取设备概览卡片内的控件（使用通用布局）
        if (cardDeviceOverview != null) {
            tvDeviceName = cardDeviceOverview.findViewById(R.id.field_1_container).findViewById(R.id.tv_field_value);
            tvDeviceModel = cardDeviceOverview.findViewById(R.id.field_2_container).findViewById(R.id.tv_field_value);
            tvAndroidVersion = cardDeviceOverview.findViewById(R.id.field_3_container).findViewById(R.id.tv_field_value);
            tvOsVersion = cardDeviceOverview.findViewById(R.id.field_4_container).findViewById(R.id.tv_field_value);
        }
    }
    
    private void setupProgressCards() {
        // 设置存储使用率卡片
        setupStorageProgressCard();
        
        // 设置构建时间卡片
        setupBuildDateCard();
        
        // 设置存储容量卡片
        setupStorageCard();
        
        // 设置构建ID卡片
        setupBuildIdCard();
    }
    
    private void setupStorageProgressCard() {
        if (cardStorageProgress == null) return;
        
        // 隐藏第二个字段
        cardStorageProgress.findViewById(R.id.field_2_container).setVisibility(View.GONE);
        
        // 设置字段标签
        TextView tvField1Label = cardStorageProgress.findViewById(R.id.field_1_container).findViewById(R.id.tv_field_label);
        if (tvField1Label != null) tvField1Label.setText("系统版本");
        
        TextView tvSystemVersion = cardStorageProgress.findViewById(R.id.field_1_container).findViewById(R.id.tv_field_value);
        
        // 设置系统版本
        if (tvSystemVersion != null) {
            String androidVersion = "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")";
            tvSystemVersion.setText(androidVersion);
        }
        
        // 设置点击事件
        cardStorageProgress.setOnClickListener(v -> {
            String androidVersion = "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")";
            String info = "系统版本: " + androidVersion;
            copyToClipboard(requireContext(), info);
        });
    }
    
    private void setupBuildDateCard() {
        if (cardMemoryProgress == null) return;
        
        // 获取构建时间信息
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        String buildDate = sdf.format(new Date(Build.TIME));
        
        // 隐藏第二个字段
        cardMemoryProgress.findViewById(R.id.field_2_container).setVisibility(View.GONE);
        
        // 设置字段标签
        TextView tvField1Label = cardMemoryProgress.findViewById(R.id.field_1_container).findViewById(R.id.tv_field_label);
        if (tvField1Label != null) tvField1Label.setText("构建时间");
        
        TextView tvBuildDate = cardMemoryProgress.findViewById(R.id.field_1_container).findViewById(R.id.tv_field_value);
        
        // 设置构建时间
        if (tvBuildDate != null) {
            tvBuildDate.setText(buildDate);
        }
        
        // 设置点击事件
        cardMemoryProgress.setOnClickListener(v -> {
            String info = "构建时间: " + buildDate;
            copyToClipboard(requireContext(), info);
        });
    }
    
    private void setupStorageCard() {
        if (cardManufacturer == null) return;
        
        // 隐藏第二个字段
        cardManufacturer.findViewById(R.id.field_2_container).setVisibility(View.GONE);
        
        // 设置字段标签
        TextView tvField1Label = cardManufacturer.findViewById(R.id.field_1_container).findViewById(R.id.tv_field_label);
        if (tvField1Label != null) tvField1Label.setText("存储容量");
        
        TextView tvStorage = cardManufacturer.findViewById(R.id.field_1_container).findViewById(R.id.tv_field_value);
        
        // 获取并设置存储容量信息
        String storageInfo = getStorageCapacityInfo();
        if (tvStorage != null) {
            tvStorage.setText(storageInfo);
        }
        
        // 设置点击事件
        cardManufacturer.setOnClickListener(v -> {
            String info = "存储容量: " + getStorageCapacityInfo();
            copyToClipboard(requireContext(), info);
        });
    }
    
    private void setupBuildIdCard() {
        if (cardBuildId == null) return;
        
        // 隐藏第二个字段
        cardBuildId.findViewById(R.id.field_2_container).setVisibility(View.GONE);
        
        // 设置字段标签
        TextView tvField1Label = cardBuildId.findViewById(R.id.field_1_container).findViewById(R.id.tv_field_label);
        if (tvField1Label != null) tvField1Label.setText("开机时长");
        
        tvUptime = cardBuildId.findViewById(R.id.field_1_container).findViewById(R.id.tv_field_value);
        
        // 初始化开机时长显示
        updateUptimeDisplay();
        
        // 设置实时更新
        setupUptimeUpdater();
        
        // 设置点击事件
        cardBuildId.setOnClickListener(v -> {
            String uptimeInfo = getFormattedUptime();
            String info = "开机时长: " + uptimeInfo;
            copyToClipboard(requireContext(), info);
        });
    }
    
    private void setupCategorizedInfo() {
        setupOriginalInfo();
        setupDeviceBasicInfo();
        setupBuildInfo();
    }
    
    private void setupOriginalInfo() {
        if (containerOriginalInfo == null || cardOriginalInfo == null) return;
        containerOriginalInfo.removeAllViews();
        
        // 原有的信息项，只有值不为"--"时才显示（已移除"系统版本"）
        addInfoRowToContainerIfValid(containerOriginalInfo, "OEM 项目", getSystemProperty("ro.build.oem.projects", "--"));
        addInfoRowToContainerIfValid(containerOriginalInfo, "OEM 名称", getSystemProperty("ro.vivo.oem.name", "--"));
        addInfoRowToContainerIfValid(containerOriginalInfo, "VGC 版本", getSystemProperty("ro.vgc.software.version", "--"));
        
        // 检查是否有有效的信息项被添加
        if (containerOriginalInfo.getChildCount() > 0) {
            // 有有效信息项，显示整个卡片
            cardOriginalInfo.setVisibility(View.VISIBLE);
        } else {
            // 没有有效信息项，隐藏整个卡片
            cardOriginalInfo.setVisibility(View.GONE);
        }
    }
    
    private void setupDeviceBasicInfo() {
        if (containerDeviceInfo == null) return;
        containerDeviceInfo.removeAllViews();
        
        addInfoRowToContainer(containerDeviceInfo, "主板", Build.BOARD);
        addInfoRowToContainer(containerDeviceInfo, "硬件平台", Build.HARDWARE);
        addInfoRowToContainer(containerDeviceInfo, "CPU架构", getSupportedAbis());
        addInfoRowToContainer(containerDeviceInfo, "总内存", getMemoryInfo());
        addInfoRowToContainer(containerDeviceInfo, "构建指纹", Build.FINGERPRINT, false);
    }
    
    private void setupBuildInfo() {
        if (containerBuildInfo == null) return;
        containerBuildInfo.removeAllViews();
        
        // 使用 device-compat 库获取设备机型名称
        String marketName = DeviceMarketName.getMarketName(requireContext());
        if (marketName != null && !marketName.isEmpty()) {
            addInfoRowToContainer(containerBuildInfo, "机型名称", marketName);
        }
        
        // 使用 device-compat 库获取系统名称
        String osName = DeviceOs.getOsName();
        if (osName != null && !osName.isEmpty()) {
            addInfoRowToContainer(containerBuildInfo, "系统名称", osName);
        }
        
        // 使用 device-compat 库获取系统版本名称
        String osVersionName = DeviceOs.getOsVersionName();
        if (osVersionName != null && !osVersionName.isEmpty()) {
            addInfoRowToContainer(containerBuildInfo, "系统版本", osVersionName, false);
        }
    }
    
    
    private void addInfoRowToContainer(LinearLayout container, String label, String value) {
        addInfoRowToContainer(container, label, value, true);
    }
    
    private void addInfoRowToContainer(LinearLayout container, String label, String value, boolean showDivider) {
        if (container == null) return;
        
        View rowView = getLayoutInflater().inflate(R.layout.item_info_row, container, false);
        
        TextView tvLabel = rowView.findViewById(R.id.tv_info_label);
        TextView tvValue = rowView.findViewById(R.id.tv_info_value);
        View divider = rowView.findViewById(R.id.divider_info_row);
        
        tvLabel.setText(label);
        tvValue.setText(value);
        
        // 隐藏所有分割线
        if (divider != null) {
            divider.setVisibility(View.GONE);
        }
        
        // 设置点击事件复制信息
        rowView.setOnClickListener(v -> {
            copyToClipboard(requireContext(), label + ": " + value);
        });
        
        container.addView(rowView);
    }
    
    private void addInfoRowToContainerIfValid(LinearLayout container, String label, String value) {
        // 只有当值不为"--"且不为空时才添加
        if (value != null && !"--".equals(value) && !value.trim().isEmpty()) {
            addInfoRowToContainer(container, label, value, true);
        }
    }
    

    
    private void setupDeviceOverviewInfo() {
        if (cardDeviceOverview == null) return;
        
        // 显示所有4个字段
        cardDeviceOverview.findViewById(R.id.field_3_container).setVisibility(View.VISIBLE);
        cardDeviceOverview.findViewById(R.id.field_4_container).setVisibility(View.VISIBLE);
        
        // 设置字段标签
        TextView tvField1Label = cardDeviceOverview.findViewById(R.id.field_1_container).findViewById(R.id.tv_field_label);
        TextView tvField2Label = cardDeviceOverview.findViewById(R.id.field_2_container).findViewById(R.id.tv_field_label);
        TextView tvField3Label = cardDeviceOverview.findViewById(R.id.field_3_container).findViewById(R.id.tv_field_label);
        TextView tvField4Label = cardDeviceOverview.findViewById(R.id.field_4_container).findViewById(R.id.tv_field_label);
        if (tvField1Label != null) tvField1Label.setText("制造商");
        if (tvField2Label != null) tvField2Label.setText("设备代号");
        if (tvField3Label != null) tvField3Label.setText("循环次数");
        if (tvField4Label != null) tvField4Label.setText("屏幕分辨率");
        
        // 设置设备概览卡片点击事件
        cardDeviceOverview.setOnClickListener(v -> {
            // 复制设备概览信息
            String deviceInfo = getDeviceOverviewInfo();
            copyToClipboard(requireContext(), "设备信息概览: " + deviceInfo);
        });
        
        // 设置设备概览信息
        // 制造商信息
        if (tvDeviceName != null) {
           String brandName = DeviceBrand.getBrandName();
            tvDeviceName.setText(brandName);
        }
        
        // 设备代号信息
        if (tvDeviceModel != null) {
            String deviceCode = Build.DEVICE;
            tvDeviceModel.setText(deviceCode);
        }
        
        // 循环次数信息
        if (tvAndroidVersion != null) {
            String cycleCount = getBatteryCycleCount();
            tvAndroidVersion.setText(cycleCount);
        }
        
        // 屏幕分辨率信息
        if (tvOsVersion != null) {
            tvOsVersion.setText(getScreenResolution());
        }
    }
    
    private String getDeviceOverviewInfo() {
        String manufacturer = DeviceBrand.getBrandName();
        String deviceCode = Build.DEVICE;
        String cycleCount = getBatteryCycleCount();
        String screenResolution = getScreenResolution();
        
        return "制造商: " + manufacturer + ", 设备代号: " + deviceCode + ", 循环次数: " + cycleCount + ", 屏幕分辨率: " + screenResolution;
    }
    


    private String getSystemProperty(String key, String def) {
        String value = def;
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Method get = sp.getMethod("get", String.class, String.class);
            value = (String) get.invoke(null, key, def);
        } catch (Exception e) {}
        return value;
    }
    
    private String getBatteryCycleCount() {
        try {
            Context context = requireContext();
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent batteryStatus = context.registerReceiver(null, filter);
            
            if (batteryStatus != null) {
                // 获取循环次数 (Android 14+)
                String cycleCountText = "--";
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    int cycleCount = batteryStatus.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1);
                    if (cycleCount >= 0) {
                        cycleCountText = String.valueOf(cycleCount) + " 次";
                    }
                }
                
                // 获取电池技术
                String technology = batteryStatus.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
                if (technology == null || technology.trim().isEmpty()) {
                    technology = "--";
                }
                
                // 组合显示：循环次数 次/ 电池技术
                return cycleCountText + " / " + technology;
            }
        } catch (Exception e) {
            Log.e("BaseInfoFragment", "获取电池信息失败", e);
        }
        return "-- / --";
    }


    private String formatSize(long size) {
        if (size < 1024) {
            return String.format(Locale.getDefault(), "%d B", size);
        } else if (size < 1024 * 1024) {
            double kb = size / 1024.0;
            return String.format(Locale.getDefault(), "%.2f KB", kb);
        } else if (size < 1024 * 1024 * 1024) {
            double mb = size / (1024.0 * 1024);
            return String.format(Locale.getDefault(), "%.2f MB", mb);
        } else {
            double gb = size / (1024.0 * 1024 * 1024);
            return String.format(Locale.getDefault(), "%.2f GB", gb);
        }
    }
    
    private String getMemoryInfo() {
        try {
            ActivityManager activityManager = (ActivityManager) requireContext().getSystemService(Context.ACTIVITY_SERVICE);
            MemoryInfo memoryInfo = new MemoryInfo();
            activityManager.getMemoryInfo(memoryInfo);
            return formatSize(memoryInfo.totalMem);
        } catch (Exception e) {
            return "--";
        }
    }
    
    private void copyToClipboard(Context context, String text) {
        android.content.ClipboardManager clipboard = (android.content.ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        android.content.ClipData clip = android.content.ClipData.newPlainText("设备信息", text);
        clipboard.setPrimaryClip(clip);
        android.widget.Toast.makeText(context, "已复制: " + text, android.widget.Toast.LENGTH_SHORT).show();
    }
    
    private DisplayMetrics getDisplayMetrics() {
        DisplayMetrics displayMetrics = new DisplayMetrics();
        WindowManager windowManager = (WindowManager) requireContext().getSystemService(Context.WINDOW_SERVICE);
        windowManager.getDefaultDisplay().getMetrics(displayMetrics);
        return displayMetrics;
    }
    
    private String getScreenResolution() {
        DisplayMetrics metrics = getDisplayMetrics();
        return metrics.widthPixels + " x " + metrics.heightPixels;
    }
    

    
    private String getBuildTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        return sdf.format(new Date(Build.TIME));
    }
    
    private String getSupportedAbis() {
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis != null && abis.length > 0) {
            return String.join(", ", abis);
        }
        return "--";
    }
    
    private String getStorageCapacityInfo() {
        try {
            // 获取内部存储路径
            File internalStorage = Environment.getDataDirectory();
            StatFs statFs = new StatFs(internalStorage.getPath());
            
            long totalBytes;
            long availableBytes;
            
            totalBytes = statFs.getTotalBytes();
            availableBytes = statFs.getAvailableBytes();
            
            String totalSize = formatSize(totalBytes);
            String availableSize = formatSize(availableBytes);
            String usedSize = formatSize(totalBytes - availableBytes);
            
            return usedSize + " / " + totalSize;
        } catch (Exception e) {
            return "--";
        }
    }
    
    /**
     * 获取系统开机时长（秒）
     */
    private long getSystemUptime() {
        try {
            BufferedReader reader = new BufferedReader(new FileReader("/proc/uptime"));
            String line = reader.readLine();
            reader.close();
            
            if (line != null && !line.trim().isEmpty()) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length > 0) {
                    return (long) Double.parseDouble(parts[0]);
                }
            }
        } catch (IOException | NumberFormatException e) {
            // 如果读取失败，使用系统API备用方案
            return android.os.SystemClock.elapsedRealtime() / 1000;
        }
        return 0;
    }
    
    /**
     * 格式化开机时长为易读格式
     */
    private String getFormattedUptime() {
        long uptimeSeconds = getSystemUptime();
        
        long days = TimeUnit.SECONDS.toDays(uptimeSeconds);
        long hours = TimeUnit.SECONDS.toHours(uptimeSeconds) % 24;
        long minutes = TimeUnit.SECONDS.toMinutes(uptimeSeconds) % 60;
        long seconds = uptimeSeconds % 60;
        
        StringBuilder uptime = new StringBuilder();
        
        if (days > 0) {
            uptime.append(days).append("天 ");
        }
        if (hours > 0) {
            uptime.append(hours).append("小时 ");
        }
        if (minutes > 0) {
            uptime.append(minutes).append("分钟 ");
        }
        uptime.append(seconds).append("秒");
        
        return uptime.toString();
    }
    
    /**
     * 设置开机时长实时更新器
     */
    private void setupUptimeUpdater() {
        if (uptimeHandler == null) {
            uptimeHandler = new Handler(Looper.getMainLooper());
        }
        
        uptimeUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                updateUptimeDisplay();
                // 每秒更新一次
                uptimeHandler.postDelayed(this, 1000);
            }
        };
        
        // 开始更新
        uptimeHandler.post(uptimeUpdateRunnable);
    }
    
    /**
     * 更新开机时长显示
     */
    private void updateUptimeDisplay() {
        if (tvUptime != null) {
            tvUptime.setText(getFormattedUptime());
        }
    }
    
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // 停止定时器
        if (uptimeHandler != null && uptimeUpdateRunnable != null) {
            uptimeHandler.removeCallbacks(uptimeUpdateRunnable);
        }
    }
} 