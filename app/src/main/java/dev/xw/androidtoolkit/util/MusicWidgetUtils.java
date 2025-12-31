package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.List;

/**
 * 随身听列表工具类
 * 通过 Shizuku 执行 shell 命令修改系统设置：musicwidget_list_pkg_type_key
 */
public class MusicWidgetUtils {
    private static final String TAG = "MusicWidgetUtils";
    private static final String SYSTEM_KEY = "musicwidget_list_pkg_type_key";

    /**
     * 获取当前随身听列表
     * @param context 上下文
     * @return 包名列表，如果获取失败则返回空列表
     */
    public static List<String> getMusicWidgetList(Context context) {
        List<String> packageList = new ArrayList<>();
        
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            return packageList;
        }
        
        try {
            // 使用settings list system命令获取系统设置值
            ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(
                    context,
                    new String[]{"settings", "get", "system", SYSTEM_KEY}
            );
            
            if (result.isSuccess()) {
                String propValue = result.getOutput().trim();
                // 解析JSON数组格式的属性值
                if (propValue != null && !propValue.isEmpty()) {
                    // 移除可能的引号
                    if (propValue.startsWith("\"") && propValue.endsWith("\"")) {
                        propValue = propValue.substring(1, propValue.length() - 1);
                    }
                    
                    try {
                        JSONArray jsonArray = new JSONArray(propValue);
                        for (int i = 0; i < jsonArray.length(); i++) {
                            packageList.add(jsonArray.getString(i));
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "Failed to parse JSON: " + propValue, e);
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting music widget list", e);
        }
        
        return packageList;
    }

    /**
     * 设置随身听列表
     * @param context 上下文
     * @param packageList 包名列表
     * @return 是否设置成功
     */
    public static boolean setMusicWidgetList(Context context, List<String> packageList) {
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            return false;
        }
        
        try {
            // 将包名列表转换为JSON数组字符串
            JSONArray jsonArray = new JSONArray();
            for (String packageName : packageList) {
                jsonArray.put(packageName);
            }
            String jsonString = jsonArray.toString();
            
            // 使用settings put system命令设置系统设置值
            boolean success = ShizukuShellUtils.executeShellCommand(
                    context,
                    new String[]{"settings", "put", "system", SYSTEM_KEY, jsonString}
            );
            
            return success;
        } catch (Exception e) {
            Log.e(TAG, "Error setting music widget list", e);
            return false;
        }
    }
}