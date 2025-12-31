package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

/**
 * 电量伪装工具
 * 通过 Shizuku 执行 shell：cmd battery set level <0-100> / cmd battery reset
 */
public class BatteryUtils {

    /**
     * 获取当前系统电量百分比（0-100）
     */
    public static int getCurrentBatteryLevel(Context context) {
        try {
            BatteryManager batteryManager = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
            if (batteryManager != null) {
                // Android 5.0+ (API 21+) 可以直接使用 BatteryManager
                return batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            } else {
                // 回退方案：通过广播获取
                IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
                Intent batteryStatus = context.registerReceiver(null, filter);
                if (batteryStatus != null) {
                    int level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                    int scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                    if (level >= 0 && scale > 0) {
                        return (int) ((level / (float) scale) * 100);
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        // 如果获取失败，返回50作为默认值
        return 50;
    }

    /**
     * 设置电量百分比（0-100）
     */
    public static boolean setBatteryLevel(Context context, int percent) {
        if (percent < 0) percent = 0;
        if (percent > 100) percent = 100;
        // 先尝试 cmd battery（新）
        boolean ok = ShizukuShellUtils.executeShellCommand(
                context,
                new String[]{"cmd", "battery", "set", "level", String.valueOf(percent)}
        );
        if (ok) {
            // 尝试让系统进入“模拟供电”模式，确保数值生效
            ShizukuShellUtils.executeShellCommand(context, new String[]{"cmd", "battery", "unplug"});
            return true;
        }
        // 回退到 dumpsys battery（旧）
        ok = ShizukuShellUtils.executeShellCommand(
                context,
                new String[]{"dumpsys", "battery", "set", "level", String.valueOf(percent)}
        );
        if (ok) {
            ShizukuShellUtils.executeShellCommand(context, new String[]{"dumpsys", "battery", "unplug"});
        }
        return ok;
    }

    /**
     * 还原系统电池状态
     */
    public static boolean resetBattery(Context context) {
        boolean ok = ShizukuShellUtils.executeShellCommand(
                context,
                new String[]{"cmd", "battery", "reset"}
        );
        if (!ok) {
            ok = ShizukuShellUtils.executeShellCommand(
                    context,
                    new String[]{"dumpsys", "battery", "reset"}
            );
        }
        return ok;
    }
}

