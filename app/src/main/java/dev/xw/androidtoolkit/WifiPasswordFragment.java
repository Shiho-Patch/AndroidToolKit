package dev.xw.androidtoolkit;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Environment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.navigation.Navigation;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import dev.xw.androidtoolkit.util.WifiUtils;
import dev.xw.androidtoolkit.adapter.WifiPasswordAdapter;
import android.util.Log;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * WiFi密码查看Fragment
 */
public class WifiPasswordFragment extends Fragment implements WifiUtils.WifiPasswordCallback {
    private static final String TAG = "WifiPasswordFragment";
    
    private RecyclerView recyclerView;
    private WifiPasswordAdapter adapter;
    private FloatingActionButton btnExport;
    private View layoutEmpty;
    private TextView tvEmptyMessage;
    private TextInputLayout textInputSearch;
    private TextInputEditText editTextSearch;
    
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<WifiUtils.WifiNetworkInfo> wifiNetworks = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_wifi_password, container, false);
        
        // 隐藏底部导航栏
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).hideBottomNavigation();
        }
        
        // 设置返回按钮
        com.google.android.material.appbar.MaterialToolbar toolbar = 
            view.findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showBottomNavigation();
            }
            Navigation.findNavController(v).navigateUp();
        });
        
        initViews(view);
        setupRecyclerView();
        checkServiceStatus();
        
        return view;
    }

    private void initViews(View view) {
        recyclerView = view.findViewById(R.id.recycler_view_wifi_networks);
        btnExport = view.findViewById(R.id.btn_export);
        layoutEmpty = view.findViewById(R.id.layout_empty);
        tvEmptyMessage = view.findViewById(R.id.tv_empty_message);
        textInputSearch = view.findViewById(R.id.text_input_search);
        editTextSearch = view.findViewById(R.id.edit_text_search);
        
        btnExport.setOnClickListener(v -> exportWifiPasswords());
        setupSearchFunction();
    }
    
    /**
     * 设置搜索功能
     */
    private void setupSearchFunction() {
        editTextSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // 不需要处理
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // 执行搜索过滤
                if (adapter != null) {
                    adapter.filter(s.toString());
                    updateSearchResultStatus(s.toString());
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
                // 不需要处理
            }
        });
    }
    
    /**
     * 更新搜索结果状态显示
     */
    private void updateSearchResultStatus(String searchQuery) {
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            // 搜索时检查过滤结果数量
            int filteredCount = adapter.getItemCount();
            
            // 如果搜索结果为空，显示无结果提示
            if (filteredCount == 0) {
                showEmpty("未找到匹配的WiFi网络");
            } else {
                showContent();
            }
        } else {
            // 搜索框为空，恢复显示全部数据
            if (wifiNetworks.isEmpty()) {
                showEmpty("未找到已保存的WiFi网络");
            } else {
                showContent();
            }
        }
    }

    private void setupRecyclerView() {
        adapter = new WifiPasswordAdapter(wifiNetworks, this::onWifiNetworkClick);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(adapter);
    }

    private void checkServiceStatus() {
        if (!WifiUtils.canGetWifiPasswords()) {
            String status = WifiUtils.getWifiServiceStatus(requireContext());
            showError("服务不可用: " + status);
            return;
        }
        
        // 自动加载WiFi密码
        loadWifiPasswords();
    }

    private void loadWifiPasswords() {
        if (!WifiUtils.canGetWifiPasswords()) {
            String status = WifiUtils.getWifiServiceStatus(requireContext());
            showError("服务不可用: " + status);
            return;
        }
        
        showLoading();
        
        // 在子线程执行获取操作
        new Thread(() -> {
            try {
                WifiUtils.getWifiPasswords(requireContext(), this);
            } catch (Exception e) {
                Log.e(TAG, "获取WiFi密码异常", e);
                mainHandler.post(() -> onError("获取WiFi密码异常: " + e.getMessage()));
            }
        }).start();
    }

    @Override
    public void onSuccess(List<WifiUtils.WifiNetworkInfo> networks) {
        mainHandler.post(() -> {
            hideLoading();
            
            wifiNetworks.clear();
            wifiNetworks.addAll(networks);
            
            // 使用适配器的新方法更新数据
            if (adapter != null) {
                adapter.updateData(networks);
            }
            
            if (networks.isEmpty()) {
                showEmpty("未找到已保存的WiFi网络");
            } else {
                showContent();
                // 显示搜索框
                textInputSearch.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onError(String error) {
        mainHandler.post(() -> {
            hideLoading();
            // 隐藏搜索框
            textInputSearch.setVisibility(View.GONE);
            showError(error);
            Log.e(TAG, "WiFi密码获取失败: " + error);
        });
    }

    private void onWifiNetworkClick(WifiUtils.WifiNetworkInfo networkInfo) {
        // 直接复制密码到剪贴板
        if (networkInfo.password != null && !networkInfo.password.isEmpty()) {
            copyToClipboard(networkInfo.password);
            Toast.makeText(getContext(), 
                String.format("已复制 %s 的密码到剪贴板", networkInfo.getCleanSSID()), 
                Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(getContext(), "该网络为开放网络", Toast.LENGTH_SHORT).show();
        }
    }


    private void copyToClipboard(String text) {
        ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("WiFi密码", text);
        clipboard.setPrimaryClip(clip);
    }

    /**
     * 导出WiFi密码到本地文件
     */
    private void exportWifiPasswords() {
        if (wifiNetworks.isEmpty()) {
            Toast.makeText(getContext(), "暂无WiFi密码可导出", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            // 创建文件名（包含时间戳）
            SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
            String timestamp = dateFormat.format(new Date());
            String fileName = "WiFi密码_" + timestamp + ".txt";

            // 在Downloads目录创建文件
            File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File exportFile = new File(downloadsDir, fileName);

            // 生成导出内容
            StringBuilder content = new StringBuilder();
            content.append("WiFi密码导出文件\n");
            content.append("导出时间: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date())).append("\n");
            content.append("网络总数: ").append(wifiNetworks.size()).append("\n");
            content.append("=====================================\n\n");

            for (int i = 0; i < wifiNetworks.size(); i++) {
                WifiUtils.WifiNetworkInfo network = wifiNetworks.get(i);
                content.append("网络 ").append(i + 1).append(":\n");
                content.append("名称: ").append(network.getCleanSSID()).append("\n");
                content.append("密码: ").append(network.password != null ? network.password : "开放网络").append("\n");
                content.append("网络ID: ").append(network.networkId).append("\n");
                content.append("-------------------------------------\n\n");
            }

            // 写入文件
            try (FileWriter writer = new FileWriter(exportFile)) {
                writer.write(content.toString());
            }

            // 显示成功消息
            Toast.makeText(getContext(), 
                String.format("已导出到: %s", exportFile.getAbsolutePath()), 
                Toast.LENGTH_LONG).show();

        } catch (IOException e) {
            Log.e(TAG, "导出WiFi密码失败", e);
            Toast.makeText(getContext(), "导出失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "导出WiFi密码异常", e);
            Toast.makeText(getContext(), "导出异常: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }


    private void showLoading() {
        recyclerView.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        btnExport.setEnabled(false);
    }

    private void hideLoading() {
        btnExport.setEnabled(true);
    }

    private void showContent() {
        recyclerView.setVisibility(View.VISIBLE);
        layoutEmpty.setVisibility(View.GONE);
    }

    private void showEmpty(String message) {
        recyclerView.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.VISIBLE);
        tvEmptyMessage.setText(message);
    }

    private void showError(String error) {
        recyclerView.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.VISIBLE);
        tvEmptyMessage.setText(error);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // 恢复底部导航栏显示
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).showBottomNavigation();
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        // 清理资源
        mainHandler.removeCallbacksAndMessages(null);
    }
}
