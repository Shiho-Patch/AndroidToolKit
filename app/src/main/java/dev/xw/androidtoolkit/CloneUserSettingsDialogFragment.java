package dev.xw.androidtoolkit;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import android.widget.Button;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import dev.xw.androidtoolkit.util.AppCloneUtils;
import dev.xw.androidtoolkit.util.ToastUtils;

/**
 * 双开用户设置对话框
 * 用于设置双开应用的用户ID
 */
public class CloneUserSettingsDialogFragment extends DialogFragment {
    private static final String TAG = "CloneUserSettingsDialog";
    private static final String PREFS_NAME = "clone_user_prefs";
    private static final String KEY_CLONE_USER_ID = "clone_user_id";
    private static final int DEFAULT_USER_ID = 999;
    
    private TextInputEditText etUserId;
    private TextInputLayout tilUserId;
    
    public static CloneUserSettingsDialogFragment newInstance() {
        return new CloneUserSettingsDialogFragment();
    }
    
    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        // 创建MD3风格的Dialog，与电量伪装弹窗样式一致
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_clone_user_settings, null);
        
        initViews(view);
        loadCurrentUserId();
        
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
            .setView(view)
            .setNegativeButton("取消", null)
            .setPositiveButton("确定", null); // 先设置为null，在onShow中处理
        
        Dialog dialog = builder.create();
        
        // 在对话框显示后，设置确定按钮的点击监听器，以便可以控制是否关闭对话框
        dialog.setOnShowListener(d -> {
            Button positiveButton = ((androidx.appcompat.app.AlertDialog) dialog).getButton(DialogInterface.BUTTON_POSITIVE);
            positiveButton.setOnClickListener(v -> {
                String userIdStr = etUserId.getText() != null ? etUserId.getText().toString().trim() : "";
                
                if (TextUtils.isEmpty(userIdStr)) {
                    ToastUtils.showError(requireContext(), "请输入用户ID");
                    tilUserId.setError("用户ID不能为空");
                    return;
                }
                
                try {
                    int userId = Integer.parseInt(userIdStr);
                    
                    // 验证用户ID范围（通常Android用户ID范围是0-999999）
                    if (userId < 0 || userId > 999999) {
                        ToastUtils.showError(requireContext(), "用户ID必须在0-999999之间");
                        tilUserId.setError("用户ID必须在0-999999之间");
                        return;
                    }
                    
                    // 保存设置
                    saveUserId(userId);
                    
                    // 清除缓存，使新设置立即生效
                    AppCloneUtils.clearClonedPackagesCache();
                    
                    ToastUtils.showSuccess(requireContext(), "设置成功，当前双开用户ID: " + userId);
                    dialog.dismiss(); // 验证通过后才关闭对话框
                } catch (NumberFormatException e) {
                    ToastUtils.showError(requireContext(), "请输入有效的数字");
                    tilUserId.setError("请输入有效的数字");
                }
            });
        });
        
        return dialog;
    }
    
    private void initViews(View view) {
        tilUserId = view.findViewById(R.id.til_user_id);
        etUserId = view.findViewById(R.id.et_user_id);
    }
    
    private void loadCurrentUserId() {
        int currentUserId = getUserId(requireContext());
        etUserId.setText(String.valueOf(currentUserId));
    }
    
    private void saveUserId(int userId) {
        SharedPreferences prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY_CLONE_USER_ID, userId).apply();
    }
    
    /**
     * 获取当前设置的双开用户ID
     * @param context 上下文
     * @return 用户ID，默认为999
     */
    public static int getUserId(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_CLONE_USER_ID, DEFAULT_USER_ID);
    }
}

