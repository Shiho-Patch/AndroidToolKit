package dev.xw.androidtoolkit.manager;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;
import android.util.TypedValue;

import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import dev.xw.androidtoolkit.model.AppInfo;
import dev.xw.androidtoolkit.util.ShizukuSystemServerApi;
import dev.xw.androidtoolkit.util.ToastUtils;

import android.content.pm.IPackageManager;

import rikka.shizuku.Shizuku;

/**
 * 应用状态管理器
 * 负责处理应用的启用/禁用状态切换
 */
public class AppStateManager {
    private static final String TAG = "AppStateManager";
    
    // 常量定义
    private static final int DEFAULT_USER_ID = 0;
    private static final int NO_SPECIAL_FLAGS = 0;
    
    private final Context context;
    private final Fragment fragment;
    
    /**
     * 状态管理监听接口
     */
    public interface OnStateChangeListener {
        /**
         * 状态改变成功
         * @param appInfo 应用信息
         * @param newState 新状态
         */
        void onStateChanged(AppInfo appInfo, boolean newState);
        
        /**
         * 状态改变失败
         * @param appInfo 应用信息
         * @param error 错误信息
         */
        void onStateChangeFailed(AppInfo appInfo, String error);
    }
    
    public AppStateManager(Context context, Fragment fragment) {
        this.context = context;
        this.fragment = fragment;
    }
    
    /**
     * 切换应用的启用/禁用状态
     * @param appInfo 要操作的应用信息
     * @param button 相关的按钮控件，用于更新UI状态
     * @param listener 状态改变监听器
     */
    public void toggleAppState(AppInfo appInfo, MaterialButton button, OnStateChangeListener listener) {
        if (!Shizuku.pingBinder()) {
            ToastUtils.showError(context, "Shizuku服务未运行");
            return;
        }

        executeToggleState(appInfo, button, listener);
    }
    
    /**
     * 更新应用状态按钮的外观
     * @param button 要更新的按钮
     * @param isEnabled 应用是否启用
     */
    public void updateAppStateButton(MaterialButton button, boolean isEnabled) {
        if (isEnabled) {
            button.setText("冻结");
            // 使用主题色作为冻结按钮的背景色
            button.setBackgroundColor(getColorFromAttribute(com.google.android.material.R.attr.colorPrimary));
            button.setTextColor(getColorFromAttribute(com.google.android.material.R.attr.colorOnPrimary));
        } else {
            button.setText("启用");
            // 使用次要容器色作为启用按钮的背景色
            button.setBackgroundColor(getColorFromAttribute(com.google.android.material.R.attr.colorSecondaryContainer));
            button.setTextColor(getColorFromAttribute(com.google.android.material.R.attr.colorOnSecondaryContainer));
        }
    }
    
    /**
     * 加载应用状态
     * @param appInfo 应用信息
     */
    public void loadAppState(AppInfo appInfo) {
        try {
            PackageManager localPm = context.getPackageManager();
            int state = localPm.getApplicationEnabledSetting(appInfo.packageName);
            appInfo.isEnabled = state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER;
        } catch (Exception e) {
            Log.e(TAG, "加载应用状态失败: " + appInfo.packageName, e);
            appInfo.isEnabled = true; // 默认为启用状态
        }
    }
    
    /**
     * 执行状态切换操作
     * @param appInfo 应用信息
     * @param button 相关按钮
     * @param listener 状态改变监听器
     */
    private void executeToggleState(AppInfo appInfo, MaterialButton button, OnStateChangeListener listener) {
        button.setEnabled(false);
        
        new Thread(() -> {
            try {
                // 检查包名是否有效
                if (appInfo.packageName == null || appInfo.packageName.isEmpty()) {
                    throw new IllegalArgumentException("无效的包名");
                }

                // 检查应用是否存在
                try {
                    PackageManager localPm = context.getPackageManager();
                    localPm.getPackageInfo(appInfo.packageName, 0);
                } catch (PackageManager.NameNotFoundException e) {
                    throw new IllegalArgumentException("应用不存在：" + appInfo.packageName);
                }

                IBinder binder = ShizukuSystemServerApi.getPackageService();
                if (binder == null) {
                    throw new RemoteException("无法获取PackageManager服务");
                }

                IPackageManager pm = IPackageManager.Stub.asInterface(binder);
                if (pm == null) {
                    throw new RemoteException("无法获取PackageManager接口");
                }

                int userId = DEFAULT_USER_ID; // 当前用户ID
                String callingPackage = context.getPackageName();

                // 设置新状态
                int newState = appInfo.isEnabled ? 
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER : 
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
                
                // 执行状态更改
                pm.setApplicationEnabledSetting(
                    appInfo.packageName,
                    newState,
                    NO_SPECIAL_FLAGS,  // 不使用特殊标志
                    userId,
                    callingPackage
                );

                // 验证状态是否生效
                PackageManager localPm = context.getPackageManager();
                int finalState = localPm.getApplicationEnabledSetting(appInfo.packageName);
                if (finalState != newState) {
                    throw new RemoteException("状态更改未生效");
                }

                // 更新应用状态
                boolean oldState = appInfo.isEnabled;
                appInfo.isEnabled = !appInfo.isEnabled;

                // 回到UI线程更新界面
                if (fragment.getActivity() != null) {
                    fragment.getActivity().runOnUiThread(() -> {
                        // 更新按钮状态
                        updateAppStateButton(button, appInfo.isEnabled);
                        button.setEnabled(true);
                        
                        // 通知监听器
                        if (listener != null) {
                            listener.onStateChanged(appInfo, appInfo.isEnabled);
                        }
                        
                        // 显示操作结果
                        String message = String.format("已%s应用 %s", 
                            appInfo.isEnabled ? "启用" : "禁用", 
                            appInfo.appName);
                        ToastUtils.showSuccess(context, message);
                    });
                }
                
            } catch (SecurityException e) {
                handleError(appInfo, button, listener, 
                    appInfo.isSystemApp ? "无法修改系统应用状态，需要更高权限（系统应用）" : "无法修改系统应用状态，需要更高权限");
            } catch (RemoteException | IllegalArgumentException e) {
                handleError(appInfo, button, listener, "操作失败：" + e.getMessage());
            } catch (Exception e) {
                Log.e(TAG, "切换应用状态时发生异常", e);
                handleError(appInfo, button, listener, "操作失败：" + e.getMessage());
            }
        }).start();
    }
    
    /**
     * 处理错误情况
     * @param appInfo 应用信息
     * @param button 相关按钮
     * @param listener 状态改变监听器
     * @param errorMessage 错误消息
     */
    private void handleError(AppInfo appInfo, MaterialButton button, OnStateChangeListener listener, String errorMessage) {
        if (fragment.getActivity() != null) {
            fragment.getActivity().runOnUiThread(() -> {
                button.setEnabled(true);
                
                if (listener != null) {
                    listener.onStateChangeFailed(appInfo, errorMessage);
                }
                
                ToastUtils.showError(context, errorMessage);
            });
        }
    }
    
    /**
     * 从当前主题获取颜色属性
     * @param attributeId 属性ID
     * @return 颜色值
     */
    private int getColorFromAttribute(int attributeId) {
        TypedValue typedValue = new TypedValue();
        context.getTheme().resolveAttribute(attributeId, typedValue, true);
        return typedValue.data;
    }
}
