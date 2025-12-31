package dev.xw.androidtoolkit.manager;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.util.Log;
import android.util.TypedValue;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import dev.xw.androidtoolkit.R;
import dev.xw.androidtoolkit.model.AppInfo;
import dev.xw.androidtoolkit.util.NetworkPolicyUtils;
import dev.xw.androidtoolkit.util.ShizukuShellUtils;
import dev.xw.androidtoolkit.util.ToastUtils;

/**
 * 应用网络管理器
 * 负责处理应用的网络限制功能
 * 
 * 功能说明：
 * 1. 使用 NetworkPolicyUtils 通过 Shizuku 执行 iptables 命令控制应用网络
 * 2. 要求安装并启动 Shizuku 服务
 * 3. 实时查询系统网络策略状态，不使用缓存
 */
public class AppNetworkManager {
    private static final String TAG = "AppNetworkManager";
    
    private final Context context;
    private final Fragment fragment;
    
    /**
     * 网络状态改变监听接口
     */
    public interface OnNetworkStateChangeListener {
        /**
         * 网络状态改变成功
         * @param appInfo 应用信息
         * @param isBlocked 是否被禁用网络
         */
        void onNetworkStateChanged(AppInfo appInfo, boolean isBlocked);
        
        /**
         * 网络状态改变失败
         * @param appInfo 应用信息
         * @param error 错误信息
         */
        void onNetworkStateChangeFailed(AppInfo appInfo, String error);
    }
    
    public AppNetworkManager(Context context, Fragment fragment) {
        this.context = context;
        this.fragment = fragment;
    }
    
    /**
     * 检查网络管理功能是否可用
     * @return 是否可用
     */
    public boolean isAvailable() {
        return NetworkPolicyUtils.isAvailable();
    }
    
