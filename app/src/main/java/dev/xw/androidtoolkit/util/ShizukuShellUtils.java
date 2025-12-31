package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import android.widget.Toast;
import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuRemoteProcess;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Method;

public class ShizukuShellUtils {

    public static boolean executeShellCommand(Context context, String... commands) {
        // 检查Shizuku服务状态
        if (!Shizuku.pingBinder()) {
            showToast(context, "Shizuku服务未连接，无法执行命令");
            return false;
        }

        // 检查Shizuku权限
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            showToast(context, "Shizuku权限未授予，无法执行命令");
            return false;
        }

        try {
            // 使用Shizuku API执行命令
            ShizukuRemoteProcess process = Shizuku.newProcess(commands, null, null);
            int exitCode = process.waitFor();
            
            if (exitCode == 0) {
                return true;
            } else {
                showToast(context, "命令执行失败，退出码: " + exitCode);
                return false;
            }
        } catch (Exception e) {
            showToast(context, "命令执行异常: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 执行shell命令并返回输出结果
     * @param context 上下文
     * @param commands 命令数组
     * @return 命令执行结果，包含输出和退出码
     */
    public static CommandResult executeShellCommandWithOutput(Context context, String... commands) {
        // 检查Shizuku服务状态
        if (!Shizuku.pingBinder()) {
            return new CommandResult(false, "Shizuku服务未连接，无法执行命令", -1);
        }

        // 检查Shizuku权限
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return new CommandResult(false, "Shizuku权限未授予，无法执行命令", -1);
        }

        try {
            // 使用Shizuku API执行命令
            ShizukuRemoteProcess process = Shizuku.newProcess(commands, null, null);
            
            // 读取输出
            StringBuilder output = new StringBuilder();
            try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            } catch (Exception e) {
                // 如果无法读取输出，继续执行
            }
            
            int exitCode = process.waitFor();
            return new CommandResult(exitCode == 0, output.toString(), exitCode);
            
        } catch (Exception e) {
            return new CommandResult(false, "命令执行异常: " + e.getMessage(), -1);
        }
    }

    /**
     * 命令执行结果类
     */
    public static class CommandResult {
        private final boolean success;
        private final String output;
        private final int exitCode;

        public CommandResult(boolean success, String output, int exitCode) {
            this.success = success;
            this.output = output;
            this.exitCode = exitCode;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getOutput() {
            return output;
        }

        public int getExitCode() {
            return exitCode;
        }
    }

    public static boolean executeShellCommand(Context context, String command) {
        return executeShellCommand(context, command.split("\\s+"));
    }

    public static boolean isShizukuAvailable() {
        return Shizuku.pingBinder() && 
               Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    public static String getShizukuStatus() {
        if (Shizuku.isPreV11()) {
            return "版本过低，不支持";
        }
        
        if (!Shizuku.pingBinder()) {
            return "服务未连接";
        }
        
        try {
            if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return "已连接并授予权限";
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                return "用户拒绝";
            } else {
                return "权限未授予";
            }
        } catch (Throwable e) {
            return "权限检查失败: " + e.getMessage();
        }
    }
    
    /**
     * 获取Shizuku应用的PackageInfo（私有辅助方法）
     * @param context 上下文
     * @return PackageInfo对象，如果未安装则返回null
     */
    private static PackageInfo getShizukuPackageInfo(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            try {
                return pm.getPackageInfo("moe.shizuku.privileged.api", 0);
            } catch (PackageManager.NameNotFoundException e) {
                // 尝试获取旧版本包名
                try {
                    return pm.getPackageInfo("moe.shizuku.privileged.api.legacy", 0);
                } catch (PackageManager.NameNotFoundException e1) {
                    return null;
                }
            }
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 检测Shizuku应用是否已安装
     * @param context 上下文
     * @return true表示已安装，false表示未安装
     */
    public static boolean isShizukuInstalled(Context context) {
        return getShizukuPackageInfo(context) != null;
    }
    
    /**
     * 获取Shizuku版本号
     * @param context 上下文
     * @return Shizuku版本号字符串，如果无法获取则返回“未知”
     */
    public static String getShizukuVersion(Context context) {
        try {
            PackageInfo packageInfo = getShizukuPackageInfo(context);
            if (packageInfo == null) {
                return "未安装";
            }
            
            String versionName = packageInfo.versionName;
            long versionCode = packageInfo.getLongVersionCode();
            return versionName + "-" + versionCode;
        } catch (Exception e) {
            return "未知";
        }
    }
    
    /**
     * 获取Shizuku工作状态
     * @return 工作状态文本
     */
    public static String getShizukuWorkingStatus() {
        if (!Shizuku.pingBinder()) {
            return "未运行";
        }
        
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return "未授权";
        }
        
        return "工作中";
    }
    
