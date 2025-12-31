package dev.xw.androidtoolkit.util;

import android.util.Log;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.graphics.Insets;
import android.widget.ScrollView;
import android.content.res.Resources;

/**
 * WindowInsets处理工具类
 * 统一处理顶部和底部安全边距，避免代码重复
 */
public class WindowInsetsUtils {
    
    private static final String TAG = "WindowInsetsUtils";
    
    /**
     * 为Fragment应用标准的WindowInsets处理
     * 自动处理AppBarLayout的顶部安全边距和ScrollView内容的底部安全边距
     * 
     * @param rootView Fragment的根视图
     * @param appBarLayoutId AppBarLayout的资源ID
     * @param scrollViewId ScrollView的资源ID
     * @param fragmentName Fragment名称，用于日志标识
     */
    public static void applyWindowInsets(@NonNull View rootView, 
                                       int appBarLayoutId, 
                                       int scrollViewId,
                                       @NonNull String fragmentName) {
        applyWindowInsets(rootView, appBarLayoutId, scrollViewId, fragmentName, 
                         StandardInsetConfig.create());
    }
    
    /**
     * 为Fragment应用自定义配置的WindowInsets处理
     * 
     * @param rootView Fragment的根视图
     * @param appBarLayoutId AppBarLayout的资源ID
     * @param scrollViewId ScrollView的资源ID
     * @param fragmentName Fragment名称，用于日志标识
     * @param config 自定义配置
     */
    public static void applyWindowInsets(@NonNull View rootView,
                                       int appBarLayoutId,
                                       int scrollViewId,
                                       @NonNull String fragmentName,
                                       @NonNull InsetConfig config) {
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
            // 获取各种类型的窗口边距
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets statusBars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars());
            Insets navigationBars = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());
            Insets displayCutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout());
            
            // 计算顶部安全边距：包含状态栏、系统UI和刘海屏/挖孔屏的最大值
            int systemTopInset = Math.max(Math.max(statusBars.top, systemBars.top), displayCutout.top);
            
            // 处理AppBarLayout的顶部边距
            applyAppBarLayoutInsets(rootView, appBarLayoutId, systemTopInset, displayCutout, config);
            
            // 处理ScrollView内容的边距
            applyScrollViewContentInsets(rootView, scrollViewId, systemBars, navigationBars, 
                                       displayCutout, fragmentName, config);
            
            // 记录日志
            Log.d(TAG, String.format("%s WindowInsets applied - systemTopInset: %dpx, " +
                      "displayCutout.top: %dpx, navigationBars.bottom: %dpx",
                      fragmentName, systemTopInset, displayCutout.top, navigationBars.bottom));
            
            return WindowInsetsCompat.CONSUMED;
        });
    }
    
    /**
     * 为AppBarLayout应用顶部安全边距
     */
    private static void applyAppBarLayoutInsets(@NonNull View rootView,
                                              int appBarLayoutId,
                                              int systemTopInset,
                                              Insets displayCutout,
                                              @NonNull InsetConfig config) {
        com.google.android.material.appbar.AppBarLayout appBarLayout = rootView.findViewById(appBarLayoutId);
        if (appBarLayout != null) {
            // 计算最终的顶部边距
            int finalTopInset = systemTopInset + config.getTopExtraPadding();
            
            appBarLayout.setPadding(
                Math.max(appBarLayout.getPaddingLeft(), displayCutout.left),
                finalTopInset,
                Math.max(appBarLayout.getPaddingRight(), displayCutout.right),
                appBarLayout.getPaddingBottom()
            );
        }
    }
    
    /**
     * 为ScrollView内容应用安全边距
     */
    private static void applyScrollViewContentInsets(@NonNull View rootView,
                                                   int scrollViewId,
                                                   Insets systemBars,
                                                   Insets navigationBars,
                                                   Insets displayCutout,
                                                   @NonNull String fragmentName,
                                                   @NonNull InsetConfig config) {
        ScrollView scrollView = rootView.findViewById(scrollViewId);
        if (scrollView != null && scrollView.getChildCount() > 0) {
            View contentLayout = scrollView.getChildAt(0);
            if (contentLayout != null) {
                Resources resources = rootView.getResources();
                
                // 计算底部安全边距
                int systemBottomInset = Math.max(navigationBars.bottom, systemBars.bottom);
                int bottomNavBarHeight = (int) (config.getBottomNavBarHeightDp() * resources.getDisplayMetrics().density);
                int bottomExtraPadding = (int) (config.getBottomExtraPaddingDp() * resources.getDisplayMetrics().density);
                int totalBottomPadding = systemBottomInset + bottomNavBarHeight + bottomExtraPadding;
                
                // 内容区域边距设置
                contentLayout.setPadding(
                    Math.max(contentLayout.getPaddingLeft(), displayCutout.left),  // 考虑左侧刘海
                    config.getContentTopPaddingDp(),  // 内容顶部间距
                    Math.max(contentLayout.getPaddingRight(), displayCutout.right), // 考虑右侧刘海
                    totalBottomPadding    // 设置底部安全边距
                );
                
                Log.d(TAG, String.format("%s content padding applied - systemBottomInset: %dpx, " +
                          "totalBottomPadding: %dpx", 
                          fragmentName, systemBottomInset, totalBottomPadding));
            }
        }
    }
    
    /**
     * WindowInsets配置接口
     */
    public interface InsetConfig {
        /**
         * 获取顶部额外边距
         */
        int getTopExtraPadding();
        
        /**
         * 获取底部导航栏预估高度（dp）
         */
        int getBottomNavBarHeightDp();
        
        /**
         * 获取底部额外边距（dp）
         */
        int getBottomExtraPaddingDp();
        
        /**
         * 获取内容顶部边距（dp，已转换为px）
         */
        int getContentTopPaddingDp();
    }
    
    /**
     * 标准WindowInsets配置
     * 适用于大部分Fragment的标准配置
     */
    public static class StandardInsetConfig implements InsetConfig {
        private int topExtraPadding = 0;
        private int bottomNavBarHeightDp = 56; // Material Design标准底部导航栏高度
        private int bottomExtraPaddingDp = 24;  // 额外底部安全边距
        private int contentTopPaddingDp = 16;   // 内容顶部间距
        
        public static StandardInsetConfig create() {
            return new StandardInsetConfig();
        }
        
        public StandardInsetConfig setTopExtraPadding(int topExtraPadding) {
            this.topExtraPadding = topExtraPadding;
            return this;
        }
        
        public StandardInsetConfig setBottomNavBarHeightDp(int bottomNavBarHeightDp) {
            this.bottomNavBarHeightDp = bottomNavBarHeightDp;
            return this;
        }
        
        public StandardInsetConfig setBottomExtraPaddingDp(int bottomExtraPaddingDp) {
            this.bottomExtraPaddingDp = bottomExtraPaddingDp;
            return this;
        }
        
        public StandardInsetConfig setContentTopPaddingDp(int contentTopPaddingDp) {
            this.contentTopPaddingDp = contentTopPaddingDp;
            return this;
        }
        
        @Override
        public int getTopExtraPadding() {
            return topExtraPadding;
        }
        
        @Override
        public int getBottomNavBarHeightDp() {
            return bottomNavBarHeightDp;
        }
        
        @Override
        public int getBottomExtraPaddingDp() {
            return bottomExtraPaddingDp;
        }
        
        @Override
        public int getContentTopPaddingDp() {
            return contentTopPaddingDp;
        }
    }
}
