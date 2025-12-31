package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.widget.Toast;

/**
 * Toast统一管理工具类
 * 提供统一的Toast显示方法，避免代码重复
 */
public class ToastUtils {
    
    /**
     * 显示短时间Toast
     * @param context 上下文
     * @param message 要显示的消息
     */
    public static void showShort(Context context, String message) {
        if (context != null && message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
        }
    }
    
    /**
     * 显示长时间Toast
     * @param context 上下文
     * @param message 要显示的消息
     */
    public static void showLong(Context context, String message) {
        if (context != null && message != null) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show();
        }
    }
    
    /**
     * 显示格式化的Toast消息
     * @param context 上下文
     * @param format 格式化字符串
     * @param args 格式化参数
     */
    public static void showFormatted(Context context, String format, Object... args) {
        if (context != null && format != null) {
            String message = String.format(format, args);
            showShort(context, message);
        }
    }
    
    /**
     * 显示错误Toast（长时间显示）
     * @param context 上下文
     * @param errorMessage 错误消息
     */
    public static void showError(Context context, String errorMessage) {
        showLong(context, "错误：" + errorMessage);
    }
    
    /**
     * 显示成功Toast
     * @param context 上下文
     * @param successMessage 成功消息
     */
    public static void showSuccess(Context context, String successMessage) {
        showShort(context,  successMessage);
    }
}
