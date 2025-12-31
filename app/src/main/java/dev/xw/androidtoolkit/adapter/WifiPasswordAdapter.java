package dev.xw.androidtoolkit.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.button.MaterialButton;
import dev.xw.androidtoolkit.R;
import dev.xw.androidtoolkit.util.WifiUtils;

import java.util.List;
import java.util.ArrayList;

/**
 * WiFi密码列表适配器
 * 支持搜索过滤功能
 */
public class WifiPasswordAdapter extends RecyclerView.Adapter<WifiPasswordAdapter.ViewHolder> {
    private final List<WifiUtils.WifiNetworkInfo> originalWifiNetworks;
    private final List<WifiUtils.WifiNetworkInfo> filteredWifiNetworks;
    private final OnWifiNetworkClickListener listener;

    public interface OnWifiNetworkClickListener {
        void onWifiNetworkClick(WifiUtils.WifiNetworkInfo networkInfo);
    }

    public WifiPasswordAdapter(List<WifiUtils.WifiNetworkInfo> wifiNetworks, 
                              OnWifiNetworkClickListener listener) {
        this.originalWifiNetworks = wifiNetworks;
        this.filteredWifiNetworks = new ArrayList<>(wifiNetworks);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_wifi_network, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        WifiUtils.WifiNetworkInfo networkInfo = filteredWifiNetworks.get(position);
        holder.bind(networkInfo, listener);
    }

    @Override
    public int getItemCount() {
        return filteredWifiNetworks.size();
    }

    /**
     * 执行搜索过滤
     * 支持搜索：网络名称(SSID)、WiFi密码
     * @param searchText 搜索文本，为空或null时显示所有数据
     */
    public void filter(String searchText) {
        filteredWifiNetworks.clear();
        
        if (searchText == null || searchText.trim().isEmpty()) {
            // 搜索文本为空，显示所有数据
            filteredWifiNetworks.addAll(originalWifiNetworks);
        } else {
            // 执行模糊匹配搜索
            String searchQuery = searchText.toLowerCase().trim();
            for (WifiUtils.WifiNetworkInfo network : originalWifiNetworks) {
                if (matchesSearch(network, searchQuery)) {
                    filteredWifiNetworks.add(network);
                }
            }
        }
        
        // 通知数据变化
        notifyDataSetChanged();
    }
    
    /**
     * 检查网络信息是否匹配搜索条件
     * @param network WiFi网络信息
     * @param searchQuery 搜索关键词（已转为小写）
     * @return 是否匹配
     */
    private boolean matchesSearch(WifiUtils.WifiNetworkInfo network, String searchQuery) {
        // 搜索SSID（清理后的网络名称）
        String cleanSSID = network.getCleanSSID();
        if (cleanSSID != null && cleanSSID.toLowerCase().contains(searchQuery)) {
            return true;
        }
        
        // 搜索原始SSID
        if (network.ssid != null && network.ssid.toLowerCase().contains(searchQuery)) {
            return true;
        }
        
        // 搜索WiFi密码
        if (network.password != null && !network.password.trim().isEmpty() && 
            network.password.toLowerCase().contains(searchQuery)) {
            return true;
        }
        
        return false;
    }
    
    /**
     * 更新原始数据并刷新显示
     * @param newWifiNetworks 新的WiFi网络列表
     */
    public void updateData(List<WifiUtils.WifiNetworkInfo> newWifiNetworks) {
        originalWifiNetworks.clear();
        originalWifiNetworks.addAll(newWifiNetworks);
        
        // 重新应用当前的过滤条件
        filteredWifiNetworks.clear();
        filteredWifiNetworks.addAll(originalWifiNetworks);
        
        notifyDataSetChanged();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvSSID;
        private final TextView tvPassword;
        private final MaterialButton btnCopy;
        private final View cardView;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvSSID = itemView.findViewById(R.id.tv_ssid);
            tvPassword = itemView.findViewById(R.id.tv_password);
            btnCopy = itemView.findViewById(R.id.btn_copy);
            cardView = itemView.findViewById(R.id.card_wifi_network);
        }

        public void bind(WifiUtils.WifiNetworkInfo networkInfo, OnWifiNetworkClickListener listener) {
            // 设置SSID（网络名称）
            tvSSID.setText(networkInfo.getCleanSSID());
            
            // 设置密码显示
            if (networkInfo.password != null && !networkInfo.password.isEmpty()) {
                tvPassword.setText(networkInfo.password);
                btnCopy.setEnabled(true);
            } else {
                tvPassword.setText("开放网络");
                btnCopy.setEnabled(false);
            }
            
            // 设置整个卡片的点击事件 - 主要用于触发水波纹效果
            cardView.setOnClickListener(v -> {
                // 不做任何事情,主要是为了触发水波纹效果
            });
            
            // 设置复制按钮点击事件
            btnCopy.setOnClickListener(v -> {
                if (listener != null && networkInfo.password != null && !networkInfo.password.isEmpty()) {
                    listener.onWifiNetworkClick(networkInfo);
                }
            });
        }
    }
}
