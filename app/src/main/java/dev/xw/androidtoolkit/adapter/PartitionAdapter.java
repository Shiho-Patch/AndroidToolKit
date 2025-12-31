package dev.xw.androidtoolkit.adapter;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import dev.xw.androidtoolkit.R;
import dev.xw.androidtoolkit.model.PartitionInfo;
import dev.xw.androidtoolkit.util.ShizukuShellUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 分区信息适配器
 */
public class PartitionAdapter extends RecyclerView.Adapter<PartitionAdapter.PartitionViewHolder> {
    
    private List<PartitionInfo> partitions;
    private List<PartitionInfo> filteredPartitions;
    private Context context;
    private ExecutorService executor;

    public PartitionAdapter(Context context, List<PartitionInfo> partitions) {
        this.context = context;
        this.partitions = partitions;
        this.filteredPartitions = new ArrayList<>(partitions);
        this.executor = Executors.newSingleThreadExecutor();
    }

    @NonNull
    @Override
    public PartitionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_partition_info, parent, false);
        return new PartitionViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PartitionViewHolder holder, int position) {
        PartitionInfo partition = filteredPartitions.get(position);
        holder.bind(partition);
    }

    @Override
    public int getItemCount() {
        return filteredPartitions.size();
    }

    public void updatePartitions(List<PartitionInfo> newPartitions) {
        this.partitions = newPartitions;
        this.filteredPartitions = new ArrayList<>(newPartitions);
        notifyDataSetChanged();
    }

    /**
     * 过滤分区列表
     * @param query 搜索关键词
     */
    public void filter(String query) {
        filteredPartitions.clear();
        
        if (query.isEmpty()) {
            filteredPartitions.addAll(partitions);
        } else {
            String lowerCaseQuery = query.toLowerCase().trim();
            for (PartitionInfo partition : partitions) {
                // 搜索分区名称或路径
                if (partition.getName().toLowerCase().contains(lowerCaseQuery) ||
                    partition.getPath().toLowerCase().contains(lowerCaseQuery)) {
                    filteredPartitions.add(partition);
                }
            }
        }
        
        notifyDataSetChanged();
    }

    /**
     * 获取当前过滤后的分区数量
     */
    public int getFilteredCount() {
        return filteredPartitions.size();
    }

    /**
     * 获取总分区数量
     */
    public int getTotalCount() {
        return partitions.size();
    }

    class PartitionViewHolder extends RecyclerView.ViewHolder {
        private TextView tvPartitionName;
        private TextView tvPartitionPath;
        private MaterialButton btnCopyInfo;

        public PartitionViewHolder(@NonNull View itemView) {
            super(itemView);
            tvPartitionName = itemView.findViewById(R.id.tv_partition_name);
            tvPartitionPath = itemView.findViewById(R.id.tv_partition_path);
            btnCopyInfo = itemView.findViewById(R.id.btn_copy_info);
        }

        public void bind(PartitionInfo partition) {
            tvPartitionName.setText(partition.getName());
            tvPartitionPath.setText(partition.getPath());
            
            // 设置提取按钮点击事件
            btnCopyInfo.setOnClickListener(v -> {
                showExtractDialog(partition);
            });
        }
        
        private void showExtractDialog(PartitionInfo partition) {
            // 检查root权限
            if (!ShizukuShellUtils.isRootAvailable(context)) {
                new MaterialAlertDialogBuilder(context)
                        .setTitle("需要Root权限")
                        .setMessage("分区提取功能需要root权限。\n\n请确保：\n1. 设备已获取root权限\n2. Shizuku应用已授权\n\n或者您可以手动使用dd命令提取分区。")
                        .setPositiveButton("复制dd命令", (dialog, which) -> {
                            String command = "dd if=" + partition.getPath() + " of=/sdcard/" + partition.getName() + ".img bs=4096";
                            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                            ClipData clip = ClipData.newPlainText("分区提取命令", command);
                            clipboard.setPrimaryClip(clip);
                            Toast.makeText(context, "已复制dd命令到剪贴板", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("取消", null)
                        .show();
                return;
            }
            
            // 显示提取确认对话框
            String outputPath = "/sdcard/" + partition.getName() + ".img";
            new MaterialAlertDialogBuilder(context)
                    .setTitle("提取分区")
                    .setMessage("将要提取以下分区：\n\n" +
                            "分区名称：" + partition.getName() + "\n" +
                            "分区路径：" + partition.getPath() + "\n" +
                            "输出文件：" + outputPath + "\n\n" +
                            "警告：分区提取可能需要较长时间，请耐心等待。")
                    .setPositiveButton("开始提取", (dialog, which) -> {
                        extractPartition(partition, outputPath);
                    })
                    .setNegativeButton("取消", null)
                    .show();
        }
        
        private void extractPartition(PartitionInfo partition, String outputPath) {
            // 显示进度对话框
            MaterialAlertDialogBuilder progressBuilder = new MaterialAlertDialogBuilder(context)
                    .setTitle("正在提取分区")
                    .setMessage("正在初始化...")
                    .setCancelable(false);
            
            AlertDialog progressDialog = progressBuilder.create();
            progressDialog.show();
            
            // 在后台线程执行提取
            executor.execute(() -> {
                try {
                    ShizukuShellUtils.CommandResult result = ShizukuShellUtils.extractPartitionWithDD(
                            context, 
                            partition.getPath(), 
                            outputPath,
                            message -> {
                                // 更新进度
                                if (context instanceof android.app.Activity) {
                                    ((android.app.Activity) context).runOnUiThread(() -> {
                                        progressDialog.setMessage(message);
                                    });
                                }
                            }
                    );
                    
                    // 切换到UI线程显示结果
                    if (context instanceof android.app.Activity) {
                        ((android.app.Activity) context).runOnUiThread(() -> {
                            progressDialog.dismiss();
                            
                            if (result.isSuccess()) {
                                new MaterialAlertDialogBuilder(context)
                                        .setTitle("提取成功")
                                        .setMessage("分区已成功提取到：\n" + outputPath + "\n\n" +
                                                "输出信息：\n" + result.getOutput())
                                        .setPositiveButton("确定", null)
                                        .show();
                            } else {
                                new MaterialAlertDialogBuilder(context)
                                        .setTitle("提取失败")
                                        .setMessage("错误信息：\n" + result.getOutput())
                                        .setPositiveButton("关闭", null)
                                        .show();
                            }
                        });
                    }
                    
                } catch (Exception e) {
                    if (context instanceof android.app.Activity) {
                        ((android.app.Activity) context).runOnUiThread(() -> {
                            progressDialog.dismiss();
                            Toast.makeText(context, "提取失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                        });
                    }
                }
            });
        }
    }
}