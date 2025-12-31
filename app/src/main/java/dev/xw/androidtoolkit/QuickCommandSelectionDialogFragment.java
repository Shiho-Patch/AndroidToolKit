package dev.xw.androidtoolkit;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputEditText;
import dev.xw.androidtoolkit.adapter.QuickCommandDialogAdapter;
import dev.xw.androidtoolkit.util.QuickCommandUtils;
import java.util.List;

/**
 * 快捷指令选择弹窗
 */
public class QuickCommandSelectionDialogFragment extends DialogFragment {
    
    private TextInputEditText etSearch;
    private RecyclerView rvCommands;
    private MaterialToolbar toolbar;
    private QuickCommandDialogAdapter adapter;
    
    public static QuickCommandSelectionDialogFragment newInstance() {
        return new QuickCommandSelectionDialogFragment();
    }
    
    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        // 创建MD3风格的Dialog
        Dialog dialog = new Dialog(requireContext(), R.style.Theme_App_Dialog_MD3);
        Window window = dialog.getWindow();
        if (window != null) {
            // 设置弹窗属性
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setWindowAnimations(R.style.DialogAnimation_MD3);
            // 设置弹窗可以点击外部关闭
            dialog.setCanceledOnTouchOutside(true);
        }
        return dialog;
    }
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, 
                           @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_quick_command_selection, container, false);
    }
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        initViews(view);
        setupToolbar();
        setupRecyclerView();
        setupSearchFunction();
    }
    
    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog != null && dialog.getWindow() != null) {
            // 设置弹窗大小为屏幕的90%宽度和80%高度，符合MD3规范
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.9);
            int height = (int) (getResources().getDisplayMetrics().heightPixels * 0.8);
            
            // 确保最小宽度和最大宽度符合MD3规范
            int minWidth = (int) (280 * getResources().getDisplayMetrics().density); // 280dp
            int maxWidth = (int) (560 * getResources().getDisplayMetrics().density); // 560dp
            
            width = Math.max(minWidth, Math.min(width, maxWidth));
            
            dialog.getWindow().setLayout(width, height);
        }
    }
    
    private void initViews(View view) {
        toolbar = view.findViewById(R.id.toolbar);
        etSearch = view.findViewById(R.id.et_search);
        rvCommands = view.findViewById(R.id.rv_commands);
    }
    
    private void setupToolbar() {
        toolbar.setNavigationOnClickListener(v -> dismiss());
    }
    
    private void setupRecyclerView() {
        // 设置RecyclerView为单列线性布局，每行显示一个指令
        LinearLayoutManager layoutManager = new LinearLayoutManager(getContext());
        rvCommands.setLayoutManager(layoutManager);
        
        // 获取所有快捷指令
        List<QuickCommandUtils.QuickCommand> quickCommands = QuickCommandUtils.getQuickCommands();
        adapter = new QuickCommandDialogAdapter(quickCommands);
        rvCommands.setAdapter(adapter);
        
        // 设置命令选择监听器
        adapter.setOnCommandSelectListener(command -> {
            // 将选择的命令通过Bundle返回给调用者
            Bundle result = new Bundle();
            result.putString("command", command.command);
            
            getParentFragmentManager().setFragmentResult("quick_command_result", result);
            
            // 关闭弹窗
            dismiss();
        });
    }
    
    private void setupSearchFunction() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (adapter != null) {
                    adapter.getFilter().filter(s);
                }
            }
            
            @Override
            public void afterTextChanged(Editable s) {}
        });
    }
}