package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import dev.xw.androidtoolkit.MainActivity;
import dev.xw.androidtoolkit.R;

import java.util.Arrays;
import java.util.List;

/**
 * App Shortcuts 管理器
 * 用于动态创建、更新和管理应用快捷方式
 */
public class AppShortcutsManager {
    
    private static final String TAG = "AppShortcutsManager";
    
    // 快捷方式ID常量
    public static final String SHORTCUT_QUICK_COMMAND = "quick_command";
    public static final String SHORTCUT_DEVELOPER_OPTIONS = "developer_options";
    public static final String SHORTCUT_APP_MANAGER = "app_manager";
    public static final String SHORTCUT_BACKGROUND_STYLE = "background_style";
    
    /**
     * 初始化动态快捷方式
     * 建议在应用启动时调用
     */
    public static void initializeDynamicShortcuts(Context context) {
        ShortcutManager shortcutManager = context.getSystemService(ShortcutManager.class);
        if (shortcutManager == null) {
            Log.e(TAG, "无法获取ShortcutManager");
            return;
        }
        
        try {
                         // 创建动态快捷方式列表
             List<ShortcutInfo> shortcuts = Arrays.asList(
                 createAppManagerShortcut(context),
                 createQuickCommandShortcut(context),
                 createBackgroundStyleShortcut(context),
                 createDeveloperOptionsShortcut(context)
             );
            
            // 设置动态快捷方式
            shortcutManager.setDynamicShortcuts(shortcuts);
            Log.d(TAG, "动态快捷方式初始化完成");
            
        } catch (Exception e) {
            Log.e(TAG, "初始化动态快捷方式失败", e);
        }
    }
    
         /**
      * 创建快速命令快捷方式
      */
    private static ShortcutInfo createQuickCommandShortcut(Context context) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("androidtoolkit://quickcommand"), context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        
        return new ShortcutInfo.Builder(context, SHORTCUT_QUICK_COMMAND)
                .setShortLabel(context.getString(R.string.shortcut_command_short))
                .setIcon(Icon.createWithResource(context, R.drawable.ic_shell))
                .setIntent(intent)
                .build();
        }
    
    /**
     * 创建开发者选项快捷方式
     */
    private static ShortcutInfo createDeveloperOptionsShortcut(Context context) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("androidtoolkit://developeroptions"), context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        
        return new ShortcutInfo.Builder(context, SHORTCUT_DEVELOPER_OPTIONS)
                .setShortLabel(context.getString(R.string.shortcut_developer_short))
                .setIcon(Icon.createWithResource(context, R.drawable.ic_terminal))
                .setIntent(intent)
                .build();
    }
    
    /**
     * 创建APP管理快捷方式
     */
    private static ShortcutInfo createAppManagerShortcut(Context context) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("androidtoolkit://appmanager"), context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        
        return new ShortcutInfo.Builder(context, SHORTCUT_APP_MANAGER)
                .setShortLabel(context.getString(R.string.shortcut_appmanager_short))
                .setIcon(Icon.createWithResource(context, R.drawable.ic_apps))
                .setIntent(intent)
                .build();
    }
    
    /**
     * 创建后台样式修改快捷方式
     */
    private static ShortcutInfo createBackgroundStyleShortcut(Context context) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("androidtoolkit://backgroundstyle"), context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        
        return new ShortcutInfo.Builder(context, SHORTCUT_BACKGROUND_STYLE)
                .setShortLabel(context.getString(R.string.shortcut_background_style_short))
                .setIcon(Icon.createWithResource(context, R.drawable.ic_background_customize))
                .setIntent(intent)
                .build();
    }
    
    /**
     * 添加单个快捷方式
     */
    public static void addShortcut(Context context, String shortcutId) {
        ShortcutManager shortcutManager = context.getSystemService(ShortcutManager.class);
        if (shortcutManager == null) {
            return;
        }
        
        try {
                         ShortcutInfo shortcut = null;
             switch (shortcutId) {
                 case SHORTCUT_QUICK_COMMAND:
                    shortcut = createQuickCommandShortcut(context);
                    break;
                case SHORTCUT_DEVELOPER_OPTIONS:
                    shortcut = createDeveloperOptionsShortcut(context);
                    break;
                case SHORTCUT_APP_MANAGER:
                    shortcut = createAppManagerShortcut(context);
                    break;
                case SHORTCUT_BACKGROUND_STYLE:
                    shortcut = createBackgroundStyleShortcut(context);
                    break;
                default:
                    Log.w(TAG, "未知的快捷方式ID: " + shortcutId);
                    return;
            }
            
            if (shortcut != null) {
                shortcutManager.addDynamicShortcuts(Arrays.asList(shortcut));
                Log.d(TAG, "已添加快捷方式: " + shortcutId);
            }
            
        } catch (Exception e) {
            Log.e(TAG, "添加快捷方式失败: " + shortcutId, e);
        }
    }
    
    /**
     * 移除快捷方式
     */
    public static void removeShortcut(Context context, String shortcutId) {
        ShortcutManager shortcutManager = context.getSystemService(ShortcutManager.class);
        if (shortcutManager == null) {
            return;
        }
        
        try {
            shortcutManager.removeDynamicShortcuts(Arrays.asList(shortcutId));
            Log.d(TAG, "已移除快捷方式: " + shortcutId);
        } catch (Exception e) {
            Log.e(TAG, "移除快捷方式失败: " + shortcutId, e);
        }
    }
    
    /**
     * 更新快捷方式使用次数（提高排序优先级）
     */
    public static void reportShortcutUsed(Context context, String shortcutId) {
        ShortcutManager shortcutManager = context.getSystemService(ShortcutManager.class);
        if (shortcutManager == null) {
            return;
        }
        
        try {
            shortcutManager.reportShortcutUsed(shortcutId);
            Log.d(TAG, "已报告快捷方式使用: " + shortcutId);
        } catch (Exception e) {
            Log.e(TAG, "报告快捷方式使用失败: " + shortcutId, e);
        }
    }
    
    /**
     * 获取最大动态快捷方式数量
     */
    public static int getMaxShortcutCount(Context context) {
        ShortcutManager shortcutManager = context.getSystemService(ShortcutManager.class);
        if (shortcutManager == null) {
            return 0;
        }
        
        return shortcutManager.getMaxShortcutCountPerActivity();
    }
    
    /**
     * 检查是否支持快捷方式
     */
    public static boolean isShortcutSupported() {
        return true;
    }
    
    /**
     * 清除所有动态快捷方式
     */
    public static void removeAllDynamicShortcuts(Context context) {
        ShortcutManager shortcutManager = context.getSystemService(ShortcutManager.class);
        if (shortcutManager == null) {
            return;
        }
        
        try {
            shortcutManager.removeAllDynamicShortcuts();
            Log.d(TAG, "已清除所有动态快捷方式");
        } catch (Exception e) {
            Log.e(TAG, "清除动态快捷方式失败", e);
        }
    }
} 