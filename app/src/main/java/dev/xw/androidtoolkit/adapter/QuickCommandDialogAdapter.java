package dev.xw.androidtoolkit.adapter;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import dev.xw.androidtoolkit.R;
import dev.xw.androidtoolkit.util.QuickCommandUtils;
import java.util.ArrayList;
import java.util.List;

public class QuickCommandDialogAdapter extends RecyclerView.Adapter<QuickCommandDialogAdapter.CommandViewHolder> implements Filterable {
    
    private List<QuickCommandUtils.QuickCommand> originalCommandList;
    private List<QuickCommandUtils.QuickCommand> filteredCommandList;
    private OnCommandSelectListener selectListener;
    private CommandFilter commandFilter;

    public interface OnCommandSelectListener {
        void onCommandSelected(QuickCommandUtils.QuickCommand command);
    }

    public QuickCommandDialogAdapter(List<QuickCommandUtils.QuickCommand> commandList) {
        this.originalCommandList = new ArrayList<>(commandList);
        this.filteredCommandList = new ArrayList<>(commandList);
        this.commandFilter = new CommandFilter();
    }

    public void setOnCommandSelectListener(OnCommandSelectListener listener) {
        this.selectListener = listener;
    }

    @NonNull
    @Override
    public CommandViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_command_dialog, parent, false);
        return new CommandViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CommandViewHolder holder, int position) {
        QuickCommandUtils.QuickCommand command = filteredCommandList.get(position);
        holder.bind(command);
    }

    @Override
    public int getItemCount() {
        return filteredCommandList != null ? filteredCommandList.size() : 0;
    }

    @Override
    public Filter getFilter() {
        return commandFilter;
    }

    class CommandViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivIcon;
        private final TextView tvTitle;
        private final TextView tvDescription;
        private final TextView tvCommand;

        public CommandViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.iv_icon);
            tvTitle = itemView.findViewById(R.id.tv_title);
            tvDescription = itemView.findViewById(R.id.tv_description);
            tvCommand = itemView.findViewById(R.id.tv_command);

            itemView.setOnClickListener(v -> {
                if (selectListener != null && getAdapterPosition() != RecyclerView.NO_POSITION) {
                    selectListener.onCommandSelected(filteredCommandList.get(getAdapterPosition()));
                }
            });
        }

        public void bind(QuickCommandUtils.QuickCommand command) {
            tvTitle.setText(command.title);
            tvDescription.setText(command.description);
            tvCommand.setText(command.command);
            
            // 根据命令类型设置不同的图标
            int iconRes = getIconForCommand(command.title);
            ivIcon.setImageResource(iconRes);
        }

        private int getIconForCommand(String title) {
            // 根据指令标题匹配图标
            switch (title) {
                case "帧率提升":
                    return R.drawable.ic_gaming;
                case "系统概览":
                    return R.drawable.ic_overview;
                case "硬件详情":
                    return R.drawable.ic_hardware;
                // 默认图标
                default:
                    return R.drawable.ic_terminal;
            }
        }
    }

    /**
     * 过滤器类，用于搜索功能
     */
    private class CommandFilter extends Filter {
        @Override
        protected FilterResults performFiltering(CharSequence constraint) {
            List<QuickCommandUtils.QuickCommand> filteredList = new ArrayList<>();
            
            if (TextUtils.isEmpty(constraint)) {
                filteredList.addAll(originalCommandList);
            } else {
                String filterPattern = constraint.toString().toLowerCase().trim();
                
                for (QuickCommandUtils.QuickCommand command : originalCommandList) {
                    // 搜索标题、命令和描述
                    if (command.title.toLowerCase().contains(filterPattern) ||
                        command.command.toLowerCase().contains(filterPattern) ||
                        command.description.toLowerCase().contains(filterPattern)) {
                        filteredList.add(command);
                    }
                }
            }
            
            FilterResults results = new FilterResults();
            results.values = filteredList;
            results.count = filteredList.size();
            return results;
        }

        @Override
        @SuppressWarnings("unchecked")
        protected void publishResults(CharSequence constraint, FilterResults results) {
            filteredCommandList.clear();
            if (results.values != null) {
                filteredCommandList.addAll((List<QuickCommandUtils.QuickCommand>) results.values);
            }
            notifyDataSetChanged();
        }
    }
}