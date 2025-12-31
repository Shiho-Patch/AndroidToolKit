package dev.xw.androidtoolkit;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * 通知弹窗
 * 用于显示应用启动时从远程获取的通知信息
 */
public class NoticeDialogFragment extends DialogFragment {
    private static final String TAG = "NoticeDialogFragment";
    private static final String ARG_NOTICE_CONTENT = "notice_content";

    private String noticeContent;

    /**
     * 创建通知弹窗实例
     * @param noticeContent 通知内容
     * @return NoticeDialogFragment实例
     */
    public static NoticeDialogFragment newInstance(String noticeContent) {
        NoticeDialogFragment fragment = new NoticeDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_NOTICE_CONTENT, noticeContent);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            noticeContent = args.getString(ARG_NOTICE_CONTENT);
        }
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_notice, null);

        initViews(view);

        Dialog dialog = new MaterialAlertDialogBuilder(requireContext())
            .setView(view)
            .setPositiveButton("我知道了", null)
            .create();
            
        // 允许点击空白处关闭
        dialog.setCanceledOnTouchOutside(false);
        // 允许按返回键关闭
        dialog.setCancelable(false);
        
        return dialog;
    }

    /**
     * 初始化视图
     */
    private void initViews(View view) {
        TextView tvNoticeContent = view.findViewById(R.id.tv_notice_content);
        
        if (noticeContent != null && !noticeContent.trim().isEmpty()) {
            tvNoticeContent.setText(noticeContent);
        } else {
            tvNoticeContent.setText("暂无通知信息");
        }
    }
}
