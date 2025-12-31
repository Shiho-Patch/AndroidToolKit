package dev.xw.androidtoolkit.util;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.appcompat.app.AppCompatDelegate;

import dev.xw.androidtoolkit.R;

/**
 * 简化版主题管理器
 * 负责管理预定义主题的切换
 */
public class ThemeManager {
    private static final String TAG = "ThemeManager";
    private static final String PREF_NAME = "theme_prefs";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_SELECTED_THEME = "selected_theme";
    private static final String KEY_USE_DYNAMIC_COLORS = "use_dynamic_colors";

    // 主题模式常量
    public static final int MODE_SYSTEM = 0;
    public static final int MODE_LIGHT = 1;
    public static final int MODE_DARK = 2;

    // 预定义主题常量
    public static final int THEME_DEFAULT = 2;  // 默认使用紫霞主题
    public static final int THEME_RED = 0;
    public static final int THEME_TEAL = 1;
    public static final int THEME_PURPLE = 2;
    public static final int THEME_GRAY_WHITE = 3;

    // 主题资源ID映射
    private static final int[] THEME_RESOURCE_IDS = {
        R.style.Theme_Androidtoolkit_Red,         // 枫叶 - 温暖红色如同秋日枫叶
        R.style.Theme_Androidtoolkit_Teal,        // 青瓷 - 清新青绿如同传统青瓷
        R.style.Theme_Androidtoolkit_Purple,      // 紫霞 - 优雅紫色如同天边霞光
        R.style.Theme_Androidtoolkit_GrayWhite    // 经典 - 黑白灰极简风格
    };

    // 主题颜色值映射（用于颜色选择器显示）
    private static final int[] THEME_COLORS = {
        0xFFD32F2F, // 枫叶 - 对应 Theme.Androidtoolkit.Red colorPrimary
        0xFF006A6B, // 青瓷 - 对应 Theme.Androidtoolkit.Teal colorPrimary
        0xFF6750A4, // 紫霞 - 对应 Theme.Androidtoolkit.Purple colorPrimary
        0xFF0F76FF  // 经典 - 对应 Theme.Androidtoolkit.GrayWhite colorPrimary（蓝色）
    };

    // 主题名称映射
    private static final String[] THEME_NAMES = {
        "枫叶", // 温暖红色如同秋日枫叶
        "青瓷", // 清新青绿如同传统青瓷
        "紫霞", // 优雅紫色如同天边霞光
        "经典"  // 黑白灰极简风格
    };

    private static volatile ThemeManager INSTANCE;
    private final SharedPreferences preferences;

