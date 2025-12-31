package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;

import dev.xw.androidtoolkit.R;
import dev.xw.androidtoolkit.util.MonetColorUtils;
import dev.xw.androidtoolkit.util.ThemeManager;

public class ColorAdapter extends RecyclerView.Adapter<ColorAdapter.ColorViewHolder> {
    
    private final int[] colors;
    private int selectedPosition = 0;
    private final OnColorSelectedListener listener;
    private final String[] colorNames = {"枫叶", "青瓷", "紫霞", "经典"};
    
    public interface OnColorSelectedListener {
        void onColorSelected(@ColorInt int color, int position);
    }
    
    public ColorAdapter(Context context, OnColorSelectedListener listener) {
        // 从ThemeManager获取预定义颜色
        this.colors = ThemeManager.getInstance(context).getAllThemeColors();
        this.listener = listener;
    }
    
    public ColorAdapter(Context context, int[] customColors, OnColorSelectedListener listener) {
        // 使用自定义颜色数组
        this.colors = customColors.clone();
        this.listener = listener;
    }
    
    @NonNull
    @Override
    public ColorViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_color_option, parent, false);
        return new ColorViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull ColorViewHolder holder, int position) {
        int color = colors[position];
        
        // 检查当前是否为深色模式
        boolean isDarkMode = (holder.itemView.getContext().getResources().getConfiguration().uiMode & 
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) == 
                android.content.res.Configuration.UI_MODE_NIGHT_YES;
        
        // 如果是深色模式，调整显示颜色
        int displayColor = isDarkMode ? 
                MonetColorUtils.getDarkModeColor(color) : 
                color;
        
        // 设置颜色圆圈的背景色
        holder.colorCircle.setBackgroundTintList(ColorStateList.valueOf(displayColor));
        
        // 设置颜色名称和十六进制值
        if (position < colorNames.length) {
            holder.colorName.setText(colorNames[position]);
        } else {
            holder.colorName.setText("主题色 " + (position + 1));
        }
        holder.colorHex.setText(MonetColorUtils.colorToHex(color));
        
        // 设置单选按钮状态
        holder.radioButton.setChecked(position == selectedPosition);
        
        // 更新卡片选中状态
        updateCardSelection(holder.cardView, position == selectedPosition);
        
        // 设置卡片点击事件
        holder.cardView.setOnClickListener(v -> {
            selectColor(position, holder);
        });
        
        // 设置单选按钮点击事件
        holder.radioButton.setOnClickListener(v -> {
            selectColor(position, holder);
        });
    }
    
    /**
     * 选择颜色
     */
    private void selectColor(int position, ColorViewHolder holder) {
        int oldPosition = selectedPosition;
        selectedPosition = holder.getAdapterPosition();
        
        // 更新之前选中的项和新选中的项
        notifyItemChanged(oldPosition);
        notifyItemChanged(selectedPosition);
        
        // 通知监听器
        if (listener != null) {
            listener.onColorSelected(colors[selectedPosition], selectedPosition);
        }
    }
    
    /**
     * 更新卡片选中状态
     */
    private void updateCardSelection(MaterialCardView card, boolean isSelected) {
        if (isSelected) {
            // 选中状态：显示主色描边
            android.util.TypedValue typedValue = new android.util.TypedValue();
            card.getContext().getTheme().resolveAttribute(
                    com.google.android.material.R.attr.colorPrimary, 
                    typedValue, 
                    true);
            card.setStrokeColor(typedValue.data);
            card.setStrokeWidth((int) (2 * card.getContext().getResources().getDisplayMetrics().density));
        } else {
            // 未选中状态：透明描边
            card.setStrokeColor(android.graphics.Color.TRANSPARENT);
            card.setStrokeWidth((int) (2 * card.getContext().getResources().getDisplayMetrics().density));
        }
    }
    
    @Override
    public int getItemCount() {
        return colors.length;
    }
    
    public void setSelectedColor(@ColorInt int color) {
        for (int i = 0; i < colors.length; i++) {
            if (colors[i] == color) {
                selectedPosition = i;
                notifyDataSetChanged();
                return;
            }
        }
    }
    
    public int getSelectedColor() {
        return colors[selectedPosition];
    }
    
    static class ColorViewHolder extends RecyclerView.ViewHolder {
        MaterialCardView cardView;
        View colorCircle;
        TextView colorName;
        TextView colorHex;
        MaterialRadioButton radioButton;
        
        public ColorViewHolder(@NonNull View itemView) {
            super(itemView);
            cardView = (MaterialCardView) itemView;
            colorCircle = itemView.findViewById(R.id.color_circle);
            colorName = itemView.findViewById(R.id.color_name);
            colorHex = itemView.findViewById(R.id.color_hex);
            radioButton = itemView.findViewById(R.id.radio_color);
        }
    }
}