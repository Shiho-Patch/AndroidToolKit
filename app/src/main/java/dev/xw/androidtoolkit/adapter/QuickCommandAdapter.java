package dev.xw.androidtoolkit.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import dev.xw.androidtoolkit.R;
import dev.xw.androidtoolkit.util.QuickCommandUtils;
import java.util.List;

public class QuickCommandAdapter extends RecyclerView.Adapter<QuickCommandAdapter.QuickCommandViewHolder> {
    
    private List<QuickCommandUtils.QuickCommand> commandList;
    private OnQuickCommandClickListener clickListener;

    public interface OnQuickCommandClickListener {
        void onQuickCommandClick(QuickCommandUtils.QuickCommand command);
    }

    public QuickCommandAdapter(List<QuickCommandUtils.QuickCommand> commandList) {
        this.commandList = commandList;
    }

    public void setOnQuickCommandClickListener(OnQuickCommandClickListener listener) {
        this.clickListener = listener;
    }

    @NonNull
    @Override
    public QuickCommandViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_quick_command, parent, false);
        return new QuickCommandViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull QuickCommandViewHolder holder, int position) {
        QuickCommandUtils.QuickCommand command = commandList.get(position);
        holder.bind(command);
    }

    @Override
    public int getItemCount() {
        return commandList != null ? commandList.size() : 0;
    }

    class QuickCommandViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivIcon;
        private final TextView tvTitle;
        private final TextView tvCommand;

        public QuickCommandViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.iv_icon);
            tvTitle = itemView.findViewById(R.id.tv_title);
            tvCommand = itemView.findViewById(R.id.tv_command);

            itemView.setOnClickListener(v -> {
                if (clickListener != null && getAdapterPosition() != RecyclerView.NO_POSITION) {
                    clickListener.onQuickCommandClick(commandList.get(getAdapterPosition()));
                }
            });
        }

        public void bind(QuickCommandUtils.QuickCommand command) {
            tvTitle.setText(command.title);
            tvCommand.setText(command.command);
            
            // 根据命令类型设置不同的图标
            int iconRes = getIconForCommand(command.command);
            ivIcon.setImageResource(iconRes);
        }

        private int getIconForCommand(String command) {
            // 根据命令内容选择合适的图标
            if (command.contains("gaming") || command.contains("帧率")) {
                return R.drawable.ic_gaming; // 游戏图标
            } else if (command.contains("getprop") || command.contains("uname") || command.contains("概览")) {
                return R.drawable.ic_overview; // 系统概览图标
            } else if (command.contains("hardware") || command.contains("硬件")) {
                return R.drawable.ic_hardware; // 硬件图标
            } else {
                return R.drawable.ic_terminal; // 默认终端图标
            }
        }
    }
}