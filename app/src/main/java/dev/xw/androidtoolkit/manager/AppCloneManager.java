package dev.xw.androidtoolkit.manager;

import android.content.Context;
import android.util.Log;
import android.view.View;

import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import dev.xw.androidtoolkit.model.AppInfo;
import dev.xw.androidtoolkit.util.AppCloneUtils;
import dev.xw.androidtoolkit.util.ToastUtils;

import rikka.shizuku.Shizuku;

/**
 * 应用双开管理器
 * 负责处理应用双开相关功能
 */
public class AppCloneManager {
    private static final String TAG = "AppCloneManager";
    
    private final Context context;
    private final Fragment fragment;
    
    /**
     * 双开操作监听接口
     */
    public interface OnCloneListener {
        /**
         * 双开成功
         * @param appInfo 应用信息
         */
        void onCloneSuccess(AppInfo appInfo);
        
        /**
         * 双开失败
         * @param appInfo 应用信息
         * @param error 错误信息
         */
        void onCloneFailed(AppInfo appInfo, String error);
        
        /**
         * 请求隐藏双开按钮
         * @param appInfo 应用信息
         */
        void onHideCloneButton(AppInfo appInfo);
    }
    
    public AppCloneManager(Context context, Fragment fragment) {
        this.context = context;
        this.fragment = fragment;
    }
    
    /**
     * 双开应用（将应用安装到用户999空间）
     * @param appInfo 要双开的应用信息
     * @param button 相关的按钮控件，用于更新UI状态
     * @param listener 双开操作监听器
     */
    public void cloneApp(AppInfo appInfo, MaterialButton button, OnCloneListener listener) {
        if (!Shizuku.pingBinder()) {
            ToastUtils.showError(context, "Shizuku服务未运行");
            return;
        }
        
        // 检查是否为系统应用
        if (appInfo.isSystemApp) {
            ToastUtils.showError(context, "系统应用不支持双开");
            return;
        }
        
        // 检查是否已经双开
        if (appInfo.isCloned) {
            ToastUtils.showShort(context, "应用已经双开");
            return;
        }
        
        executeCloneApp(appInfo, button, listener);
    }
    
    /**
     * 启动双开应用
     * @param appInfo 应用信息
     * @param listener 操作监听器
     */
    public void launchClonedApp(AppInfo appInfo, OnCloneListener listener) {
        if (!appInfo.isCloned) {
            ToastUtils.showError(context, "应用未双开");
            return;
        }
        
        new Thread(() -> {
            AppCloneUtils.CloneResult result = AppCloneUtils.launchClonedApp(context, appInfo.packageName);
            
            if (fragment.getActivity() != null) {
                fragment.getActivity().runOnUiThread(() -> {
                    if (!result.isSuccess()) {
                        ToastUtils.showError(context, "启动失败：" + result.getMessage());
                        if (listener != null) {
                            listener.onCloneFailed(appInfo, result.getMessage());
                        }
                    } else {
                        ToastUtils.showSuccess(context, "双开应用启动成功");
                    }
                });
            }
        }).start();
    }
    
    /**
     * 显示询问是否打开双开应用的对话框
     * @param appInfo 应用信息
     * @param listener 操作监听器
     */
    public void showLaunchAppDialog(AppInfo appInfo, OnCloneListener listener) {
        new MaterialAlertDialogBuilder(context)
            .setTitle("双开成功")
            .setMessage("应用 " + appInfo.appName + " 已成功双开，是否立即打开？")
            .setPositiveButton("打开", (dialog, which) -> {
                launchClonedApp(appInfo, listener);
            })
            .setNegativeButton("取消", null)
            .show();
    }
    
    /**
     * 检查应用是否已双开
     * @param packageName 应用包名
     * @return 是否已双开
     */
    public boolean isAppCloned(String packageName) {
        return AppCloneUtils.isAppCloned(context, packageName);
    }
    
    /**
     * 批量检查应用双开状态
     * @param appList 应用列表
     */
    public void updateCloneStatus(java.util.List<AppInfo> appList) {
        if (appList == null || appList.isEmpty()) {
            return;
        }
        
        // 获取所有已双开的应用包名集合
        java.util.Set<String> clonedPackages = AppCloneUtils.getAllClonedPackages(context);
        
        // 批量更新双开状态
        for (AppInfo app : appList) {
            app.isCloned = clonedPackages.contains(app.packageName);
        }
    }
    
    /**
     * 执行双开操作
     * @param appInfo 应用信息
     * @param button 相关按钮
     * @param listener 双开操作监听器
     */
    private void executeCloneApp(AppInfo appInfo, MaterialButton button, OnCloneListener listener) {
        button.setEnabled(false);
        button.setText("安装中...");
        
        new Thread(() -> {
            try {
                Log.d(TAG, "开始双开应用: " + appInfo.packageName);
                AppCloneUtils.CloneResult result = AppCloneUtils.cloneApp(context, appInfo.packageName);
                
                if (result.isSuccess()) {
                    // 更新应用状态
                    appInfo.isCloned = true;
                    Log.d(TAG, "双开成功: " + appInfo.packageName);
                    
                    if (fragment.getActivity() != null) {
                        fragment.getActivity().runOnUiThread(() -> {
                            button.setVisibility(View.GONE);
                            button.setEnabled(true);
                            
                            // 通知监听器
                            if (listener != null) {
                                listener.onCloneSuccess(appInfo);
                                listener.onHideCloneButton(appInfo);
                            }
                            
                            // 显示询问是否打开应用的对话框
                            showLaunchAppDialog(appInfo, listener);
                        });
                    }
                } else {
                    Log.e(TAG, "双开失败: " + result.getMessage());
                    handleCloneError(appInfo, button, listener, result.getMessage());
                }
            } catch (Exception e) {
                Log.e(TAG, "双开过程异常", e);
                handleCloneError(appInfo, button, listener, e.getMessage());
            }
        }).start();
    }
    
    /**
     * 处理双开错误
     * @param appInfo 应用信息
     * @param button 相关按钮
     * @param listener 双开操作监听器
     * @param errorMessage 错误消息
     */
    private void handleCloneError(AppInfo appInfo, MaterialButton button, OnCloneListener listener, String errorMessage) {
        if (fragment.getActivity() != null) {
            fragment.getActivity().runOnUiThread(() -> {
                button.setText("双开");
                button.setEnabled(true);
                
                if (listener != null) {
                    listener.onCloneFailed(appInfo, errorMessage);
                }
                
                ToastUtils.showError(context, "双开失败：" + errorMessage);
            });
        }
    }
}
