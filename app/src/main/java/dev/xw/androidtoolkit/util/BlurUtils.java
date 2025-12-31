package dev.xw.androidtoolkit.util;

import android.app.Activity;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;

/**
 * 背景模糊工具类
 */
public class BlurUtils {

    /**
     * 对Activity的根视图应用模糊效果
     * @param activity 要应用模糊效果的Activity
     * @param radius 模糊半径，值越大越模糊
     * @return 是否成功应用模糊效果
     */
    public static boolean applyBlurEffect(Activity activity, float radius) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12及以上支持RenderEffect
            View rootView = ((ViewGroup) activity.getWindow().getDecorView().getRootView()).getChildAt(0);
            rootView.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP));
            return true;
        }
        return false;
    }

    /**
     * 清除Activity根视图的模糊效果
     * @param activity 要清除模糊效果的Activity
     */
    public static void clearBlurEffect(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            View rootView = ((ViewGroup) activity.getWindow().getDecorView().getRootView()).getChildAt(0);
            rootView.setRenderEffect(null);
        }
    }
}