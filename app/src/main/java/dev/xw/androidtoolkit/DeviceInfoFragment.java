package dev.xw.androidtoolkit;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import dev.xw.androidtoolkit.util.ShizukuShellUtils;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import rikka.shizuku.Shizuku;
import android.net.Uri;
import android.util.Log;
import android.content.Intent;
import android.provider.Settings;
import android.app.AppOpsManager;

public class DeviceInfoFragment extends Fragment implements Shizuku.OnRequestPermissionResultListener {
    private List<Map.Entry<String, String>> allProps = new ArrayList<>();
    private List<Map.Entry<String, String>> filteredProps = new ArrayList<>();
    private DeviceInfoAdapter adapter;
    private long loadTimeMs = 0;
    private int currentFilter = R.id.filter_global;  // 修改默认选中项
    private RecyclerView recyclerView; // 添加RecyclerView成员变量

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 注册Shizuku权限监听器
        Shizuku.addRequestPermissionResultListener(this);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        // 取消注册Shizuku权限监听器
        Shizuku.removeRequestPermissionResultListener(this);
    }

    @Override
    public void onRequestPermissionResult(int requestCode, int grantResult) {
        // 当Shizuku权限状态改变时重新加载
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            loadAllProperties();
            filterProps("", getView() != null ? getView().findViewById(R.id.tv_stat) : null);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_device_info, container, false);
        
        // 隐藏底部导航栏
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).hideBottomNavigation();
        }

        // 设置工具栏
        MaterialToolbar toolbar = view.findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showBottomNavigation();
            }
            Navigation.findNavController(v).navigateUp();
        });

        // 设置菜单
        Menu menu = toolbar.getMenu();

        // 设置菜单点击事件
        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_add) {
                showAddPropertyDialog();
                return true;
            } else if (id == R.id.filter_getprop || id == R.id.filter_system || 
                id == R.id.filter_global || id == R.id.filter_secure) {
                if (currentFilter != id) {
                    currentFilter = id;
                    item.setChecked(true);
                    loadAllProperties();
                    filterProps("", view.findViewById(R.id.tv_stat));
                    recyclerView.scrollToPosition(0); // 滚动到顶部
                }
                return true;
            }
            return false;
        });

        // 确保默认选中全局设置
        MenuItem globalItem = toolbar.getMenu().findItem(R.id.filter_global);
        if (globalItem != null) {
            globalItem.setChecked(true);
        }
        
        EditText etSearch = view.findViewById(R.id.et_search);
        FloatingActionButton btnReset = view.findViewById(R.id.btn_reset);
        TextView tvStat = view.findViewById(R.id.tv_stat);
        recyclerView = view.findViewById(R.id.rv_device_info); // 保存RecyclerView引用
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new DeviceInfoAdapter();
        recyclerView.setAdapter(adapter);

        // 加载所有系统属性
        loadAllProperties();
        filteredProps.addAll(allProps);
        adapter.setData(filteredProps);
        updateStat(tvStat);

        // 搜索监听
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                filterProps(s.toString(), tvStat);
                recyclerView.scrollToPosition(0); // 滚动到顶部
            }
        });
        // 重置按钮
        btnReset.setOnClickListener(v -> {
            etSearch.setText("");
            filterProps("", tvStat);
            recyclerView.scrollToPosition(0); // 滚动到顶部
        });
        return view;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // 恢复底部导航栏
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).showBottomNavigation();
        }
    }

    // 添加授权方法
    private void grantPermissionsViaShizuku() {
        if (!ShizukuShellUtils.isShizukuAvailable()) {
        return;
    }

//        String packageName = getContext().getPackageName();
//        String[] permissions = {
//            "android.permission.WRITE_SECURE_SETTINGS",
//            "android.permission.WRITE_SETTINGS",
//            "android.permission.READ_LOGS",
//            "android.permission.PACKAGE_USAGE_STATS",
//            "android.permission.DUMP"
//        };
//
//        for (String permission : permissions) {
//            try {
//                // 使用pm grant命令授予权限
//                ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(
//                    getContext(),
//                    "pm", "grant", packageName, permission
//                );
//
//                if (!result.isSuccess()) {
//                    Log.e("DeviceInfoFragment", "Failed to grant permission: " + permission);
//                }
//            } catch (Exception e) {
//                e.printStackTrace();
//            }
//        }
    }

    // 检查并请求权限
    private void checkAndRequestPermissions() {
        Context context = getContext();
        if (context == null) return;

        AndroidToolkitApplication app = (AndroidToolkitApplication) context.getApplicationContext();
        
        // 如果已经检查过，直接返回
        if (app.isFirstInstallChecked()) {
            return;
        }

        // 标记已检查，后续不再显示
        app.setFirstInstallChecked();
        
        // 如果 Shizuku 可用，则不需要请求普通权限
        if (ShizukuShellUtils.isShizukuAvailable()) {
            // 先尝试授予权限
            grantPermissionsViaShizuku();
            return;
        }
        
        // 检查 WRITE_SETTINGS 权限
        if (!android.provider.Settings.System.canWrite(context)) {
            new MaterialAlertDialogBuilder(context)
                .setTitle("需要修改系统设置权限")
                .setMessage("为了修改系统设置，需要授予修改系统设置的权限。")
                .setPositiveButton("去设置", (dialog, which) -> {
                    Intent intent = new Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS);
                    intent.setData(Uri.parse("package:" + context.getPackageName()));
                    startActivity(intent);
                })
                .setNegativeButton("取消", null)
                .setOnDismissListener(dialog -> {
                    // 检查第二个权限
                    checkUsageStatsPermission(context);
                })
                .show();
        } else {
            // 直接检查第二个权限
            checkUsageStatsPermission(context);
        }
    }

    // 检查 PACKAGE_USAGE_STATS 权限
    private void checkUsageStatsPermission(Context context) {
        if (!hasUsageStatsPermission(context)) {
            new MaterialAlertDialogBuilder(context)
                .setTitle("需要使用情况访问权限")
                .setMessage("为了访问某些系统信息，需要授予使用情况访问权限。")
                .setPositiveButton("去设置", (dialog, which) -> {
                    Intent intent = new Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS);
                    startActivity(intent);
                })
                .setNegativeButton("取消", null)
                .show();
        }
    }

    // 检查系统权限并显示提示
    private void checkSystemPermissions(Context context, Runnable onPermissionGranted) {
        if (!hasSystemSignatureOrPrivilegedPermissions(context) && !ShizukuShellUtils.isShizukuAvailable()) {
            new MaterialAlertDialogBuilder(context)
                .setTitle("需要系统权限")
                .setMessage("以下命令可以通过 ADB 授予权限：\n\n" +
                    "adb shell pm grant " + context.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS\n" +
                    "adb shell pm grant " + context.getPackageName() + " android.permission.READ_LOGS\n" +
                    "adb shell pm grant " + context.getPackageName() + " android.permission.DUMP\n\n" +
                    "或者您可以：\n" +
                    "1. 安装 Shizuku 并授权\n" +
                    "2. 将应用安装为系统应用\n" +
                    "3. 获取 ROOT 权限")
                .setPositiveButton("复制命令", (dialog, which) -> {
                    String commands = "adb shell pm grant " + context.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS\n" +
                        "adb shell pm grant " + context.getPackageName() + " android.permission.READ_LOGS\n" +
                        "adb shell pm grant " + context.getPackageName() + " android.permission.DUMP";
                    android.content.ClipboardManager clipboard = (android.content.ClipboardManager) 
                        context.getSystemService(Context.CLIPBOARD_SERVICE);
                    android.content.ClipData clip = android.content.ClipData.newPlainText("ADB Commands", commands);
                    clipboard.setPrimaryClip(clip);
                    Toast.makeText(context, "命令已复制到剪贴板", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
        } else {
            onPermissionGranted.run();
        }
    }

    // 检查是否有使用情况访问权限
    private boolean hasUsageStatsPermission(Context context) {
        AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), context.getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    // 检查是否有系统签名或特权权限
    private boolean hasSystemSignatureOrPrivilegedPermissions(Context context) {
        return context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
            && context.checkSelfPermission(android.Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED
            && context.checkSelfPermission(android.Manifest.permission.DUMP) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onResume() {
        super.onResume();
        return;
    }

    /**
     * 显示新增属性对话框
     */
    private void showAddPropertyDialog() {
        Context context = getContext();
        if (context == null) return;

        // 先检查系统权限
        checkSystemPermissions(context, () -> {
            View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_add_prop, null);
            
            // 获取视图组件
            com.google.android.material.textfield.TextInputLayout tilPropType = dialogView.findViewById(R.id.til_prop_type);
            com.google.android.material.textfield.MaterialAutoCompleteTextView etPropType = dialogView.findViewById(R.id.et_prop_type);
            com.google.android.material.textfield.TextInputEditText etPropKey = dialogView.findViewById(R.id.et_prop_key);
            com.google.android.material.textfield.TextInputEditText etPropValue = dialogView.findViewById(R.id.et_prop_value);

            // 设置类型选择器
            String[] propertyTypes = new String[]{"系统属性", "系统设置", "全局设置", "安全设置"};
            android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(
                context,
                android.R.layout.simple_dropdown_item_1line,
                propertyTypes
            );
            etPropType.setAdapter(adapter);
            
            // 根据当前筛选设置默认选中的类型
            if (currentFilter == R.id.filter_getprop) {
                etPropType.setText(propertyTypes[0], false);
            } else if (currentFilter == R.id.filter_system) {
                etPropType.setText(propertyTypes[1], false);
            } else if (currentFilter == R.id.filter_global) {
                etPropType.setText(propertyTypes[2], false);
            } else if (currentFilter == R.id.filter_secure) {
                etPropType.setText(propertyTypes[3], false);
            }

            // 创建并显示对话框
            new MaterialAlertDialogBuilder(context)
                .setView(dialogView)
                .setPositiveButton("确定", (dialog, which) -> {
                    String selectedType = etPropType.getText().toString().trim();
                    String key = etPropKey.getText().toString().trim();
                    String value = etPropValue.getText().toString().trim();

                    // 验证输入
                    if (selectedType.isEmpty()) {
                        Toast.makeText(context, "请选择属性类型", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (key.isEmpty()) {
                        Toast.makeText(context, "属性键名不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (value.isEmpty()) {
                        Toast.makeText(context, "属性值不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // 根据类型添加属性
                    addProperty(selectedType, key, value);
                })
                .setNegativeButton("取消", null)
                .show();
        });
    }

    /**
     * 添加属性
     */
    private void addProperty(String propertyType, String key, String value) {
        Context context = getContext();
        if (context == null) return;

        boolean success = false;
        int targetFilter = -1;

        // 确定属性类型
        if (propertyType.equals("系统属性")) {
            targetFilter = R.id.filter_getprop;
        } else if (propertyType.equals("系统设置")) {
            targetFilter = R.id.filter_system;
        } else if (propertyType.equals("全局设置")) {
            targetFilter = R.id.filter_global;
        } else if (propertyType.equals("安全设置")) {
            targetFilter = R.id.filter_secure;
        }

        try {
            if (ShizukuShellUtils.isShizukuAvailable()) {
                // 使用Shizuku添加属性
                if (targetFilter == R.id.filter_getprop) {
                    success = ShizukuShellUtils.executeShellCommand(context, "setprop", key, value);
                } else {
                    String settingsType;
                    if (targetFilter == R.id.filter_system) {
                        settingsType = "system";
                    } else if (targetFilter == R.id.filter_global) {
                        settingsType = "global";
                    } else {
                        settingsType = "secure";
                    }
                    success = ShizukuShellUtils.executeShellCommand(context, "settings", "put", settingsType, key, value);
                }
            } else {
                // 使用Android系统API添加属性
                if (targetFilter == R.id.filter_getprop) {
                    // 对于系统属性，使用SystemProperties API
                    Class<?> sp = Class.forName("android.os.SystemProperties");
                    Method set = sp.getMethod("set", String.class, String.class);
                    set.invoke(null, key, value);
                    success = true;
                } else {
                    // 对于settings，使用Settings API
                    android.content.ContentResolver resolver = context.getContentResolver();
                    if (targetFilter == R.id.filter_system) {
                        success = Settings.System.putString(resolver, key, value);
                    } else if (targetFilter == R.id.filter_global) {
                        success = Settings.Global.putString(resolver, key, value);
                    } else if (targetFilter == R.id.filter_secure) {
                        success = Settings.Secure.putString(resolver, key, value);
                    }
                }
            }

            if (success) {
                Toast.makeText(context, "添加成功", Toast.LENGTH_SHORT).show();
                
                // 刷新属性列表
                loadAllProperties();
                
                // 重新应用过滤器以更新显示的列表
                EditText etSearch = getView() != null ? getView().findViewById(R.id.et_search) : null;
                String currentSearchFilter = etSearch != null ? etSearch.getText().toString() : "";
                TextView tvStat = getView() != null ? getView().findViewById(R.id.tv_stat) : null;
                filterProps(currentSearchFilter, tvStat);
            } else {
                Toast.makeText(context, "添加失败，可能没有足够的权限", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(context, "添加失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void loadAllProperties() {
        allProps.clear();
        long start = System.currentTimeMillis();
        boolean loaded = false;
        boolean isShizukuAvailable = ShizukuShellUtils.isShizukuAvailable();

        if (isShizukuAvailable) {
            
            try {
                String[] command;
                if (currentFilter == R.id.filter_getprop) {
                    // 使用Shizuku执行getprop命令
                    command = new String[]{"getprop"};
                } else {
                    // 对于settings，使用Shizuku执行settings list命令
                    String settingsType;
                    if (currentFilter == R.id.filter_system) {
                        settingsType = "system";
                    } else if (currentFilter == R.id.filter_global) {
                        settingsType = "global";
                    } else {
                        settingsType = "secure";
                    }
                    command = new String[]{"settings", "list", settingsType};
                }

                ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(getContext(), command);
                
                if (result.isSuccess() && result.getOutput() != null) {
                    String[] lines = result.getOutput().split("\n");
                    for (String line : lines) {
                        if (currentFilter == R.id.filter_getprop) {
                            int split = line.indexOf("]: [");
                            if (split > 0) {
                                String key = line.substring(1, split);
                                String value = line.substring(split + 4, line.length() - 1);
                                allProps.add(new HashMap.SimpleEntry<>(key, value));
                            }
                        } else {
                            // settings list 命令的输出格式为 key=value
                            int split = line.indexOf("=");
                            if (split > 0) {
                                String key = line.substring(0, split);
                                String value = line.substring(split + 1);
                                allProps.add(new HashMap.SimpleEntry<>(key, value));
                            }
                        }
                    }
                    loaded = true;
                }
            } catch (Exception e) {
                e.printStackTrace();
                Toast.makeText(getContext(), "加载失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        } else {
            // 当Shizuku不可用时，检查是否有必要的权限
            checkAndRequestPermissions();
        }

        if (!loaded) {
            // 当Shizuku不可用或加载失败时，尝试使用已获得的权限
            if (currentFilter == R.id.filter_getprop) {
                try {
                    // 使用Runtime执行getprop命令
                    Process process = Runtime.getRuntime().exec("getprop");
                    java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(process.getInputStream()));
                    String line;
                    while ((line = reader.readLine()) != null) {
                        int split = line.indexOf("]: [");
                        if (split > 0) {
                            String key = line.substring(1, split);
                            String value = line.substring(split + 4, line.length() - 1);
                            allProps.add(new HashMap.SimpleEntry<>(key, value));
                        }
                    }
                    reader.close();
                    process.destroy();
                    loaded = true;
                } catch (Exception e) {
                    e.printStackTrace();
                    Toast.makeText(getContext(), "无法获取系统属性: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            } else {
                // 对于settings命令，使用Settings API
                try {
                    android.content.ContentResolver resolver = getContext().getContentResolver();
                    Uri uri;
                    if (currentFilter == R.id.filter_system) {
                        uri = android.provider.Settings.System.CONTENT_URI;
                    } else if (currentFilter == R.id.filter_global) {
                        uri = android.provider.Settings.Global.CONTENT_URI;
                    } else {
                        uri = android.provider.Settings.Secure.CONTENT_URI;
                    }
                    
                    android.database.Cursor cursor = resolver.query(uri, null, null, null, null);
                    if (cursor != null) {
                        while (cursor.moveToNext()) {
                            String name = cursor.getString(cursor.getColumnIndex("name"));
                            String value = cursor.getString(cursor.getColumnIndex("value"));
                            if (name != null) {
                                allProps.add(new HashMap.SimpleEntry<>(name, value != null ? value : ""));
                            }
                        }
                        cursor.close();
                        loaded = true;
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    Toast.makeText(getContext(), "无法获取系统设置: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        }

        // 排序
        Collections.sort(allProps, Comparator.comparing(Map.Entry::getKey));
        loadTimeMs = System.currentTimeMillis() - start;
    }

    private void filterProps(String keyword, TextView tvStat) {
        filteredProps.clear();
        if (keyword == null || keyword.trim().isEmpty()) {
            filteredProps.addAll(allProps);
        } else {
            String kw = keyword.trim().toLowerCase();
            for (Map.Entry<String, String> entry : allProps) {
                if (entry.getKey().toLowerCase().contains(kw) || entry.getValue().toLowerCase().contains(kw)) {
                    filteredProps.add(entry);
                }
            }
        }
        adapter.setData(filteredProps);
        updateStat(tvStat);
    }

    private void updateStat(TextView tvStat) {
        double seconds = loadTimeMs / 1000.0;
        String source;
        if (currentFilter == R.id.filter_system) {
            source = "系统设置";
        } else if (currentFilter == R.id.filter_global) {
            source = "全局设置";
        } else if (currentFilter == R.id.filter_secure) {
            source = "安全设置";
        } else {
            source = "系统属性";
        }
        tvStat.setText(source + "共" + filteredProps.size() + "个，用时" + String.format("%.2f", seconds) + "秒");
    }

    // RecyclerView Adapter
    private class DeviceInfoAdapter extends RecyclerView.Adapter<DeviceInfoAdapter.VH> {
        private List<Map.Entry<String, String>> data = new ArrayList<>();
        private boolean canEdit = true;  // 修改为默认可编辑
        
        public void setCanEdit(boolean canEdit) {
            this.canEdit = canEdit;
            notifyDataSetChanged();
        }
        
        private void showEditDialog(Context context, String key, String currentValue) {
            // 先检查系统权限
            checkSystemPermissions(context, () -> {
                View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_edit_prop, null);
                TextInputEditText etValue = dialogView.findViewById(R.id.et_prop_value);
                etValue.setText(currentValue);

                MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                    .setView(dialogView)
                    .setNeutralButton("删除", null)
                    .setNegativeButton("取消", null)
                    .setPositiveButton("确认", null);
                
                androidx.appcompat.app.AlertDialog editDialog = builder.create();
                
                // 在对话框显示后，设置按钮的点击监听器
                editDialog.setOnShowListener(d -> {
                    // 设置确认按钮的点击事件
                    editDialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    String newValue = etValue.getText().toString().trim();
                    if (newValue.isEmpty()) {
                        Toast.makeText(context, "属性值不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    
                    boolean success = false;
                    if (ShizukuShellUtils.isShizukuAvailable()) {
                        // 使用Shizuku修改属性
                        if (currentFilter == R.id.filter_getprop) {
                            success = ShizukuShellUtils.executeShellCommand(context, "setprop", key, newValue);
                        } else {
                            String settingsType;
                            if (currentFilter == R.id.filter_system) {
                                settingsType = "system";
                            } else if (currentFilter == R.id.filter_global) {
                                settingsType = "global";
                            } else {
                                settingsType = "secure";
                            }
                            success = ShizukuShellUtils.executeShellCommand(context, "settings", "put", settingsType, key, newValue);
                        }
                    } else {
                        // 使用Android系统API修改属性
                        try {
                            if (currentFilter == R.id.filter_getprop) {
                                // 对于系统属性，尝试使用SystemProperties API
                                Class<?> sp = Class.forName("android.os.SystemProperties");
                                java.lang.reflect.Method set = sp.getMethod("set", String.class, String.class);
                                set.invoke(null, key, newValue);
                                success = true;
                            } else {
                                // 对于settings，使用Settings API
                                android.content.ContentResolver resolver = context.getContentResolver();
                                if (currentFilter == R.id.filter_system) {
                                    success = android.provider.Settings.System.putString(resolver, key, newValue);
                                } else if (currentFilter == R.id.filter_global) {
                                    success = android.provider.Settings.Global.putString(resolver, key, newValue);
                                } else if (currentFilter == R.id.filter_secure) {
                                    success = android.provider.Settings.Secure.putString(resolver, key, newValue);
                                }
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                            Toast.makeText(context, "修改失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            return;
                        }
                    }

                    if (success) {
                        Toast.makeText(context, "修改成功", Toast.LENGTH_SHORT).show();
                        // 刷新属性列表
                        loadAllProperties();
                        // 重新应用过滤器以更新显示的列表
                        EditText etSearch = getView() != null ? getView().findViewById(R.id.et_search) : null;
                        String currentFilter = etSearch != null ? etSearch.getText().toString() : "";
                        TextView tvStat = getView() != null ? getView().findViewById(R.id.tv_stat) : null;
                        filterProps(currentFilter, tvStat);
                        editDialog.dismiss();
                    } else {
                        Toast.makeText(context, "修改失败，可能没有足够的权限", Toast.LENGTH_SHORT).show();
                    }
                    });
                    
                    // 设置删除按钮的点击事件
                    editDialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                        // 二次确认删除
                        new MaterialAlertDialogBuilder(context)
                            .setTitle("确认删除")
                            .setMessage("确定要删除属性 \"" + key + "\" 吗？")
                            .setPositiveButton("删除", (confirmDialog, which) -> {
                            boolean success = false;
                            if (ShizukuShellUtils.isShizukuAvailable()) {
                                // 使用Shizuku删除属性
                                if (currentFilter == R.id.filter_getprop) {
                                    // 对于系统属性，设置为空字符串
                                    success = ShizukuShellUtils.executeShellCommand(context, "setprop", key, "");
                                } else {
                                    String settingsType;
                                    if (currentFilter == R.id.filter_system) {
                                        settingsType = "system";
                                    } else if (currentFilter == R.id.filter_global) {
                                        settingsType = "global";
                                    } else {
                                        settingsType = "secure";
                                    }
                                    // 使用 settings delete 命令
                                    success = ShizukuShellUtils.executeShellCommand(context, "settings", "delete", settingsType, key);
                                }
                            } else {
                                // 使用Android系统API删除属性
                                try {
                                    if (currentFilter == R.id.filter_getprop) {
                                        // 对于系统属性，设置为空字符串
                                        Class<?> sp = Class.forName("android.os.SystemProperties");
                                        java.lang.reflect.Method set = sp.getMethod("set", String.class, String.class);
                                        set.invoke(null, key, "");
                                        success = true;
                                    } else {
                                        // 对于settings，使用Settings API删除（设置为null）
                                        android.content.ContentResolver resolver = context.getContentResolver();
                                        if (currentFilter == R.id.filter_system) {
                                            success = android.provider.Settings.System.putString(resolver, key, null);
                                        } else if (currentFilter == R.id.filter_global) {
                                            success = android.provider.Settings.Global.putString(resolver, key, null);
                                        } else if (currentFilter == R.id.filter_secure) {
                                            success = android.provider.Settings.Secure.putString(resolver, key, null);
                                        }
                                    }
                                } catch (Exception e) {
                                    e.printStackTrace();
                                    Toast.makeText(context, "删除失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                    editDialog.dismiss();
                                    return;
                                }
                            }
                            
                            if (success) {
                                Toast.makeText(context, "删除成功", Toast.LENGTH_SHORT).show();
                                // 刷新属性列表
                                loadAllProperties();
                                // 重新应用过滤器以更新显示的列表
                                EditText etSearch = getView() != null ? getView().findViewById(R.id.et_search) : null;
                                String currentFilter = etSearch != null ? etSearch.getText().toString() : "";
                                TextView tvStat = getView() != null ? getView().findViewById(R.id.tv_stat) : null;
                                filterProps(currentFilter, tvStat);
                                editDialog.dismiss();
                            } else {
                                Toast.makeText(context, "删除失败，可能没有足够的权限", Toast.LENGTH_SHORT).show();
                            }
                        })
                            .setNegativeButton("取消", null)
                            .show();
                    });
                });
                
                editDialog.show();
            });
        }
        
        public void setData(List<Map.Entry<String, String>> d) {
            data = d;
            notifyDataSetChanged();
        }
        
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_all_info, parent, false);
            return new VH(v);
        }
        
        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Map.Entry<String, String> entry = data.get(position);
            holder.tvKey.setText(entry.getKey());
            holder.tvValue.setText(entry.getValue());
            
            // 设置复制按钮点击事件
            holder.btnCopy.setOnClickListener(v -> {
                String text = entry.getKey() + ": " + entry.getValue();
                android.content.ClipboardManager clipboard = (android.content.ClipboardManager) 
                    v.getContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                android.content.ClipData clip = android.content.ClipData.newPlainText("属性", text);
                clipboard.setPrimaryClip(clip);
                Toast.makeText(v.getContext(), "已复制: " + text, Toast.LENGTH_SHORT).show();
            });

            // 设置编辑按钮状态和点击事件
            holder.btnEdit.setEnabled(true);  // 始终启用编辑按钮
            holder.btnEdit.setAlpha(1.0f);    // 始终显示完全不透明
            holder.btnEdit.setOnClickListener(v -> {
                showEditDialog(v.getContext(), entry.getKey(), entry.getValue());
            });
        }
        
        @Override
        public int getItemCount() {
            return data.size();
        }
        
        class VH extends RecyclerView.ViewHolder {
            TextView tvKey, tvValue;
            com.google.android.material.button.MaterialButton btnCopy, btnEdit;
            
            VH(View v) {
                super(v);
                tvKey = v.findViewById(R.id.tv_key);
                tvValue = v.findViewById(R.id.tv_value);
                btnCopy = v.findViewById(R.id.btn_copy);
                btnEdit = v.findViewById(R.id.btn_edit);
            }
        }
    }
} 