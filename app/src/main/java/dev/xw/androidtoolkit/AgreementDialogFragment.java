package dev.xw.androidtoolkit;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import com.google.android.material.button.MaterialButton;
import dev.xw.androidtoolkit.util.AgreementManager;
import dev.xw.androidtoolkit.util.BlurUtils;

/**
 * 用户协议与隐私政策对话框
 */
public class AgreementDialogFragment extends DialogFragment {
    
    private AgreementListener listener;
    private boolean isUserAgreement = true; // 默认显示用户协议
    
    public interface AgreementListener {
        void onAgree();
        void onDisagree();
    }
    
    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        try {
            listener = (AgreementListener) context;
        } catch (ClassCastException e) {
            throw new ClassCastException(context.toString() + " must implement AgreementListener");
        }
    }
    
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 使用0表示继承当前Activity的主题，这样可以动态获取当前选择的主题颜色
        setStyle(DialogFragment.STYLE_NO_TITLE, 0);
        setCancelable(false); // 防止用户通过返回键或点击外部区域关闭对话框
    }
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.dialog_privacy_policy_popup, container, false);
        
        TextView tvContent = view.findViewById(R.id.tv_agreement_content);
        TextView tvUserAgreement = view.findViewById(R.id.tv_user_agreement);
        TextView tvPrivacyPolicy = view.findViewById(R.id.tv_privacy_policy);
        MaterialButton btnAgree = view.findViewById(R.id.btn_agree);
        MaterialButton btnDisagree = view.findViewById(R.id.btn_disagree);
        ScrollView scrollView = view.findViewById(R.id.scroll_view);
        
        // 默认显示用户协议
        tvContent.setText(AgreementManager.getUserAgreement(requireContext()));
        // 设置初始颜色状态
        int primaryColor = com.google.android.material.color.MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorPrimary, 0);
        int onSurfaceVariantColor = com.google.android.material.color.MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorOnSurfaceVariant, 0);
        tvUserAgreement.setTextColor(primaryColor);
        tvPrivacyPolicy.setTextColor(onSurfaceVariantColor);
        
        // 用户协议点击事件
        tvUserAgreement.setOnClickListener(v -> {
            isUserAgreement = true;
            tvContent.setText(AgreementManager.getUserAgreement(requireContext()));
            tvUserAgreement.setTextColor(primaryColor);
            tvPrivacyPolicy.setTextColor(onSurfaceVariantColor);
            // 滚动到顶部
            scrollView.post(() -> scrollView.fullScroll(ScrollView.FOCUS_UP));
        });
        
        // 隐私政策点击事件
        tvPrivacyPolicy.setOnClickListener(v -> {
            isUserAgreement = false;
            tvContent.setText(AgreementManager.getPrivacyPolicy(requireContext()));
            tvUserAgreement.setTextColor(onSurfaceVariantColor);
            tvPrivacyPolicy.setTextColor(primaryColor);
            // 滚动到顶部
            scrollView.post(() -> scrollView.fullScroll(ScrollView.FOCUS_UP));
        });
        
        // 同意按钮点击事件
        btnAgree.setOnClickListener(v -> {
            if (listener != null) {
                listener.onAgree();
            }
            dismiss();
        });
        
        // 不同意按钮点击事件
        btnDisagree.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDisagree();
            }
            dismiss();
        });
        
        return view;
    }
    
    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null) {
            Window window = dialog.getWindow();
            if (window != null) {
                // 设置背景透明，以便显示圆角
                window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                
                // 设置弹窗大小
                WindowManager.LayoutParams params = window.getAttributes();
                params.width = WindowManager.LayoutParams.MATCH_PARENT;
                params.height = WindowManager.LayoutParams.MATCH_PARENT;
                window.setAttributes(params);
                
                // 设置窗口标志
                window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
                window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                
                window.setFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, 
                              WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
                window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                
                // 设置状态栏和导航栏透明
                window.setStatusBarColor(Color.TRANSPARENT);
                window.setNavigationBarColor(Color.TRANSPARENT);
                
                // 设置弹窗动画
                window.setWindowAnimations(R.style.DialogAnimation);
                
                // 应用背景模糊效果
                if (getActivity() != null) {
                    // 如果成功应用模糊效果，隐藏半透明背景层
                    boolean blurApplied = BlurUtils.applyBlurEffect(getActivity(), 20f);
                    if (blurApplied && getView() != null) {
                        View blurBackground = getView().findViewById(R.id.blur_background);
                        if (blurBackground != null) {
                            blurBackground.setVisibility(View.GONE);
                        }
                    }
                }
            }
        }
    }
    
    @Override
    public void onCancel(@NonNull DialogInterface dialog) {
        super.onCancel(dialog);
        // 如果用户通过系统方式取消对话框，视为不同意
        if (listener != null) {
            listener.onDisagree();
        }
    }
    
    @Override
    public void dismiss() {
        // 清除背景模糊效果
        if (getActivity() != null) {
            BlurUtils.clearBlurEffect(getActivity());
        }
        super.dismiss();
    }
}