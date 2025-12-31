package dev.xw.androidtoolkit.manager;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.TextView;

import dev.xw.androidtoolkit.model.AppInfo;
import dev.xw.androidtoolkit.util.AppCloneUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 应用数据加载器
 * 负责异步加载应用列表数据
 */
public class AppDataLoader {
    private static final String TAG = "AppDataLoader";
    
    // 常量定义
    private static final int DEFAULT_MIN_SDK_VERSION = 0;
    private static final int UI_UPDATE_INTERVAL = 10;
    private static final String LOADING_TEXT_SCANNING = "正在扫描已安装应用...";
    private static final String LOADING_TEXT_CLONING_INFO = "正在获取双开应用信息...";
    private static final String INITIAL_PROGRESS_TEXT = "0 / 0";
    
    private final Context context;
    private final ExecutorService executor;
    private final Handler mainHandler;
    private volatile boolean isLoading = false;
    
    /**
     * 数据加载监听接口
     */
    public interface OnDataLoadListener {
        /**
         * 加载开始
         */
        void onLoadStart();
        
        /**
         * 更新加载进度
         * @param current 当前进度
         * @param total 总数
         */
        void onProgressUpdate(int current, int total);
        
        /**
         * 更新加载状态文本
         * @param statusText 状态文本
         */
        void onStatusUpdate(String statusText);
        
        /**
         * 第一阶段加载完成（基础信息）
         * @param appList 应用列表
         * @param loadTime 加载耗时
         */
        void onFirstPhaseComplete(List<AppInfo> appList, long loadTime);
        
        /**
         * 全部加载完成（包括额外信息）
         * @param appList 应用列表
         * @param totalLoadTime 总加载耗时
         */
        void onLoadComplete(List<AppInfo> appList, long totalLoadTime);
        
        /**
         * 加载失败
         * @param error 错误信息
         */
        void onLoadError(String error);
    }
    
    public AppDataLoader(Context context) {
        this.context = context;
        this.executor = Executors.newSingleThreadExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }
    
    /**
     * 异步加载应用列表
     * @param listener 加载监听器
     */
    public void loadAppsAsync(OnDataLoadListener listener) {
        if (isLoading) {
            Log.w(TAG, "数据正在加载中，忽略重复请求");
            return;
        }
        
        isLoading = true;
        final long startTime = System.currentTimeMillis();
        
        // 通知开始加载
        if (listener != null) {
            listener.onLoadStart();
            // 状态文本会在 loadAllAppsInBackground 中设置，避免重复显示
            listener.onProgressUpdate(0, 0);
        }
        
        executor.execute(() -> {
            try {
                loadAllAppsInBackground(startTime, listener);
            } catch (Exception e) {
                Log.e(TAG, "加载应用失败", e);
                mainHandler.post(() -> {
                    if (listener != null) {
                        listener.onLoadError("加载应用列表失败: " + e.getMessage());
                    }
                });
            } finally {
                isLoading = false;
            }
        });
    }
    
    /**
     * 检查是否正在加载
     * @return 是否正在加载
     */
    public boolean isLoading() {
        return isLoading;
    }
    
