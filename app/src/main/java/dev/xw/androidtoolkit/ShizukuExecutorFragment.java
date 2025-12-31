package dev.xw.androidtoolkit;

import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import dev.xw.androidtoolkit.adapter.QuickCommandAdapter;
import dev.xw.androidtoolkit.util.QuickCommandUtils;
import dev.xw.androidtoolkit.util.ShizukuShellUtils;
import dev.xw.androidtoolkit.util.WindowInsetsUtils;
import rikka.shizuku.ShizukuRemoteProcess;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ShizukuExecutorFragment extends Fragment {
    private EditText etCommand;
    private Button btnExecute;
    private TextView tvOutput;
    private TextView tvStatus; // 保留兼容
    private TextView tvExitCode;
    private TextView tvExecutionTime;
    private ScrollView scrollView;
    private ExecutorService executorService;
    
    // 快捷指令相关（保留RecyclerView用于后续可能的功能扩展）
    private RecyclerView rvQuickCommands;
    private QuickCommandAdapter quickCommandAdapter;
    
    // 用于执行Shell命令的进程
    private ShizukuRemoteProcess shellProcess;
    // 用于读取输出的线程
    private Thread stdoutThread;
    private Thread stderrThread;
    private Thread commandThread;
    // 用于标记是否中断输出读取
    private boolean shouldStopReading = false;
    
    // Shell提示符相关
    private String deviceModel = "";
    private String shellPrompt = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_shizuku_executor, container, false);
        
        // 应用统一的WindowInsets处理，使用自定义配置（因为此Fragment有特殊的布局结构）
        WindowInsetsUtils.applyWindowInsets(
            view, 
            R.id.app_bar_layout, // AppBarLayout在此Fragment中也存在
            R.id.scroll_view,    // 这个Fragment的ScrollView id不同
            "ShizukuExecutorFragment",
            WindowInsetsUtils.StandardInsetConfig.create()
                .setBottomExtraPaddingDp(16) // 减少底部边距，因为已经在卡片内
        );
        
        // 隐藏底部导航栏
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).hideBottomNavigation();
        }
        
        // 初始化视图
        initViews(view);
        // 初始化事件监听
        initEventListeners();
        // 初始化快捷指令
        initQuickCommands();
        // 初始化线程池
        executorService = Executors.newCachedThreadPool();
        
        // 设置Fragment结果监听器
        setupFragmentResultListener();
        
        return view;
    }

    private void initViews(View view) {
        // 设置工具栏
        MaterialToolbar toolbar = view.findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> {
            // 显示底部导航栏
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showBottomNavigation();
            }
            Navigation.findNavController(v).navigateUp();
        });
        
        // 初始化输入和输出控件
        etCommand = view.findViewById(R.id.et_command);
        btnExecute = view.findViewById(R.id.btn_execute);
        tvOutput = view.findViewById(R.id.tv_output);
        tvStatus = view.findViewById(R.id.tv_status); // 保留兼容
        tvExitCode = view.findViewById(R.id.tv_exit_code);
        tvExecutionTime = view.findViewById(R.id.tv_execution_time);
        scrollView = view.findViewById(R.id.scroll_view);
        
        // 初始化快捷指令控件（已隐藏）
        rvQuickCommands = view.findViewById(R.id.rv_quick_commands);
        
        // 设置默认命令示例
        etCommand.setText("ls");
        etCommand.setHint("输入shell命令，例如: ls");
        
        // 初始化shell提示符
        initShellPrompt();
    }

    private void initEventListeners() {
        btnExecute.setOnClickListener(v -> executeCommand());
        
        // 监听输入框回车键
        etCommand.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                executeCommand();
                return true;
            }
            return false;
        });
    }

    private void executeCommand() {
        String command = etCommand.getText().toString().trim();
        if (command.isEmpty()) {
            showToast("请输入命令");
            return;
        }
        
        executeShellCommand(command);
    }
    
    /**
     * 直接执行指定的shell命令
     */
    private void executeShellCommand(String command) {
        if (command == null || command.trim().isEmpty()) {
            showToast("命令不能为空");
            return;
        }

        // 检查Shizuku状态
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            // 显示提示符和错误信息
            displayPromptOnly();
            appendOutputKeepPrompt("错误: Shizuku不可用，请检查权限状态\n\n");
            return;
        }

        // 显示shell提示符（不显示具体命令）
        displayPromptOnly();
        
        // 在执行结果输出前添加一个换行
        appendOutputKeepPrompt("\n");
        
        // 重置状态显示
        tvExitCode.setText("--");
        tvExecutionTime.setText("--");
        // 禁用执行按钮，显示执行中状态
        btnExecute.setEnabled(false);
        

        
        // 记录开始时间
        long startTime = System.currentTimeMillis();
        
        // 重置中断标志
        shouldStopReading = false;

        // 在后台线程执行命令
        commandThread = new Thread(() -> {
            try {
                // 创建交互式Shell进程
                shellProcess = ShizukuShellUtils.newShellProcess();
                if (shellProcess == null) {
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            tvStatus.setText("Shizuku进程创建失败");
                            tvExitCode.setText("--");
                            tvExecutionTime.setText("--");
                            appendOutputKeepPrompt("Shizuku进程创建失败\n\n");
                            btnExecute.setEnabled(true);
                        });
                    }
                    return;
                }
                
                // 启动标准输出读取线程
                stdoutThread = new Thread(() -> {
                    try {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(shellProcess.getInputStream()));
                        String line;
                        while ((line = reader.readLine()) != null) {
                            // 如果输出过多或者用户退出了执行，则停止读取
                            if (tvOutput.length() > 5000 || shouldStopReading) {
                                break;
                            }
                            String finalLine = line;
                            if (getActivity() != null) {
                                getActivity().runOnUiThread(() -> {
                                    appendOutputKeepPrompt(finalLine + "\n");
                                });
                            }
                        }
                        reader.close();
                    } catch (Exception e) {
                        // 忽略异常
                    }
                });
                stdoutThread.start();
                
                // 启动错误输出读取线程
                stderrThread = new Thread(() -> {
                    try {
                        BufferedReader reader = new BufferedReader(new InputStreamReader(shellProcess.getErrorStream()));
                        String line;
                        while ((line = reader.readLine()) != null) {
                            // 如果输出过多或者用户退出了执行，则停止读取
                            if (tvOutput.length() > 5000 || shouldStopReading) {
                                break;
                            }
                            String finalLine = line;
                            if (getActivity() != null) {
                                getActivity().runOnUiThread(() -> {
                                    // 使用红色显示错误输出
                                    SpannableString ss = new SpannableString(finalLine + "\n");
                                    ss.setSpan(new ForegroundColorSpan(Color.RED), 0, ss.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                                    tvOutput.append(ss);
                                    scrollToBottom();
                                });
                            }
                        }
                        reader.close();
                    } catch (Exception e) {
                        // 忽略异常
                    }
                });
                stderrThread.start();
                
                // 写入命令到Shell进程
                ShizukuShellUtils.writeCommand(shellProcess, command);
                ShizukuShellUtils.closeShellProcess(shellProcess);
                
                // 等待命令执行完成
                int exitCode = shellProcess.waitFor();
                
                // 计算执行时间
                long executionTime = System.currentTimeMillis() - startTime;
                
                // 在主线程更新UI
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        // 显示执行结果和时间
                        String statusText = String.format(Locale.getDefault(), "返回值：%d\n执行用时：%.2f秒", 
                                exitCode, executionTime / 1000f);
                        
                        // 更新旧的状态文本（保持兼容）
                        tvStatus.setText(statusText);
                        
                        // 更新新的UI组件
                        tvExitCode.setText(String.valueOf(exitCode));
                        tvExecutionTime.setText(String.format(Locale.getDefault(), "%.2f秒", executionTime / 1000f));
                        
                        // 根据退出码设置颜色
                        int textColor = exitCode == 0 ? 
                                getResources().getColor(android.R.color.holo_green_dark) : 
                                getResources().getColor(android.R.color.holo_red_dark);
                        tvExitCode.setTextColor(textColor);
                        
                        // 添加新的shell提示符，表示可以继续输入命令
                        SpannableStringBuilder newPromptBuilder = new SpannableStringBuilder();
                        newPromptBuilder.append("\n");
                        
                        String newPromptText = shellPrompt;
                        SpannableString newPromptSpan = new SpannableString(newPromptText);
                        // 设置提示符颜色 - 蓝色
                        newPromptSpan.setSpan(new ForegroundColorSpan(0xFF2196F3), 0, newPromptText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                        // 设置粗体
                        newPromptSpan.setSpan(new StyleSpan(Typeface.BOLD), 0, newPromptText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                        newPromptBuilder.append(newPromptSpan);
                        
                        tvOutput.append(newPromptBuilder);
                        scrollToBottom();
                        
                        // 恢复按钮状态
                        btnExecute.setEnabled(true);
                    });
                }
                
                // 等待输出读取线程结束
                try {
                    if (stdoutThread != null) stdoutThread.join(500);
                    if (stderrThread != null) stderrThread.join(500);
                } catch (InterruptedException e) {
                    // 忽略中断异常
                }
                
                // 销毁进程
                ShizukuShellUtils.destroyProcess(shellProcess);
                
            } catch (Exception e) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        // 更新状态显示
                        tvStatus.setText("执行异常");
                        tvExitCode.setText("--");
                        tvExecutionTime.setText("--");
                        
                        // 显示错误信息
                        appendOutputKeepPrompt("执行异常: " + e.getMessage() + "\n\n");
                        
                        // 恢复按钮状态
                        btnExecute.setEnabled(true);
                    });
                }
            }
        });
        commandThread.start();
    }

    private void appendOutput(String text) {
        // 保持向后兼容，但建议使用appendOutputKeepPrompt
        appendOutputKeepPrompt(text);
    }

    private void scrollToBottom() {
        scrollView.post(() -> scrollView.fullScroll(ScrollView.FOCUS_DOWN));
    }

    private void showToast(String message) {
        if (getContext() != null) {
            Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
        }
    }
    
    /**
     * 初始化shell提示符
     */
    private void initShellPrompt() {
        // 获取设备型号
        deviceModel = Build.MODEL;
        if (deviceModel == null || deviceModel.isEmpty()) {
            deviceModel = "Android";
        }
        
        // 构建shell提示符 ShizukuShell@设备型号 | # 
        shellPrompt = "ShizukuShell@" + deviceModel + " | # ";
        
        // 设置初始输出显示
        setInitialOutput();
    }
    
    /**
     * 设置初始输出显示
     */
    private void setInitialOutput() {
        SpannableStringBuilder builder = new SpannableStringBuilder();
        
        // 添加欢迎信息
        String welcomeText = "欢迎使用 Shizuku Shell 执行器\n";
        builder.append(welcomeText);
        
        // 添加shell提示符
        String promptText = shellPrompt;
        SpannableString promptSpan = new SpannableString(promptText);
        // 设置提示符颜色 - 蓝色
        promptSpan.setSpan(new ForegroundColorSpan(0xFF2196F3), 0, promptText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        // 设置粗体
        promptSpan.setSpan(new StyleSpan(Typeface.BOLD), 0, promptText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        builder.append(promptSpan);
        
        // 添加等待输入提示
        builder.append("等待输入命令...\n\n");
        
        tvOutput.setText(builder);
    }
    
    /**
     * 格式化并显示命令提示符和命令
     */
    private void displayCommandWithPrompt(String command) {
        SpannableStringBuilder builder = new SpannableStringBuilder();
        
        // 添加提示符
        String promptText = shellPrompt;
        SpannableString promptSpan = new SpannableString(promptText);
        // 设置提示符颜色 - 蓝色
        promptSpan.setSpan(new ForegroundColorSpan(0xFF2196F3), 0, promptText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        // 设置粗体
        promptSpan.setSpan(new StyleSpan(Typeface.BOLD), 0, promptText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        builder.append(promptSpan);
        
        // 添加命令 - 白色/默认颜色
        SpannableString commandSpan = new SpannableString(command + "\n");
        builder.append(commandSpan);
        
        tvOutput.setText(builder);
        scrollToBottom();
    }
    
    /**
     * 只显示shell提示符，不显示命令
     */
    private void displayPromptOnly() {
        SpannableStringBuilder builder = new SpannableStringBuilder();
        
        // 添加提示符
        String promptText = shellPrompt;
        SpannableString promptSpan = new SpannableString(promptText);
        // 设置提示符颜色 - 蓝色
        promptSpan.setSpan(new ForegroundColorSpan(0xFF2196F3), 0, promptText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        // 设置粗体
        promptSpan.setSpan(new StyleSpan(Typeface.BOLD), 0, promptText.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        builder.append(promptSpan);
        
        tvOutput.setText(builder);
        scrollToBottom();
    }
    
    /**
     * 追加输出内容（保持原有的提示符和命令显示）
     */
    private void appendOutputKeepPrompt(String text) {
        tvOutput.append(text);
        scrollToBottom();
    }

    /**
     * 初始化快捷指令（已禁用，保留代码供将来可能使用）
     */
    private void initQuickCommands() {
        // 完全隐藏快捷指令功能
        rvQuickCommands.setVisibility(View.GONE);
    }

    /**
     * 快捷指令点击事件
     */
    private void onQuickCommandClick(QuickCommandUtils.QuickCommand command) {
        etCommand.setText(command.command);
        executeCommand();
    }

    /**
     * 设置Fragment结果监听器
     */
    private void setupFragmentResultListener() {
        getParentFragmentManager().setFragmentResultListener("quick_command_result", this, 
            (requestKey, result) -> {
                String command = result.getString("command");
                if (command != null) {
                    // 直接执行命令，不在输入框中显示
                    executeShellCommand(command);
                }
            });
    }
    
    /**
     * 显示快捷指令选择弹窗
     */
    private void showQuickCommandSelectionDialog() {
        QuickCommandSelectionDialogFragment dialog = new QuickCommandSelectionDialogFragment();
        // 检查Fragment是否仍然有效且已添加到Activity中
        if (getActivity() != null && isAdded() && !isDetached() && getParentFragmentManager() != null) {
            dialog.show(getParentFragmentManager(), "QuickCommandSelectionDialog");
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // 确保底部导航栏被显示
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).showBottomNavigation();
        }
        
        // 标记停止读取输出
        shouldStopReading = true;
        
        // 关闭Shell进程
        if (shellProcess != null) {
            // 使用Handler延迟执行，确保有足够时间清理资源
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    // 中断所有线程
                    if (commandThread != null) commandThread.interrupt();
                    if (stdoutThread != null) stdoutThread.interrupt();
                    if (stderrThread != null) stderrThread.interrupt();
                    
                    // 销毁进程
                    ShizukuShellUtils.destroyProcess(shellProcess);
                } catch (Exception e) {
                    // 忽略异常
                }
            }, 500);
        }
        
        // 关闭线程池
        if (executorService != null) {
            executorService.shutdown();
        }
    }
} 