    /**
     * 检查是否有root权限
     * @param context 上下文
     * @return true表示有root权限，false表示没有
     */
    public static boolean isRootAvailable(Context context) {
        // 首先检查是否通过Shizuku获得了root权限
        if (isShizukuAvailable()) {
            try {
                // 尝试执行一个需要root权限的命令来验证
                CommandResult result = executeShellCommandWithOutput(context, "id");
                if (result.isSuccess() && result.getOutput().contains("uid=0")) {
                    return true;
                }
            } catch (Exception e) {
                Log.d("ShizukuShellUtils", "Root check via Shizuku failed: " + e.getMessage());
            }
        }
        
        // 如果Shizuku不可用或没有root，检查传统的su命令
        try {
            Process process = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String output = reader.readLine();
            reader.close();
            int exitCode = process.waitFor();
            
            return exitCode == 0 && output != null && output.contains("uid=0");
        } catch (Exception e) {
            Log.d("ShizukuShellUtils", "Traditional root check failed: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 通过root权限执行dd命令提取分区
     * @param context 上下文
     * @param partitionPath 分区路径
     * @param outputPath 输出文件路径
     * @param progressCallback 进度回调（可选）
     * @return 执行结果
     */
    public static CommandResult extractPartitionWithDD(Context context, String partitionPath, String outputPath, ProgressCallback progressCallback) {
        try {
            // 构建dd命令
            String command = "dd if=" + partitionPath + " of=" + outputPath + " bs=4096";
            
            if (progressCallback != null) {
                progressCallback.onProgress("开始提取分区: " + partitionPath);
            }
            
            // 使用Shizuku执行命令
            return executeShellCommandWithOutput(context, "su", "-c", command);

        } catch (Exception e) {
            String error = "分区提取失败: " + e.getMessage();
            Log.e("ShizukuShellUtils", error, e);
            return new CommandResult(false, error, -1);
        }
    }
    
    /**
     * 进度回调接口
     */
    public interface ProgressCallback {
        void onProgress(String message);
    }

    /**
     * 显示Toast消息
     * @param context 上下文
     * @param message 消息内容
     */
    private static void showToast(Context context, String message) {
        if (context != null) {
            try {
                Toast.makeText(context, message, Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
    
    /**
     * 创建交互式Shell进程
     * 这个方法创建一个可交互的Shell进程，用于执行多个命令
     * 
     * @return ShizukuRemoteProcess 进程对象，如果创建失败则返回null
     */
    public static ShizukuRemoteProcess newShellProcess() {
        try {
            // 检查Shizuku服务状态
            if (!Shizuku.pingBinder()) {
                return null;
            }

            // 检查Shizuku权限
            if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return null;
            }
            
            // 使用反射调用Shizuku.newProcess方法，确保兼容性
            try {
                Method newProcess = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
                newProcess.setAccessible(true);
                return (ShizukuRemoteProcess) newProcess.invoke(null, new String[]{"sh"}, null, null);
            } catch (Exception e) {
                Log.e("ShizukuShellUtils", "Error creating new process", e);
                // 如果反射失败，尝试直接调用
                return Shizuku.newProcess(new String[]{"sh"}, null, null);
            }
        } catch (Exception e) {
            Log.e("ShizukuShellUtils", "Failed to create shell process", e);
            return null;
        }
    }
    
    /**
     * 执行交互式命令
     * 向已创建的Shell进程写入命令
     * 
     * @param process Shell进程
     * @param command 要执行的命令
     * @return 是否成功写入命令
     */
    public static boolean writeCommand(ShizukuRemoteProcess process, String command) {
        if (process == null) {
            return false;
        }
        
        try {
            OutputStream out = process.getOutputStream();
            out.write((command + "\n").getBytes());
            out.flush();
            return true;
        } catch (IOException e) {
            Log.e("ShizukuShellUtils", "Failed to write command", e);
            return false;
        }
    }
    
    /**
     * 关闭Shell进程
     * 向Shell进程发送exit命令并关闭输出流
     * 
     * @param process Shell进程
     */
    public static void closeShellProcess(ShizukuRemoteProcess process) {
        if (process == null) {
            return;
        }
        
        try {
            OutputStream out = process.getOutputStream();
            out.write("exit\n".getBytes());
            out.flush();
            out.close();
        } catch (IOException e) {
            Log.e("ShizukuShellUtils", "Error closing shell process", e);
        }
    }
    
    /**
     * 强制销毁进程
     * 
     * @param process 要销毁的进程
     */
    public static void destroyProcess(ShizukuRemoteProcess process) {
        if (process == null) {
            return;
        }
        
        try {
            process.destroyForcibly();
        } catch (Exception e) {
            Log.e("ShizukuShellUtils", "Error destroying process", e);
        }
    }
} 