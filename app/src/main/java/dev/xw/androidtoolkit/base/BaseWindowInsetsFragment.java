package dev.xw.androidtoolkit.base;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import dev.xw.androidtoolkit.R;
import dev.xw.androidtoolkit.util.WindowInsetsUtils;

/**
 * 基础Fragment，自动处理WindowInsets
 * 子类可以继承此类获得自动的WindowInsets处理功能
 */
public abstract class BaseWindowInsetsFragment extends Fragment {
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        // 自动应用WindowInsets处理
        applyWindowInsets(view);
    }
    
    /**
     * 应用WindowInsets处理
     * 子类可以重写此方法进行自定义配置
     * 
     * @param view Fragment的根视图
     */
    protected void applyWindowInsets(@NonNull View view) {
        WindowInsetsUtils.applyWindowInsets(
            view,
            getAppBarLayoutId(),
            getScrollViewId(),
            getClass().getSimpleName()
        );
    }
    
    /**
     * 应用自定义配置的WindowInsets处理
     * 
     * @param view Fragment的根视图
     * @param config 自定义配置
     */
    protected void applyWindowInsets(@NonNull View view, @NonNull WindowInsetsUtils.InsetConfig config) {
        WindowInsetsUtils.applyWindowInsets(
            view,
            getAppBarLayoutId(), 
            getScrollViewId(),
            getClass().getSimpleName(),
            config
        );
    }
    
    /**
     * 获取AppBarLayout的资源ID
     * 子类需要重写此方法返回正确的资源ID
     * 
     * @return AppBarLayout的资源ID
     */
    protected int getAppBarLayoutId() {
        return R.id.app_bar_layout;
    }
    
    /**
     * 获取ScrollView的资源ID
     * 子类需要重写此方法返回正确的资源ID
     * 
     * @return ScrollView的资源ID
     */
    protected abstract int getScrollViewId();
}