    private ThemeManager(Context context) {
        this.preferences = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static ThemeManager getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (ThemeManager.class) {
                if (INSTANCE == null) {
                    INSTANCE = new ThemeManager(context);
                }
            }
        }
        return INSTANCE;
    }

    /**
     * 初始化主题
     * 应在Application.onCreate()中调用
     */
    public void initTheme(Context context) {
        // 设置日夜模式
        applyThemeMode(getThemeMode());
        Log.d(TAG, "主题管理器初始化完成");
    }

    /**
     * 应用主题到活动
     * 应在Activity.onCreate()中调用，在setContentView之前
     */
    public void applyTheme(Activity activity) {
        int selectedTheme = getSelectedTheme();
        int themeResourceId = getThemeResourceId(selectedTheme);
        
        Log.d(TAG, "应用预定义主题: " + selectedTheme + ", 资源ID: " + themeResourceId);
        
        // 应用选中的主题
        activity.setTheme(themeResourceId);
        
        Log.d(TAG, "主题应用完成");
    }

    /**
     * 设置选中的主题
     */
    public void setSelectedTheme(int themeIndex, Activity activity) {
        Log.d(TAG, "设置主题: " + themeIndex);
        preferences.edit().putInt(KEY_SELECTED_THEME, themeIndex).apply();
        
        if (activity != null) {
            Log.d(TAG, "立即应用主题变更");
            // 设置主题变更标记，以便在重建后保持在当前页面
            activity.getIntent().putExtra("theme_change", true);
            activity.recreate();
        }
    }

    /**
     * 获取当前选中的主题
     */
    public int getSelectedTheme() {
        return preferences.getInt(KEY_SELECTED_THEME, THEME_DEFAULT);
    }

    /**
     * 根据主题索引获取主题资源ID
     */
    public int getThemeResourceId(int themeIndex) {
        if (themeIndex >= 0 && themeIndex < THEME_RESOURCE_IDS.length) {
            return THEME_RESOURCE_IDS[themeIndex];
        }
        return THEME_RESOURCE_IDS[THEME_DEFAULT];
    }

    /**
     * 根据主题索引获取主题颜色
     */
    public int getThemeColor(int themeIndex) {
        if (themeIndex >= 0 && themeIndex < THEME_COLORS.length) {
            return THEME_COLORS[themeIndex];
        }
        return THEME_COLORS[THEME_DEFAULT];
    }

    /**
     * 获取当前主题颜色
     */
    public int getCurrentThemeColor() {
        return getThemeColor(getSelectedTheme());
    }

    /**
     * 获取所有可用的主题颜色
     */
    public int[] getAllThemeColors() {
        return THEME_COLORS.clone();
    }

    /**
     * 根据颜色找到对应的主题索引
     */
    public int getThemeIndexByColor(int color) {
        for (int i = 0; i < THEME_COLORS.length; i++) {
            if (THEME_COLORS[i] == color) {
                return i;
            }
        }
        return THEME_DEFAULT;
    }

    /**
     * 根据主题索引获取主题名称
     */
    public String getThemeName(int themeIndex) {
        if (themeIndex >= 0 && themeIndex < THEME_NAMES.length) {
            return THEME_NAMES[themeIndex];
        }
        return THEME_NAMES[THEME_DEFAULT];
    }

    /**
     * 获取当前主题名称
     */
    public String getCurrentThemeName() {
        return getThemeName(getSelectedTheme());
    }

    /**
     * 设置主题模式
     */
    public void setThemeMode(int themeMode, Activity activity) {
        preferences.edit().putInt(KEY_THEME_MODE, themeMode).apply();
        applyThemeMode(themeMode);
        
        if (activity != null) {
            activity.getIntent().putExtra("theme_change", true);
            activity.recreate();
        }
    }

    /**
     * 设置主题模式（不立即应用）
     */
    public void setThemeMode(int themeMode) {
        setThemeMode(themeMode, null);
    }

    /**
     * 获取当前主题模式
     */
    public int getThemeMode() {
        return preferences.getInt(KEY_THEME_MODE, MODE_SYSTEM);
    }

    /**
     * 应用主题模式
     */
    private void applyThemeMode(int themeMode) {
        switch (themeMode) {
            case MODE_LIGHT:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case MODE_DARK:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            case MODE_SYSTEM:
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
        }
    }

    /**
     * 刷新主题
     */
    public void refreshTheme(Activity activity) {
        Log.d(TAG, "刷新主题");
        
        // 重建活动来应用主题变更
        activity.getIntent().putExtra("theme_change", true);
        activity.recreate();
    }

    // 保持兼容性的方法（供旧代码调用）
    
    /**
     * @deprecated 使用 getCurrentThemeColor() 替代
     */
    @Deprecated
    public int getCustomSeedColor(Context context) {
        return getCurrentThemeColor();
    }

    /**
     * @deprecated 使用 setSelectedTheme() 替代
     */
    @Deprecated
    public void setCustomSeedColor(int color, Activity activity) {
        int themeIndex = getThemeIndexByColor(color);
        setSelectedTheme(themeIndex, activity);
    }

    /**
     * @deprecated 不再需要此功能
     */
    @Deprecated
    public void resetCustomSeedColor() {
        setSelectedTheme(THEME_DEFAULT, null);
    }
    
    /**
     * 设置是否使用动态颜色（Material You）
     */
    public void setUseDynamicColors(boolean useDynamicColors) {
        Log.d(TAG, "设置动态颜色: " + useDynamicColors);
        preferences.edit().putBoolean(KEY_USE_DYNAMIC_COLORS, useDynamicColors).apply();
    }
    
    /**
     * 获取是否使用动态颜色（Material You）
     */
    public boolean isUseDynamicColors() {
        return preferences.getBoolean(KEY_USE_DYNAMIC_COLORS, false);
    }
    
    // 移除自定义的状态栏处理逻辑，使用系统原生的处理方式
}