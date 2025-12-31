package dev.xw.androidtoolkit;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import dev.xw.androidtoolkit.util.ToastUtils;
import dev.xw.androidtoolkit.util.ShizukuStatusHelper;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import androidx.annotation.ColorInt;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.button.MaterialButton;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.content.ClipData;
import android.content.ClipboardManager;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.materialswitch.MaterialSwitch;
import dev.xw.androidtoolkit.util.MonetColorUtils;
import dev.xw.androidtoolkit.util.ThemeManager;
import dev.xw.androidtoolkit.util.AgreementManager;
import dev.xw.androidtoolkit.util.ColorAdapter;
import dev.xw.androidtoolkit.util.AutoUpdateManager;
import dev.xw.androidtoolkit.util.NetworkUtils;
import dev.xw.androidtoolkit.util.WindowInsetsUtils;

public class AppSettingFragment extends Fragment {
    private static final String GITEE_REPO_URL = "https://gitee.com/xiaowan12/v-app-info";
    
    // private TextView tvMonetStatus; // 已移除
    private TextView tvThemeMode;
    // private TextView tvThemeColorStatus; // 已移除
    private TextView tvThemeColorName;
    private MaterialSwitch switchMonet;
    private ThemeManager themeManager;
    
    // 自动更新相关
    // private TextView tvAutoUpdateStatus; // 已移除
    private MaterialSwitch switchAutoUpdate;
    private AutoUpdateManager autoUpdateManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_app_setting, container, false);
        
        // 应用优化的WindowInsets处理，减少底部边距避免过多空白
        WindowInsetsUtils.applyWindowInsets(
            view, 
            R.id.app_bar_layout, 
            R.id.scroll_view_app_setting, 
            "AppSettingFragment",
            WindowInsetsUtils.StandardInsetConfig.create()
                .setBottomNavBarHeightDp(0)        // 不需要为底部导航栏预留空间
                .setBottomExtraPaddingDp(8)        // 减少额外底部边距从24dp到8dp
        );
        
        // 初始化主题管理器
        themeManager = ThemeManager.getInstance(requireContext());
        
        // 初始化自动更新管理器
        autoUpdateManager = AutoUpdateManager.getInstance(requireContext());
        
        // 初始化视图
        // tvMonetStatus = view.findViewById(R.id.tv_monet_status); // 已移除
        tvThemeMode = view.findViewById(R.id.tv_theme_mode);
        // tvThemeColorStatus = view.findViewById(R.id.tv_theme_color_status); // 已移除
        tvThemeColorName = view.findViewById(R.id.tv_theme_color_name);
        switchMonet = view.findViewById(R.id.switch_monet);
        View layoutMonetSettings = view.findViewById(R.id.layout_monet_settings);
        View layoutThemeMode = view.findViewById(R.id.layout_theme_mode);
        View layoutCustomThemeColor = view.findViewById(R.id.layout_custom_theme_color);
        
        // 自动更新相关视图
        // tvAutoUpdateStatus = view.findViewById(R.id.tv_auto_update_status); // 已移除
        switchAutoUpdate = view.findViewById(R.id.switch_auto_update);

        // 初始化莫奈取色设置
        initMonetSettings();
        
        // 更新自定义主题色状态
        updateThemeColorStatus();
        
        // 初始化自动更新设置
        initAutoUpdateSettings();
        
        // 自定义主题色点击事件
        layoutCustomThemeColor.setOnClickListener(v -> showThemeColorPickerDialog());
        
        // 莫奈取色开关
        switchMonet.setOnCheckedChangeListener((buttonView, isChecked) -> {
            
            // 设置新值，但不传递Activity引用，避免立即重建Activity
            themeManager.setUseDynamicColors(isChecked);
            // updateMonetStatus(); // 已移除状态文字更新
            
            // 更新自定义主题色状态
            updateThemeColorStatus();
            
            // 显示提示消息
            if (isChecked) {
                showToast("已启用动态取色");
                
                // 如果设备支持Material You，立即应用动态颜色
                if (MonetColorUtils.isMonetAvailable() && getActivity() != null) {
                    DynamicColors.applyToActivityIfAvailable(getActivity());
                }
            } else {
                showToast("已禁用动态取色");
            }
            
            // 使用post延迟执行，确保UI更新后再重建Activity
            requireActivity().getWindow().getDecorView().post(() -> {
                if (getActivity() != null) {
                    // 设置主题变更标记，以便在重建后保持在当前页面
                    getActivity().getIntent().putExtra("theme_change", true);
                    getActivity().recreate();
                }
            });
        });
        
        // 主题模式点击事件
        layoutThemeMode.setOnClickListener(v -> showThemeModeDialog());
        
        // 检查更新
        View layoutCheckUpdate = view.findViewById(R.id.layout_check_update);
        layoutCheckUpdate.setOnClickListener(v -> {
            checkUpdate();
        });
        
        // 自动检查更新开关
        switchAutoUpdate.setOnCheckedChangeListener((buttonView, isChecked) -> {
            autoUpdateManager.setAutoCheckEnabled(isChecked);
            // updateAutoUpdateStatus(); // 已移除状态文字更新
        });

        // 更新日志
        View layoutChangelog = view.findViewById(R.id.layout_changelog);
        layoutChangelog.setOnClickListener(v -> {
            showChangelogDialog();
        });

        // 关于应用
        TextView tvAboutApp = view.findViewById(R.id.tv_about_app);
        tvAboutApp.setOnClickListener(v -> {
            View dialogView = inflater.inflate(R.layout.dialog_about_app, null);
            
            // 设置版本信息
            try {
                PackageInfo pInfo = requireContext().getPackageManager().getPackageInfo(requireContext().getPackageName(), 0);
                TextView tvVersion = dialogView.findViewById(R.id.tv_version);
                tvVersion.setText(String.format("版本：v%s (%d)", pInfo.versionName, pInfo.getLongVersionCode()));
            } catch (PackageManager.NameNotFoundException e) {
                e.printStackTrace();
            }
            
            // 设置快捷链接点击事件
            View btnQQGroup = dialogView.findViewById(R.id.btn_qq_group);
            View btnCoolapk = dialogView.findViewById(R.id.btn_coolapk);
            View btnGit = dialogView.findViewById(R.id.btn_git);
            
            // QQ群按钮 - 加入QQ群
            btnQQGroup.setOnClickListener(btn -> {
                try {
                    if (!joinQQGroup("cEUMYG5xYUELK6cEiWudexwtTm31dX2t")) {
                        ToastUtils.showShort(requireContext(), "未安装QQ，请先安装QQ");
                    }
                } catch (Exception e) {
                    ToastUtils.showShort(requireContext(), "未安装QQ，请先安装QQ");
                }
            });
            
            // 酷安按钮
            btnCoolapk.setOnClickListener(btn -> {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setData(Uri.parse("coolmarket://u/1190416"));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(intent);
                } catch (Exception e) {
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setData(Uri.parse("https://www.coolapk.com/u/1190416"));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                }
            });
            
            // Git仓库按钮
            btnGit.setOnClickListener(btn -> {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(GITEE_REPO_URL));
                    startActivity(intent);
                } catch (Exception e) {
                    ToastUtils.showError(requireContext(), "打开浏览器失败");
                }
            });
            
            MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
                .setView(dialogView)
                .setCancelable(false);  // 禁止点击空白关闭
            
            AlertDialog dialog = builder.create();
            
            // 设置"知道了"按钮点击事件
            MaterialButton btnGotIt = dialogView.findViewById(R.id.btn_got_it);
            btnGotIt.setOnClickListener(btn -> {
                dialog.dismiss();
            });
            
            dialog.show();
        });

        // 用户协议
        TextView tvUserAgreement = view.findViewById(R.id.tv_user_agreement);
        tvUserAgreement.setOnClickListener(v -> {
            showAgreementDialog("服务协议", AgreementManager.getUserAgreement(requireContext()));
        });
        
        // 隐私政策
        TextView tvPrivacyPolicy = view.findViewById(R.id.tv_privacy_policy);
        tvPrivacyPolicy.setOnClickListener(v -> {
            showAgreementDialog("隐私政策", AgreementManager.getPrivacyPolicy(requireContext()));
        });
        
        return view;
    }
    
    /** 
     * 发起添加群流程
     * @param key 由官网生成的key
     * @return 返回true表示呼起手Q成功，返回false表示呼起失败
     */
    private boolean joinQQGroup(String key) {
    Intent intent = new Intent();
    intent.setData(Uri.parse("mqqopensdkapi://bizAgent/qm/qr?url=http%3A%2F%2Fqm.qq.com%2Fcgi-bin%2Fqm%2Fqr%3Ffrom%3Dapp%26p%3Dandroid%26jump_from%3Dwebapi%26k%3D" + key));
    // 此Flag可根据具体产品需要自定义，如设置，则在加群界面按返回，返回手Q主界面，不设置，按返回会返回到呼起产品界面    
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    try {
        startActivity(intent);
        return true;
    } catch (Exception e) {
        // 未安装手Q或安装的版本不支持
        return false;
    }
}


    /**
     * 显示协议对话框
     * @param title 对话框标题
     * @param content 对话框内容
     */
    private void showAgreementDialog(String title, String content) {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_agreement_content, null);
        
        // 设置标题和内容
        TextView tvTitle = dialogView.findViewById(R.id.tv_dialog_title);
        TextView tvContent = dialogView.findViewById(R.id.tv_agreement_content);
        
        tvTitle.setText(title);
        tvContent.setText(content);
        
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
                .setView(dialogView)
                .setCancelable(false);  // 禁止点击空白关闭
        
        AlertDialog dialog = builder.create();
        
        // 设置"知道了"按钮点击事件
        MaterialButton btnGotIt = dialogView.findViewById(R.id.btn_got_it);
        btnGotIt.setOnClickListener(btn -> {
            dialog.dismiss();
        });
        
        dialog.show();
    }
    
    /**
     * 打开Shizuku官方网站
     */
    private void openShizukuWebsite() {
        ShizukuStatusHelper.openShizukuWebsite(requireContext());
    }
    
    /**
     * 显示Toast消息
     */
    private void showToast(String msg) {
        if (getActivity() != null) {
            ToastUtils.showLong(getContext(), msg);
        }
    }
    
    /**
     * 初始化莫奈取色设置
     */
    private void initMonetSettings() {
        // 设置开关状态
        switchMonet.setChecked(themeManager.isUseDynamicColors());
        
        // 更新状态文本
        // updateMonetStatus(); // 已移除状态文字更新
        updateThemeModeText();
    }
    
    /**
     * 更新莫奈取色状态文本
     */
    private void updateMonetStatus() {
        boolean isEnabled = themeManager.isUseDynamicColors();
        boolean isAvailable = MonetColorUtils.isMonetAvailable();
        
        if (isEnabled) {
            if (isAvailable) {
                // tvMonetStatus.setText("已启用系统动态取色"); // 已移除
            } else {
                // tvMonetStatus.setText("已启用模拟动态取色"); // 已移除
            }
        } else {
            // tvMonetStatus.setText("未启用动态取色"); // 已移除
        }
    }
    
    /**
     * 更新自定义主题色状态
     */
    private void updateThemeColorStatus() {
        // 判断是否启用了莫奈取色
        boolean isMonetEnabled = themeManager.isUseDynamicColors();
        
        if (isMonetEnabled) {
            // 如果启用了莫奈取色，显示提示信息
            tvThemeColorName.setText("动态配色");
            tvThemeColorName.setAlpha(0.5f);
        } else {
            // 如果未启用莫奈取色，显示当前主题名称
            String themeName = themeManager.getCurrentThemeName();
            
            Log.d("AppSettingFragment", "更新主题色状态: " + themeName);
            
            tvThemeColorName.setText(themeName);
            tvThemeColorName.setAlpha(1.0f);
        }
    }
    
    /**
     * 更新主题模式文本
     */
    private void updateThemeModeText() {
        int mode = themeManager.getThemeMode();
        switch (mode) {
            case ThemeManager.MODE_LIGHT:
                tvThemeMode.setText("浅色模式");
                break;
            case ThemeManager.MODE_DARK:
                tvThemeMode.setText("深色模式");
                break;
            case ThemeManager.MODE_SYSTEM:
            default:
                tvThemeMode.setText("跟随系统");
                break;
        }
    }
    
    /**
     * 显示主题模式选择对话框
     */
    private void showThemeModeDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_theme_mode_picker, null);
        
        // 获取控件
        com.google.android.material.card.MaterialCardView cardSystem = dialogView.findViewById(R.id.card_theme_system);
        com.google.android.material.card.MaterialCardView cardLight = dialogView.findViewById(R.id.card_theme_light);
        com.google.android.material.card.MaterialCardView cardDark = dialogView.findViewById(R.id.card_theme_dark);
        
        com.google.android.material.radiobutton.MaterialRadioButton radioSystem = dialogView.findViewById(R.id.radio_theme_system);
        com.google.android.material.radiobutton.MaterialRadioButton radioLight = dialogView.findViewById(R.id.radio_theme_light);
        com.google.android.material.radiobutton.MaterialRadioButton radioDark = dialogView.findViewById(R.id.radio_theme_dark);
        
        // 设置当前选择状态
        int currentMode = themeManager.getThemeMode();
        radioSystem.setChecked(currentMode == ThemeManager.MODE_SYSTEM);
        radioLight.setChecked(currentMode == ThemeManager.MODE_LIGHT);
        radioDark.setChecked(currentMode == ThemeManager.MODE_DARK);
        
        // 更新卡片状态
        updateThemeCardSelection(cardSystem, radioSystem.isChecked());
        updateThemeCardSelection(cardLight, radioLight.isChecked());
        updateThemeCardSelection(cardDark, radioDark.isChecked());
        
        // 设置点击事件
        cardSystem.setOnClickListener(v -> {
            selectThemeMode(ThemeManager.MODE_SYSTEM, radioSystem, radioLight, radioDark, cardSystem, cardLight, cardDark);
        });
        
        cardLight.setOnClickListener(v -> {
            selectThemeMode(ThemeManager.MODE_LIGHT, radioLight, radioSystem, radioDark, cardLight, cardSystem, cardDark);
        });
        
        cardDark.setOnClickListener(v -> {
            selectThemeMode(ThemeManager.MODE_DARK, radioDark, radioSystem, radioLight, cardDark, cardSystem, cardLight);
        });
        
        // 为单选按钮也添加点击事件，确保直接点击按钮时也能正确更新状态
        radioSystem.setOnClickListener(v -> {
            selectThemeMode(ThemeManager.MODE_SYSTEM, radioSystem, radioLight, radioDark, cardSystem, cardLight, cardDark);
        });
        
        radioLight.setOnClickListener(v -> {
            selectThemeMode(ThemeManager.MODE_LIGHT, radioLight, radioSystem, radioDark, cardLight, cardSystem, cardDark);
        });
        
        radioDark.setOnClickListener(v -> {
            selectThemeMode(ThemeManager.MODE_DARK, radioDark, radioSystem, radioLight, cardDark, cardSystem, cardLight);
        });
        
        // 创建并显示对话框
        new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .setPositiveButton("确定", (dialog, which) -> {
                    int selectedMode = ThemeManager.MODE_SYSTEM;
                    if (radioLight.isChecked()) {
                        selectedMode = ThemeManager.MODE_LIGHT;
                    } else if (radioDark.isChecked()) {
                        selectedMode = ThemeManager.MODE_DARK;
                    }
                    
                    themeManager.setThemeMode(selectedMode);
                    updateThemeModeText();
                    
                    // 立即应用主题变化
                    if (getActivity() != null) {
                        getActivity().recreate();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }
    
    /**
     * 选择主题模式
     */
    private void selectThemeMode(int mode, com.google.android.material.radiobutton.MaterialRadioButton selectedRadio,
                                com.google.android.material.radiobutton.MaterialRadioButton radio1,
                                com.google.android.material.radiobutton.MaterialRadioButton radio2,
                                com.google.android.material.card.MaterialCardView selectedCard,
                                com.google.android.material.card.MaterialCardView card1,
                                com.google.android.material.card.MaterialCardView card2) {
        
        // 更新单选按钮状态
        selectedRadio.setChecked(true);
        radio1.setChecked(false);
        radio2.setChecked(false);
        
        // 更新卡片选择状态
        updateThemeCardSelection(selectedCard, true);
        updateThemeCardSelection(card1, false);
        updateThemeCardSelection(card2, false);
    }
    
    /**
     * 更新主题卡片选择状态
     */
    private void updateThemeCardSelection(com.google.android.material.card.MaterialCardView card, boolean isSelected) {
        if (isSelected) {
            card.setStrokeColor(getColorFromAttribute(com.google.android.material.R.attr.colorPrimary));
            card.setCardBackgroundColor(getColorFromAttribute(com.google.android.material.R.attr.colorPrimaryContainer));
        } else {
            card.setStrokeColor(android.graphics.Color.TRANSPARENT);
            card.setCardBackgroundColor(getColorFromAttribute(com.google.android.material.R.attr.colorSurfaceContainerHigh));
        }
    }
    
    /**
     * 从当前主题获取颜色属性
     */
    private int getColorFromAttribute(int attributeId) {
        TypedValue typedValue = new TypedValue();
        requireContext().getTheme().resolveAttribute(attributeId, typedValue, true);
        return typedValue.data;
    }
    
    /**
     * 显示主题色选择器对话框
     */
    private void showThemeColorPickerDialog() {
        // 判断是否启用了莫奈取色
        if (themeManager.isUseDynamicColors()) {
            // 如果启用了莫奈取色，显示提示对话框
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("无法选择主题色")
                    .setMessage("需要先禁用莫奈取色才能自定义主题色。")
                    .setPositiveButton("禁用莫奈取色", (dialog, which) -> {
                        // 禁用莫奈取色
                        themeManager.setUseDynamicColors(false);
                        switchMonet.setChecked(false);
                        // updateMonetStatus(); // 已移除状态文字更新
                        updateThemeColorStatus();
                        
                        // 使用post延迟执行，确保UI更新后再重建Activity
                        requireActivity().getWindow().getDecorView().post(() -> {
                            if (getActivity() != null) {
                                // 设置主题变更标记，以便在重建后保持在当前页面
                                getActivity().getIntent().putExtra("theme_change", true);
                                getActivity().recreate();
                            }
                        });
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_color_picker, null);
        
        // 获取视图
        RecyclerView recyclerView = dialogView.findViewById(R.id.color_recycler_view);
        
        // 设置布局管理器（使用线性布局，类似主题模式弹窗）
        recyclerView.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(requireContext()));
        
        // 获取当前主题颜色
        int currentColor = themeManager.getCurrentThemeColor();
        
        Log.d("AppSettingFragment", "显示颜色选择器，当前颜色: " + 
                MonetColorUtils.colorToHex(currentColor));
        
        // 创建适配器，使用预定义的主题颜色
        final int[] selectedColor = {currentColor};
        ColorAdapter adapter = new ColorAdapter(requireContext(), themeManager.getAllThemeColors(), (color, position) -> {
            selectedColor[0] = color;
            Log.d("AppSettingFragment", "选择颜色: " + MonetColorUtils.colorToHex(color) + " 位置: " + position);
        });
        
        // 设置当前选中的颜色
        adapter.setSelectedColor(currentColor);
        
        recyclerView.setAdapter(adapter);
        
        // 创建对话框
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .setPositiveButton("确定", (dialog, which) -> {
                    // 保存选中的主题
                    Log.d("AppSettingFragment", "保存自定义主题色: " + MonetColorUtils.colorToHex(selectedColor[0]));
                    int themeIndex = themeManager.getThemeIndexByColor(selectedColor[0]);
                    
                    // 先更新UI上的颜色状态显示
                    updateThemeColorStatus();
                    
                    // 然后重建活动以应用主题变更
                    themeManager.setSelectedTheme(themeIndex, requireActivity());
                })
                .setNegativeButton("取消", null)
                .setNeutralButton("重置", (dialog, which) -> {
                    // 重置为默认主题
                    themeManager.setSelectedTheme(ThemeManager.THEME_DEFAULT, requireActivity());
                    updateThemeColorStatus();
                });
        
        builder.show();
    }
    
    private void checkUpdate() {
        ToastUtils.showShort(requireContext(), "正在检查更新...");
        
        try {
            PackageInfo pInfo = requireContext().getPackageManager().getPackageInfo(requireContext().getPackageName(), 0);
            int currentVersionCode = pInfo.versionCode;
            
            NetworkUtils.checkUpdate()
                .thenAccept(updateInfo -> {
                    // 检查Fragment是否仍然有效且已添加到Activity中
                    if (getActivity() != null && isAdded() && !isDetached() && getParentFragmentManager() != null) {
                        getActivity().runOnUiThread(() -> {
                            // 再次检查Fragment状态，因为UI线程切换可能有延迟
                            if (getActivity() != null && isAdded() && !isDetached() && getParentFragmentManager() != null) {
                                if (updateInfo.versionCode > currentVersionCode) {
                                    UpdateDialogFragment.newInstance(updateInfo)
                                        .show(getParentFragmentManager(), "update_dialog");
                                } else {
                                    ToastUtils.showSuccess(requireContext(), "当前已是最新版本");
                                }
                            }
                        });
                    }
                })
                .exceptionally(throwable -> {
                    Log.e("AppSettingFragment", "检查更新失败", throwable);
                    // 检查Fragment是否仍然有效
                    if (getActivity() != null && isAdded() && !isDetached()) {
                        getActivity().runOnUiThread(() -> {
                            // 再次检查Fragment状态
                            if (getActivity() != null && isAdded() && !isDetached()) {
                                ToastUtils.showError(requireContext(), "检查更新失败，请检查网络连接");
                            }
                        });
                    }
                    return null;
                });
        } catch (PackageManager.NameNotFoundException e) {
            Log.e("AppSettingFragment", "获取版本信息失败", e);
            ToastUtils.showError(requireContext(), "获取版本信息失败");
        }
    }
    
    /**
     * 初始化自动更新设置
     */
    private void initAutoUpdateSettings() {
        switchAutoUpdate.setChecked(autoUpdateManager.isAutoCheckEnabled());
        // updateAutoUpdateStatus(); // 已移除状态文字更新
    }
    
    /**
     * 更新自动更新状态显示
     */
    private void updateAutoUpdateStatus() {
        boolean isEnabled = autoUpdateManager.isAutoCheckEnabled();
        
        if (isEnabled) {
            // tvAutoUpdateStatus.setText("已启用，每次启动时检查"); // 已移除
        } else {
            // tvAutoUpdateStatus.setText("已禁用"); // 已移除
        }
    }
    
    /**
     * 显示更新日志对话框
     */
    private void showChangelogDialog() {
        // 检查Fragment是否仍然有效且已添加到Activity中
        if (getActivity() != null && isAdded() && !isDetached() && getParentFragmentManager() != null) {
            ChangelogDialogFragment.newInstance()
                .show(getParentFragmentManager(), "changelog_dialog");
        }
    }

}