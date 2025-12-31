package dev.xw.androidtoolkit.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import dev.xw.androidtoolkit.R;
import dev.xw.androidtoolkit.model.VersionChangelog;
import dev.xw.androidtoolkit.util.MarkdownExtractor;

import java.util.List;

/**
 * 版本更新日志适配器
 */
public class VersionChangelogAdapter extends RecyclerView.Adapter<VersionChangelogAdapter.ViewHolder> {
    
    private List<VersionChangelog> versionList;

    public VersionChangelogAdapter(List<VersionChangelog> versionList) {
        this.versionList = versionList;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_version_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        VersionChangelog version = versionList.get(position);
        holder.bind(version);
    }

    @Override
    public int getItemCount() {
        return versionList.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private TextView tvVersion;
        private TextView tvContent;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvVersion = itemView.findViewById(R.id.tv_version);
            tvContent = itemView.findViewById(R.id.tv_content);
        }

        public void bind(VersionChangelog version) {
            // 设置版本号（格式：vX.X.X）
            String versionText = version.getVersion();
            if (versionText != null && !versionText.isEmpty()) {
                // 确保以v开头
                if (!versionText.startsWith("v") && !versionText.startsWith("V")) {
                    versionText = "v" + versionText;
                }
                tvVersion.setText(versionText);
            }
            
            // 格式化内容后再设置（将 Markdown 的 "- " 转换为 "• "）
            String formattedContent = MarkdownExtractor.formatMarkdownForDisplay(version.getContent());
            tvContent.setText(formattedContent);
        }
    }
}