    /**
     * 停止加载（清理资源）
     */
    public void destroy() {
        isLoading = false;
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
        }
    }
    
    /**
     * 在后台线程中加载所有应用信息
     * @param startTime 开始加载的时间戳，用于性能统计
     * @param listener 加载监听器
     */
    private void loadAllAppsInBackground(final long startTime, OnDataLoadListener listener) {
        List<AppInfo> allApps = new ArrayList<>();
        
        PackageManager pm = context.getPackageManager();
        List<PackageInfo> pkgs = pm.getInstalledPackages(0);
        int totalApps = pkgs.size();
        
        Log.d(TAG, "loadAllApps: 发现 " + totalApps + " 个已安装应用");
        
        // 先获取所有已双开的应用包名集合
        mainHandler.post(() -> {
            if (listener != null) {
                Log.d(TAG, "状态更新: " + LOADING_TEXT_CLONING_INFO);
                listener.onStatusUpdate(LOADING_TEXT_CLONING_INFO);
            }
        });
        
        java.util.Set<String> clonedPackages = AppCloneUtils.getAllClonedPackages(context);
        Log.d(TAG, "发现 " + clonedPackages.size() + " 个已双开应用");
        
        // 第一阶段：加载基本信息
        mainHandler.post(() -> {
            if (listener != null) {
                Log.d(TAG, "状态更新: " + LOADING_TEXT_SCANNING);
                listener.onStatusUpdate(LOADING_TEXT_SCANNING);
            }
        });
        
        for (int i = 0; i < pkgs.size(); i++) {
            PackageInfo pkg = pkgs.get(i);
            if (pkg == null || pkg.applicationInfo == null) continue;
            
            AppInfo info = new AppInfo();
            info.packageName = pkg.packageName;
            info.appName = pm.getApplicationLabel(pkg.applicationInfo).toString();
            info.icon = null; // 将在适配器中按需加载
            info.versionName = pkg.versionName;
            info.versionCode = pkg.versionCode;
            info.isSystemApp = (pkg.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            
            // 获取基本详细信息
            info.applicationInfo = pkg.applicationInfo;
            info.targetSdkVersion = pkg.applicationInfo.targetSdkVersion;
            info.installTime = pkg.firstInstallTime;
            info.uid = pkg.applicationInfo.uid; // 获取应用UID
            
            // 初始化minSdkVersion，后续异步加载
            info.minSdkVersion = DEFAULT_MIN_SDK_VERSION;
            
            // 获取应用状态
            loadAppState(info, pm);
            
            // 检查应用是否已双开
            info.isCloned = clonedPackages.contains(info.packageName);
            
            allApps.add(info);
            
            // 更新进度
            final int currentProgress = i + 1;
            mainHandler.post(() -> {
                if (listener != null) {
                    listener.onProgressUpdate(currentProgress, totalApps);
                }
            });
        }
        
        // 按应用名称排序
        Collections.sort(allApps, (a, b) -> a.appName.compareToIgnoreCase(b.appName));
        
        // 第一阶段完成
        final long firstPhaseEndTime = System.currentTimeMillis();
        final long firstPhaseTime = firstPhaseEndTime - startTime;
        
        mainHandler.post(() -> {
            if (listener != null) {
                listener.onFirstPhaseComplete(new ArrayList<>(allApps), firstPhaseTime);
            }
            Log.d(TAG, "loadAllApps第一阶段: 完成，耗时 " + firstPhaseTime + "ms");
        });
        
        // 第二阶段：异步加载额外信息
        loadExtraInfoAsync(allApps, startTime, listener);
    }
    
    /**
     * 加载应用状态
     * @param appInfo 应用信息
     * @param pm PackageManager
     */
    private void loadAppState(AppInfo appInfo, PackageManager pm) {
        try {
            int state = pm.getApplicationEnabledSetting(appInfo.packageName);
            appInfo.isEnabled = state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER;
        } catch (Exception e) {
            Log.e(TAG, "加载应用状态失败: " + appInfo.packageName, e);
            appInfo.isEnabled = true; // 默认为启用状态
        }
    }
    
    /**
     * 异步加载额外信息
     * @param allApps 应用列表
     * @param startTime 开始时间
     * @param listener 加载监听器
     */
    private void loadExtraInfoAsync(List<AppInfo> allApps, long startTime, OnDataLoadListener listener) {
        PackageManager pm = context.getPackageManager();
        long extraStartTime = System.currentTimeMillis();
        int count = 0;
        
        for (AppInfo info : allApps) {
            // 获取minSdkVersion
            try {
                // 添加错误处理以防止aconfig_flags.pb文件缺失导致的崩溃
                try {
                    PackageInfo apkInfo = pm.getPackageArchiveInfo(info.applicationInfo.sourceDir, PackageManager.GET_ACTIVITIES);
                    if (apkInfo != null) {
                        info.minSdkVersion = apkInfo.applicationInfo.minSdkVersion;
                    }
                } catch (RuntimeException e) {
                    // 检查是否是由于缺少aconfig_flags.pb文件导致的错误
                    if (e.getCause() instanceof java.io.FileNotFoundException && 
                        e.getMessage() != null && 
                        e.getMessage().contains("aconfig_flags.pb")) {
                        Log.w(TAG, "跳过minSdkVersion获取，因为缺少aconfig_flags.pb文件");
                    } else {
                        throw e; // 重新抛出其他类型的RuntimeException
                    }
                }
            } catch (Exception e) {
                // 保持默认值
                Log.e(TAG, "获取minSdkVersion失败: " + info.packageName, e);
            }
            
            // 获取APK文件大小
            try {
                File apkFile = new File(info.applicationInfo.sourceDir);
                info.apkSize = apkFile.length();
            } catch (Exception e) {
                // 保持默认值0
                Log.w(TAG, "获取APK大小失败: " + info.packageName);
            }
            
            // 获取权限信息
            try {
                PackageInfo pkg = pm.getPackageInfo(info.packageName, PackageManager.GET_PERMISSIONS);
                info.permissions = pkg.requestedPermissions;
            } catch (Exception e) {
                info.permissions = new String[0];
            }
            
            // 每处理若干个应用通知一次更新
            count++;
            if (count % UI_UPDATE_INTERVAL == 0) {
                final int finalCount = count;
                final int totalCount = allApps.size();
                mainHandler.post(() -> {
                    if (listener != null) {
                        listener.onProgressUpdate(finalCount, totalCount);
                    }
                });
            }
        }
        
        // 完成后通知
        final long totalEndTime = System.currentTimeMillis();
        final long totalTime = totalEndTime - startTime;
        final long extraTime = totalEndTime - extraStartTime;
        
        mainHandler.post(() -> {
            if (listener != null) {
                listener.onLoadComplete(allApps, totalTime);
            }
            Log.d(TAG, "loadExtraInfo: 完成，耗时 " + extraTime + "ms，总耗时 " + totalTime + "ms");
        });
    }
}
