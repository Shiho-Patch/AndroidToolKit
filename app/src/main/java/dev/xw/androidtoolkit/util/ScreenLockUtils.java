package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.provider.Settings;
import android.widget.Toast;

/**
 * 锁屏控制工具类
 * 通过Shizuku实现对锁屏超时设置的控制
 */
public class ScreenLockUtils {

    /**
     * 获取当前屏幕超时时间（毫秒）
     * @param context 上下文
     * @return 超时时间，失败返回-1
     */
    public static int getScreenTimeout(Context context) {
        try {
            return Settings.System.getInt(context.getContentResolver(), 
                    Settings.System.SCREEN_OFF_TIMEOUT);
        } catch (Settings.SettingNotFoundException e) {
            e.printStackTrace();
            return -1;
        }
    }

    /**
     * 设置屏幕超时时间
     * @param context 上下文
     * @param timeoutMs 超时时间（毫秒）
     * @return 是否设置成功
     */
    public static boolean setScreenTimeout(Context context, int timeoutMs) {
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            showToast(context, "Shizuku服务未连接或权限未授予");
            return false;
        }

        try {
            // 使用settings命令设置超时时间
            String command = "settings put system " + Settings.System.SCREEN_OFF_TIMEOUT + " " + timeoutMs;
            ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(
                    context, command.split("\\s+"));
            return result.isSuccess();
        } catch (Exception e) {
            showToast(context, "设置超时失败: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 显示Toast消息
     * @param context 上下文
     * @param message 消息内容
     */
    private static void showToast(Context context, String message) {
        if (context != null) {
            try {
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
} 