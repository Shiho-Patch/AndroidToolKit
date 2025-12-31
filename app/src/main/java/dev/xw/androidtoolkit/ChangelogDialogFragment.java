package dev.xw.androidtoolkit;

import android.app.Dialog;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import dev.xw.androidtoolkit.adapter.VersionChangelogAdapter;
import dev.xw.androidtoolkit.model.VersionChangelog;
import dev.xw.androidtoolkit.util.MarkdownExtractor;

import java.util.List;

/**
 * 更新日志对话框Fragment
 * 显示从README.md读取的更新日志内容
 */
public class ChangelogDialogFragment extends DialogFragment {
    private static final String TAG = "ChangelogDialogFragment";

    /**
     * 创建更新日志对话框实例
     * @return ChangelogDialogFragment实例
     */
    public static ChangelogDialogFragment newInstance() {
        return new ChangelogDialogFragment();
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_changelog, null);
        
        // 获取UI组件
        TextView tvLoading = dialogView.findViewById(R.id.tv_loading);
        RecyclerView rvChangelog = dialogView.findViewById(R.id.rv_changelog);
        com.google.android.material.button.MaterialButton btnGotIt = dialogView.findViewById(R.id.btn_got_it);
        
        // 设置RecyclerView
        rvChangelog.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvChangelog.setHasFixedSize(false);
        rvChangelog.setNestedScrollingEnabled(true);
        
        // 异步加载更新日志内容
        loadChangelogAsync(tvLoading, rvChangelog);
        
        // 使用MaterialAlertDialogBuilder创建对话框
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
                .setView(dialogView)
                .setCancelable(false);  // 禁止点击空白关闭
        
        Dialog dialog = builder.create();
        
        // 设置"知道了"按钮点击事件
        btnGotIt.setOnClickListener(v -> {
            dialog.dismiss();
        });
        
        return dialog;
    }
    
    
    /**
     * 异步加载更新日志内容
     * @param tvLoading 加载提示TextView
     * @param rvChangelog RecyclerView
     */
    private void loadChangelogAsync(TextView tvLoading, RecyclerView rvChangelog) {
        // 纯网络异步获取
        MarkdownExtractor.getChangelogFromNetworkAsync()
            .thenAccept(networkChangelog -> {
                if (getActivity() != null && !isDetached()) {
                    getActivity().runOnUiThread(() -> {
                        if (!networkChangelog.contains("无法从远程仓库获取")) {
                            Log.d(TAG, "成功获取更新日志，开始解析为版本卡片");
                            
                            // 解析为版本列表
                            List<VersionChangelog> versions = MarkdownExtractor.parseChangelogToVersions(networkChangelog);
                            
                            if (versions != null && !versions.isEmpty()) {
                                Log.d(TAG, "成功解析 " + versions.size() + " 个版本");
                                
                                // 显示RecyclerView
                                tvLoading.setVisibility(View.GONE);
                                rvChangelog.setVisibility(View.VISIBLE);
                                
                                // 设置适配器
                                VersionChangelogAdapter adapter = new VersionChangelogAdapter(versions);
                                rvChangelog.setAdapter(adapter);
                            } else {
                                Log.w(TAG, "解析失败，版本列表为空");
                                showErrorMessage(tvLoading, "解析更新日志失败");
                            }
                        } else {
                            Log.w(TAG, "网络获取更新日志失败");
                            showErrorMessage(tvLoading, "无法从远程仓库获取最新更新日志");
                        }
                    });
                }
            })
            .exceptionally(throwable -> {
                Log.e(TAG, "网络获取更新日志异常", throwable);
                if (getActivity() != null && !isDetached()) {
                    getActivity().runOnUiThread(() -> {
                        showErrorMessage(tvLoading, "加载更新日志时发生错误");
                    });
                }
                return null;
            });
    }
    
    /**
     * 显示错误消息
     */
    private void showErrorMessage(TextView tvLoading, String message) {
        tvLoading.setText(message);
        tvLoading.setVisibility(View.VISIBLE);
    }
}