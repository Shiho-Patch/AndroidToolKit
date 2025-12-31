package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import com.google.android.material.color.MaterialColors;
import dev.xw.androidtoolkit.R;

/**
 * Shizuku状态显示帮助类
 */
public class ShizukuStatusHelper {

    // 状态常量
    public static final int STATUS_WORKING = 0;
    public static final int STATUS_NOT_RUNNING = 1;
    public static final int STATUS_NO_PERMISSION = 2;
    public static final int STATUS_ERROR = 3;

    /**
     * 根据Shizuku状态设置UI显示
     * @param context 上下文
     * @param statusIcon 状态图标
     * @param statusText 状态文本
     * @param status 状态代码
     */
    public static void setStatusUI(Context context, ImageView statusIcon, TextView statusText, int status) {
        // 获取主题颜色
        int primaryColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorPrimary, Color.BLUE);
        int errorColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorError, Color.RED);
        int warningColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSecondary, Color.YELLOW);
        
        switch (status) {
            case STATUS_WORKING:
                statusIcon.setImageResource(R.drawable.ic_check_circle);
                statusIcon.setImageTintList(ColorStateList.valueOf(primaryColor));
                statusText.setText("工作中");
                statusText.setTextColor(primaryColor);
                break;
                
            case STATUS_NOT_RUNNING:
                statusIcon.setImageResource(R.drawable.ic_error);
                statusIcon.setImageTintList(ColorStateList.valueOf(errorColor));
                statusText.setText("未运行");
                statusText.setTextColor(errorColor);
                break;
                
            case STATUS_NO_PERMISSION:
                statusIcon.setImageResource(R.drawable.ic_warning);
                statusIcon.setImageTintList(ColorStateList.valueOf(warningColor));
                statusText.setText("未授权");
                statusText.setTextColor(warningColor);
                break;
                
            case STATUS_ERROR:
            default:
                statusIcon.setImageResource(R.drawable.ic_error);
                statusIcon.setImageTintList(ColorStateList.valueOf(errorColor));
                statusText.setText("错误");
                statusText.setTextColor(errorColor);
                break;
        }
    }

    /**
     * 获取Shizuku状态代码
     * @return 状态代码
     */
    public static int getShizukuStatusCode() {
        if (!rikka.shizuku.Shizuku.pingBinder()) {
            return STATUS_NOT_RUNNING;
        }
        
        try {
            if (rikka.shizuku.Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return STATUS_WORKING;
            } else {
                return STATUS_NO_PERMISSION;
            }
        } catch (Throwable e) {
            return STATUS_ERROR;
        }
    }
    
    /**
     * 打开Shizuku官方网站
     * @param context 上下文
     */
    public static void openShizukuWebsite(Context context) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse("https://shizuku.rikka.app/zh-hans/introduction/"));
            context.startActivity(intent);
        } catch (Exception e) {
            // 如果无法打开浏览器，显示提示消息
            ToastUtils.showLong(context, "无法打开网页，请手动访问：https://shizuku.rikka.app/zh-hans/introduction/");
        }
    }
}