    /**
     * 切换应用的网络状态（允许/禁用）
     * @param appInfo 要操作的应用信息
     * @param button 相关的按钮控件，用于更新UI状态
     * @param listener 状态改变监听器
     * 
     * 实现说明：
     * - 实时查询系统当前的网络策略状态，而不依赖缓存
     * - 根据查询结果决定执行禁用还是恢复操作
     */
    public void toggleNetworkState(AppInfo appInfo, MaterialButton button, 
                                   OnNetworkStateChangeListener listener) {

        
        // 检查root权限
        if (!ShizukuShellUtils.isRootAvailable(context)) {
            if (listener != null) {
                listener.onNetworkStateChangeFailed(appInfo, "需要Root权限");
            }
            showRootNotAvailableDialog(appInfo);
            return;
        }
        
        // 禁用按钮防止重复点击
        button.setEnabled(false);
        
        // 在后台线程执行
        new Thread(() -> {
            try {
                // 实时查询当前的网络状态（从系统读取，而非使用缓存）
                boolean currentBlocked = isNetworkBlocked(appInfo.packageName);
                boolean newState = !currentBlocked; // 切换状态
                boolean success;
                
                Log.i(TAG, "切换网络状态: " + appInfo.packageName + ", 当前=" + currentBlocked + ", 目标=" + newState);
                
                if (newState) {
                    // 禁用网络
                    success = NetworkPolicyUtils.blockAppNetwork(context, appInfo.packageName);
                    if (success) {
                        Log.i(TAG, "已禁用应用网络: " + appInfo.packageName);
                    }
                } else {
                    // 恢复网络
                    success = NetworkPolicyUtils.unblockAppNetwork(context, appInfo.packageName);
                    if (success) {
                        Log.i(TAG, "已恢复应用网络: " + appInfo.packageName);
                    }
                }
                
                if (success) {
                    // 在UI线程更新界面
                    if (fragment.getActivity() != null) {
                        fragment.requireActivity().runOnUiThread(() -> {
                            updateNetworkButton(button, newState);
                            button.setEnabled(true);
                            
                            String message = newState ? "已禁用网络" : "已恢复网络";
                            ToastUtils.showShort(fragment.requireContext(), 
                                appInfo.appName + " " + message);
                            
                            if (listener != null) {
                                listener.onNetworkStateChanged(appInfo, newState);
                            }
                        });
                    }
                } else {
                    // 操作失败 - 显示详细的错误对话框
                    if (fragment.getActivity() != null) {
                        fragment.requireActivity().runOnUiThread(() -> {
                            button.setEnabled(true);
                            showOperationFailedDialog(appInfo, newState);
                            
                            if (listener != null) {
                                listener.onNetworkStateChangeFailed(appInfo, "操作失败");
                            }
                        });
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "切换网络状态异常", e);
                if (fragment.getActivity() != null) {
                    fragment.requireActivity().runOnUiThread(() -> {
                        button.setEnabled(true);
                        ToastUtils.showShort(fragment.requireContext(), 
                            "操作异常: " + e.getMessage());
                        
                        if (listener != null) {
                            listener.onNetworkStateChangeFailed(appInfo, e.getMessage());
                        }
                    });
                }
            }
        }).start();
    }
    
    /**
     * 更新网络按钮的外观
     * @param button 按钮控件
     * @param isBlocked 是否被禁用网络
     * 
     * UI设计原则：按钮显示"即将执行的操作"，而非"当前状态"
     * - 当前已联网 → 显示"禁网"按钮，点击后禁用网络
     * - 当前已禁网 → 显示"联网"按钮，点击后恢复网络
     */
    public void updateNetworkButton(MaterialButton button, boolean isBlocked) {
        if (isBlocked) {
            // 当前已禁网 → 显示"联网"按钮（点击后恢复网络）
            button.setText("联网");
            button.setIcon(null);
            // 使用成功色，表示恢复网络
            button.setBackgroundColor(getColorFromAttribute(com.google.android.material.R.attr.colorTertiaryContainer));
            button.setTextColor(getColorFromAttribute(com.google.android.material.R.attr.colorOnTertiaryContainer));
        } else {
            // 当前已联网 → 显示"禁网"按钮（点击后禁用网络）
            button.setText("禁网");
            button.setIcon(null); // 移除图标
            // 使用错误色，表示危险操作
            button.setBackgroundColor(getColorFromAttribute(com.google.android.material.R.attr.colorErrorContainer));
            button.setTextColor(getColorFromAttribute(com.google.android.material.R.attr.colorOnErrorContainer));
        }
    }
    
    /**
     * 检查应用是否被禁用网络
     * @param packageName 应用包名
     * @return 是否被禁用
     * 
     * 实现说明：
     * - 从 SharedPreferences 读取网络禁用状态
     * - 状态在设置/移除防火墙规则时同步更新
     */
    public boolean isNetworkBlocked(String packageName) {
        return NetworkPolicyUtils.isNetworkBlocked(context, packageName);
    }
    
    
    /**
     * 从当前主题获取颜色属性
     * 支持动态配色和深色/浅色主题自动切换
     * @param attributeId 属性ID
     * @return 颜色值
     */
    private int getColorFromAttribute(int attributeId) {
        TypedValue typedValue = new TypedValue();
        context.getTheme().resolveAttribute(attributeId, typedValue, true);
        return typedValue.data;
    }
    
    /**
     * 获取应用的 UID
     */
    private int getAppUid(String packageName) {
        try {
            return context.getPackageManager()
                    .getApplicationInfo(packageName, 0).uid;
        } catch (Exception e) {
            return -1;
        }
    }
    
    /**
     * 显示 Shizuku 不可用的对话框
     */
    private void showShizukuNotAvailableDialog(AppInfo appInfo) {
        int uid = getAppUid(appInfo.packageName);
        String blockCommandIPv4 = "iptables -I OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        String blockCommandIPv6 = "ip6tables -I OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        String unblockCommandIPv4 = "iptables -D OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        String unblockCommandIPv6 = "ip6tables -D OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        
        String blockCommands = blockCommandIPv4 + " && " + blockCommandIPv6;
        String unblockCommands = unblockCommandIPv4 + " && " + unblockCommandIPv6;
        
        String allCommands = "# 禁用网络\n" + blockCommands + "\n\n# 恢复网络\n" + unblockCommands;
        
        new MaterialAlertDialogBuilder(fragment.requireContext())
                .setTitle("需要 Shizuku 权限")
                .setMessage("网络限制功能需要 Shizuku 权限。\n\n" +
                        "请确保：\n" +
                        "1. 已安装 Shizuku 应用\n" +
                        "2. Shizuku 服务已启动\n" +
                        "3. 已授权本应用使用 Shizuku\n\n" +
                        "或者您可以手动执行命令（同时禁用 IPv4 和 IPv6）：\n\n" +
                        "禁用网络：\n" + blockCommandIPv4 + "\n" + blockCommandIPv6 + "\n\n" +
                        "恢复网络：\n" + unblockCommandIPv4 + "\n" + unblockCommandIPv6)
                .setPositiveButton("复制命令", (dialog, which) -> {
                    copyToClipboard("网络命令", allCommands);
                })
                .setNegativeButton("关闭", null)
                .show();
    }
    
    /**
     * 显示操作失败的对话框
     */
    private void showOperationFailedDialog(AppInfo appInfo, boolean isBlocking) {
        int uid = getAppUid(appInfo.packageName);
        String commandIPv4;
        String commandIPv6;
        String operationName;
        
        if (isBlocking) {
            // 禁用网络失败
            commandIPv4 = "iptables -I OUTPUT -m owner --uid-owner " + uid + " -j DROP";
            commandIPv6 = "ip6tables -I OUTPUT -m owner --uid-owner " + uid + " -j DROP";
            operationName = "禁用网络";
        } else {
            // 恢复网络失败
            commandIPv4 = "iptables -D OUTPUT -m owner --uid-owner " + uid + " -j DROP";
            commandIPv6 = "ip6tables -D OUTPUT -m owner --uid-owner " + uid + " -j DROP";
            operationName = "恢复网络";
        }
        
        String commands = commandIPv4 + " && " + commandIPv6;
        
        new MaterialAlertDialogBuilder(fragment.requireContext())
                .setTitle(operationName + "失败")
                .setMessage("无法" + operationName + "：" + appInfo.appName + "\n\n" +
                        "应用包名：" + appInfo.packageName + "\n" +
                        "应用 UID：" + uid + "\n\n" +
                        "可能的原因：\n" +
                        "1. Shizuku 服务异常/Root 权限未获取\n" +
                        "您可以尝试手动执行以下命令（IPv4 和 IPv6）：\n" +
                        commandIPv4 + "\n" +
                        commandIPv6)
                .setPositiveButton("复制命令", (dialog, which) -> {
                    copyToClipboard(operationName + "命令", commands);
                })
                .setNegativeButton("关闭", null)
                .show();
    }
    
    /**
     * 显示 Root 不可用的对话框
     */
    private void showRootNotAvailableDialog(AppInfo appInfo) {
        int uid = getAppUid(appInfo.packageName);
        String blockCommandIPv4 = "iptables -I OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        String blockCommandIPv6 = "ip6tables -I OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        String unblockCommandIPv4 = "iptables -D OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        String unblockCommandIPv6 = "ip6tables -D OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        
        String blockCommands = blockCommandIPv4 + " && " + blockCommandIPv6;
        String unblockCommands = unblockCommandIPv4 + " && " + unblockCommandIPv6;
        
        String allCommands = "# 禁用网络\n" + blockCommands + "\n\n# 恢复网络\n" + unblockCommands;
        
        new MaterialAlertDialogBuilder(fragment.requireContext())
                .setTitle("需要Root权限")
                .setMessage("应用网络限制功能需要root权限。\n\n" +
                        "请确保：\n" +
                        "1. 设备已获取root权限\n" +
                        "2. Shizuku应用已授权\n\n" +
                        "或者您可以手动执行以下命令（同时禁用 IPv4 和 IPv6）：\n\n" +
                        "禁用网络：\n" + blockCommandIPv4 + "\n" + blockCommandIPv6 + "\n\n" +
                        "恢复网络：\n" + unblockCommandIPv4 + "\n" + unblockCommandIPv6)
                .setPositiveButton("复制命令", (dialog, which) -> {
                    copyToClipboard("网络命令", allCommands);
                })
                .setNegativeButton("关闭", null)
                .show();
    }
    
    /**
     * 复制文本到剪贴板
     */
    private void copyToClipboard(String label, String text) {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText(label, text);
        clipboard.setPrimaryClip(clip);
        Toast.makeText(context, "已复制命令到剪贴板", Toast.LENGTH_SHORT).show();
    }
}

