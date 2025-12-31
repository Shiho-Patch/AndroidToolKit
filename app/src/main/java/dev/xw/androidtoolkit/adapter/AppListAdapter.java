package dev.xw.androidtoolkit.adapter;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import dev.xw.androidtoolkit.R;
import dev.xw.androidtoolkit.model.AppInfo;
import dev.xw.androidtoolkit.util.ToastUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 应用列表适配器
 * 负责展示应用列表和处理用户交互
 */
public class AppListAdapter extends RecyclerView.Adapter<AppListAdapter.VH> {
    private static final String TAG = "AppListAdapter";
    
    private List<AppInfo> data = new ArrayList<>();
    private final Context context;
    private final OnAppActionListener listener;
    
    /**
     * 应用操作监听接口
     */
    public interface OnAppActionListener {
        /**
         * 切换应用状态（启用/禁用）
         * @param appInfo 应用信息
         * @param button 按钮控件
         */
        void onToggleAppState(AppInfo appInfo, MaterialButton button);
        
        /**
         * 双开应用
         * @param appInfo 应用信息
         * @param button 按钮控件
         */
        void onCloneApp(AppInfo appInfo, MaterialButton button);
        
        /**
         * 切换应用网络状态（允许/禁用）
         * @param appInfo 应用信息
         * @param button 按钮控件
         */
        void onToggleNetworkState(AppInfo appInfo, MaterialButton button);
        
        /**
         * 更新应用状态按钮外观
         * @param button 按钮控件
         * @param isEnabled 是否启用
         */
        void onUpdateAppStateButton(MaterialButton button, boolean isEnabled);
        
        /**
         * 更新网络按钮外观
         * @param button 按钮控件
         * @param isBlocked 是否禁用网络
         */
        void onUpdateNetworkButton(MaterialButton button, boolean isBlocked);
        
        /**
         * 显示Toast消息
         * @param message 消息内容
         */
        void onShowToast(String message);
    }
    
    /**
     * 构造函数
     * @param context 上下文
     * @param listener 操作监听器
     */
    public AppListAdapter(Context context, OnAppActionListener listener) {
        this.context = context;
        this.listener = listener;
    }
    
    /**
     * 设置数据列表
     * @param data 应用信息列表
     */
    public void setData(List<AppInfo> data) {
        this.data = data != null ? new ArrayList<>(data) : new ArrayList<>();
    }
    
    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
            .inflate(R.layout.item_app_info, parent, false);
        return new VH(v);
    }
    
    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        AppInfo info = data.get(position);
        
        // 加载应用图标
        loadAppIcon(info);
        
        // 设置基本信息
        holder.ivIcon.setImageDrawable(info.icon);
        holder.tvName.setText(info.appName);
        holder.tvPkg.setText(info.packageName);
        
        // 设置版本信息
        holder.tvVersion.setText(info.getVersionString());
        
        // 设置SDK信息
        holder.tvSdk.setText(info.getSdkString());
        
        // 设置UID信息
        holder.tvUid.setText(info.getUidString());
        
        // 更新应用状态按钮
        if (listener != null) {
            listener.onUpdateAppStateButton(holder.btnToggle, info.isEnabled);
        }
        
        // 更新网络按钮 - 使用AppInfo中预加载的状态
        if (listener != null) {
            listener.onUpdateNetworkButton(holder.btnNetwork, info.isNetworkBlocked);
        }
        
        // 设置双开按钮的可见性
        setupCloneButton(holder, info);
        
        // 设置点击监听器
        setupClickListeners(holder, info);
    }
    
    /**
     * 加载应用图标
     * @param info 应用信息
     */
    private void loadAppIcon(AppInfo info) {
        if (info.icon == null) {
            try {
                PackageManager pm = context.getPackageManager();
                info.icon = pm.getApplicationIcon(info.packageName);
            } catch (PackageManager.NameNotFoundException e) {
                Log.w(TAG, "应用图标加载失败: " + info.packageName);
                info.icon = context.getPackageManager().getDefaultActivityIcon();
            } catch (Exception e) {
                Log.e(TAG, "加载应用图标时发生异常", e);
                info.icon = context.getPackageManager().getDefaultActivityIcon();
            }
        }
    }
    
    /**
     * 设置双开按钮
     * @param holder ViewHolder
     * @param info 应用信息
     */
    private void setupCloneButton(VH holder, AppInfo info) {
        // 只对用户应用且未双开的应用显示双开按钮
        if (!info.isSystemApp && !info.isCloned) {
            holder.btnClone.setVisibility(View.VISIBLE);
            holder.btnClone.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onCloneApp(info, holder.btnClone);
                }
            });
        } else {
            holder.btnClone.setVisibility(View.GONE);
        }
    }
    
    /**
     * 设置点击监听器
     * @param holder ViewHolder
     * @param info 应用信息
     */
    private void setupClickListeners(VH holder, AppInfo info) {
        // 状态切换按钮点击
        holder.btnToggle.setOnClickListener(v -> {
            if (listener != null) {
                listener.onToggleAppState(info, holder.btnToggle);
            }
        });
        
        // 网络开关按钮点击
        holder.btnNetwork.setOnClickListener(v -> {
            if (listener != null) {
                listener.onToggleNetworkState(info, holder.btnNetwork);
            }
        });
        
        // 长按复制应用信息
        holder.itemView.setOnClickListener(v -> copyAppInfoToClipboard(info));
    }
    
    /**
     * 复制应用信息到剪贴板
     * @param info 应用信息
     */
    private void copyAppInfoToClipboard(AppInfo info) {
        try {
            String text = info.getFullInfoString();
            
            ClipboardManager clipboard = (ClipboardManager) 
                context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                ClipData clip = ClipData.newPlainText("应用信息", text);
                clipboard.setPrimaryClip(clip);
                
                if (listener != null) {
                    listener.onShowToast("已复制应用信息");
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "复制应用信息失败", e);
            if (listener != null) {
                listener.onShowToast("复制失败");
            }
        }
    }
    
    @Override
    public int getItemCount() {
        return data.size();
    }
    
    /**
     * ViewHolder类
     */
    public static class VH extends RecyclerView.ViewHolder {
        final ImageView ivIcon;
        final TextView tvName;
        final TextView tvPkg;
        final TextView tvVersion;
        final TextView tvSdk;
        final TextView tvUid;
        final MaterialButton btnToggle;
        final MaterialButton btnClone;
        final MaterialButton btnNetwork;
        
        VH(@NonNull View view) {
            super(view);
            ivIcon = view.findViewById(R.id.iv_icon);
            tvName = view.findViewById(R.id.tv_app_name);
            tvPkg = view.findViewById(R.id.tv_pkg);
            tvVersion = view.findViewById(R.id.tv_version);
            tvSdk = view.findViewById(R.id.tv_sdk);
            tvUid = view.findViewById(R.id.tv_uid);
            btnToggle = view.findViewById(R.id.btn_toggle);
            btnClone = view.findViewById(R.id.btn_clone);
            btnNetwork = view.findViewById(R.id.btn_network);
        }
    }
}
