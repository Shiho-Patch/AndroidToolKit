package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.pm.PackageManager;
import android.util.Log;
import rikka.shizuku.Shizuku;
import dev.xw.androidtoolkit.CloneUserSettingsDialogFragment;

/**
 * 应用双开工具类
 * 提供检查应用是否双开和双开应用的静态方法
 */
public class AppCloneUtils {
    private static final String TAG = "AppCloneUtils";
    private static java.util.Set<String> clonedPackages = null;
    private static long lastUpdateTime = 0;
    private static final long CACHE_EXPIRE_TIME = 30000; // 缓存30秒过期
    
    // 常量定义
    private static final String PACKAGE_PREFIX = "package:";
    private static final int PACKAGE_PREFIX_LENGTH = 8;
    
    /**
     * 获取当前设置的双开用户ID
     * @param context 上下文
     * @return 用户ID，默认为999
     */
    private static int getCloneUserId(Context context) {
        return CloneUserSettingsDialogFragment.getUserId(context);
    }
    
    /**
     * 获取所有已双开应用的包名集合
     * @param context 上下文
     * @return 已双开应用的包名集合
     */
    public static java.util.Set<String> getAllClonedPackages(Context context) {
        if (!Shizuku.pingBinder()) {
            return new java.util.HashSet<>();
        }
        
        // 如果缓存存在且未过期，直接返回缓存
        long currentTime = System.currentTimeMillis();
        if (clonedPackages != null && (currentTime - lastUpdateTime) < CACHE_EXPIRE_TIME) {
            return clonedPackages;
        }
        
        java.util.Set<String> packages = new java.util.HashSet<>();
        try {
            // 获取当前设置的用户ID
            int userId = getCloneUserId(context);
            // 使用pm命令获取指定用户空间的所有应用
            String[] commands = {"pm", "list", "packages", "--user", String.valueOf(userId)};
            ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(context, commands);
            
            if (result.isSuccess()) {
                String output = result.getOutput();
                String[] lines = output.split("\n");
                
                for (String line : lines) {
                    if (line.startsWith(PACKAGE_PREFIX)) {
                        String pkg = line.substring(PACKAGE_PREFIX_LENGTH).trim();
                        if (!pkg.isEmpty()) {
                            packages.add(pkg);
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "获取已双开应用列表失败", e);
        }
        
        // 更新缓存
        clonedPackages = packages;
        lastUpdateTime = currentTime;
        
        return packages;
    }
    
    /**
     * 检查应用是否已被双开（安装到用户999空间）
     * @param context 上下文
     * @param packageName 应用包名
     * @return 是否已双开
     */
    public static boolean isAppCloned(Context context, String packageName) {
        return getAllClonedPackages(context).contains(packageName);
    }
    
    /**
     * 清除双开应用缓存，强制下次检查重新获取
     */
    public static void clearClonedPackagesCache() {
        clonedPackages = null;
    }
    
    /**
     * 双开应用（将应用安装到用户999空间）
     * @param context 上下文
     * @param packageName 应用包名
     * @return 操作结果，包含是否成功和错误信息
     */
    public static CloneResult cloneApp(Context context, String packageName) {
        if (!Shizuku.pingBinder()) {
            return new CloneResult(false, "Shizuku服务未运行");
        }
        
        try {
            // 检查包名是否有效
            if (packageName == null || packageName.isEmpty()) {
                return new CloneResult(false, "无效的包名");
            }
            
            // 检查应用是否存在
            String appPath = null;
            try {
                PackageManager pm = context.getPackageManager();
                appPath = pm.getApplicationInfo(packageName, 0).sourceDir;
            } catch (PackageManager.NameNotFoundException e) {
                return new CloneResult(false, "应用不存在：" + packageName);
            }
            
            // 检查是否已经双开
            if (isAppCloned(context, packageName)) {
                return new CloneResult(false, "应用已经双开");
            }
            
            // 获取当前设置的用户ID
            int userId = getCloneUserId(context);
            // 直接使用系统安装命令安装应用到指定用户空间
            // -r: 替换已存在的应用
            // -d: 允许降级安装
            String[] commands = {
                "pm", "install", 
                "--user", String.valueOf(userId), 
                "-r", "-d", 
                appPath
            };
            
            Log.d(TAG, "执行系统安装命令: " + String.join(" ", commands));
            ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(context, commands);
            
            String output = result.getOutput();
            Log.d(TAG, "安装结果: " + output);
            
            // 只检查命令执行是否成功，不检查输出中是否包含"Success"
            if (!result.isSuccess()) {
                return new CloneResult(false, "双开失败: " + output);
            }
            
            // 使用更精确的方法检查应用是否安装成功
            // 首先立即检查一次，因为有些小应用可能已经安装完成
            clearClonedPackagesCache();
            if (isAppCloned(context, packageName)) {
                Log.d(TAG, "应用立即安装成功");
                return new CloneResult(true, "双开成功");
            }
            
            // 如果没有立即安装成功，使用直接命令检查方式
            Log.d(TAG, "使用直接命令检查应用安装状态");
            
            // 最多尝试10次，每次间隔1秒
            for (int attempt = 1; attempt <= 10; attempt++) {
                try {
                    Thread.sleep(1000); // 等待1秒
                    
                    // 使用pm命令直接检查指定用户空间中是否存在该应用
                    String[] checkCommands = {"pm", "list", "packages", "--user", String.valueOf(userId), packageName};
                    ShizukuShellUtils.CommandResult checkResult = 
                        ShizukuShellUtils.executeShellCommandWithOutput(context, checkCommands);
                    
                    String checkOutput = checkResult.getOutput();
                    Log.d(TAG, "检查结果 (尝试 " + attempt + "/10): " + checkOutput);
                    
                    // 如果输出包含包名，则表示应用已安装
                    if (checkOutput != null && checkOutput.contains("package:" + packageName)) {
                        Log.d(TAG, "应用安装成功，尝试次数: " + attempt);
                        // 更新缓存
                        clearClonedPackagesCache();
                        return new CloneResult(true, "双开成功");
                    }
                    
                } catch (InterruptedException e) {
                    // 忽略中断异常
                }
            }
            
            // 最后再检查一次
            clearClonedPackagesCache();
            if (isAppCloned(context, packageName)) {
                Log.d(TAG, "最终检查：应用安装成功");
                return new CloneResult(true, "双开成功");
            }
            
            Log.w(TAG, "安装检查失败，应用未在用户" + userId + "空间中找到");
            return new CloneResult(false, "安装命令执行成功，但应用未在用户" + userId + "空间中找到");
            
        } catch (Exception e) {
            return new CloneResult(false, "双开失败：" + e.getMessage());
        }
    }
    
    /**
     * 启动已双开的应用
     * @param context 上下文
     * @param packageName 应用包名
     * @return 操作结果，包含是否成功和错误信息
     */
    public static CloneResult launchClonedApp(Context context, String packageName) {
        if (!Shizuku.pingBinder()) {
            return new CloneResult(false, "Shizuku服务未运行");
        }
        
        try {
            // 检查应用是否已双开
            if (!isAppCloned(context, packageName)) {
                return new CloneResult(false, "应用未双开");
            }
            
            // 获取应用启动Activity
            PackageManager pm = context.getPackageManager();
            String launchActivity = pm.getLaunchIntentForPackage(packageName).getComponent().getClassName();
            
            // 获取当前设置的用户ID
            int userId = getCloneUserId(context);
            // 使用am命令以指定用户身份启动应用
            String[] commands = {"am", "start", "--user", String.valueOf(userId), "-n", packageName + "/" + launchActivity};
            ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(context, commands);
            
            if (!result.isSuccess()) {
                return new CloneResult(false, "启动失败: " + result.getOutput());
            }
            
            return new CloneResult(true, "启动成功");
            
        } catch (Exception e) {
            return new CloneResult(false, "启动失败：" + e.getMessage());
        }
    }
    
    /**
     * 卸载已双开的应用
     * @param context 上下文
     * @param packageName 应用包名
     * @return 操作结果，包含是否成功和错误信息
     */
    public static CloneResult uninstallClonedApp(Context context, String packageName) {
        if (!Shizuku.pingBinder()) {
            return new CloneResult(false, "Shizuku服务未运行");
        }
        
        try {
            // 检查应用是否已双开
            if (!isAppCloned(context, packageName)) {
                return new CloneResult(false, "应用未双开");
            }
            
            // 获取当前设置的用户ID
            int userId = getCloneUserId(context);
            // 使用pm命令卸载指定用户空间的应用
            String[] commands = {"pm", "uninstall", "--user", String.valueOf(userId), packageName};
            ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(context, commands);
            
            if (!result.isSuccess() || !result.getOutput().contains("Success")) {
                return new CloneResult(false, "卸载失败: " + result.getOutput());
            }
            
            return new CloneResult(true, "卸载成功");
            
        } catch (Exception e) {
            return new CloneResult(false, "卸载失败：" + e.getMessage());
        }
    }
    
    /**
     * 双开操作结果类
     */
    public static class CloneResult {
        private final boolean success;
        private final String message;
        
        public CloneResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
        
        public boolean isSuccess() {
            return success;
        }
        
        public String getMessage() {
            return message;
        }
    }
}