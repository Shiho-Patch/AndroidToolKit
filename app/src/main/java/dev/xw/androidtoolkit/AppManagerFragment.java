package dev.xw.androidtoolkit;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Menu;
import android.view.MenuItem;
import androidx.core.view.MenuCompat;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.LinearLayout;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.util.ArrayList;
import java.util.List;
import android.text.Editable;
import android.text.TextWatcher;
import java.util.Locale;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.appbar.MaterialToolbar;
import dev.xw.androidtoolkit.util.ToastUtils;
import dev.xw.androidtoolkit.model.AppInfo;
import dev.xw.androidtoolkit.adapter.AppListAdapter;
import dev.xw.androidtoolkit.manager.AppStateManager;
import dev.xw.androidtoolkit.manager.AppCloneManager;
import dev.xw.androidtoolkit.manager.AppDataLoader;
import dev.xw.androidtoolkit.manager.AppNetworkManager;

/**
 * 应用管理Fragment
 * 作为协调器管理各个功能模块
 * 
 * 重构说明：
 * - 数据模型：AppInfo 已提取到 dev.xw.androidtoolkit.model.AppInfo
 * - 列表适配器：AppListAdapter 已提取到 dev.xw.androidtoolkit.adapter.AppListAdapter
 * - 状态管理：AppStateManager 处理应用启用/禁用
 * - 双开管理：AppCloneManager 处理应用双开功能
 * - 数据加载：AppDataLoader 处理异步数据加载
 * 
 * 加载进度展示（Material Design 3）：
 * 阶段1：扫描应用（确定模式）
 *   - 显示线性进度条
 *   - 实时更新：N / Total
 *   - 显示百分比：N%
 * 
 * 阶段2：查询网络规则（不确定模式）
 *   - 线性进度条切换为旋转动画
 *   - 隐藏百分比
 *   - 执行 iptables 命令
 * 
 * 阶段3：匹配网络状态（确定模式）
 *   - 切换回确定模式
 *   - 显示匹配进度和百分比
 *   - 每5个应用更新一次
 * 
 * 阶段4：完成
 *   - 显示完成提示
 *   - 显示统计信息
 *   - 延迟后显示列表
 */
public class AppManagerFragment extends Fragment {
    private static final String TAG = "AppManagerFragment";
    
    // 常量定义
    private static final int LIST_TOP_POSITION = 0;
    private static final String INITIAL_PROGRESS_TEXT = "0 / 0";
    private static final String LOADING_TEXT_SCANNING = "正在扫描已安装应用...";
    
    // UI 组件
    private RecyclerView recyclerView;
    private EditText etSearch;
    private AppListAdapter adapter;
    private LinearLayout loadingContainer;
    private TextView tvLoadingText;
    private TextView tvLoadingProgress;
    private TextView tvLoadingPercentage;
    private MaterialToolbar toolbar;
    private com.google.android.material.progressindicator.CircularProgressIndicator circularProgress;
    private com.google.android.material.progressindicator.LinearProgressIndicator linearProgress;
    
    // 数据相关
    private List<AppInfo> allApps = new ArrayList<>();
    private List<AppInfo> filteredApps = new ArrayList<>();
    private boolean isSystemApp = false; // 默认显示用户应用
    private boolean isEnabled = true; // 默认显示已启用应用
    private boolean isDataLoaded = false;
    
    // 管理器
    private AppDataLoader dataLoader;
    private AppStateManager stateManager;
    private AppCloneManager cloneManager;
    private AppNetworkManager networkManager;
    
    // 防抖搜索相关
    private Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;
    private static final long SEARCH_DELAY_MS = 300; // 300ms防抖延迟

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        // 恢复菜单选中状态
        restoreMenuState();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_app_manager, container, false);
        
        // 隐藏底部导航栏
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).hideBottomNavigation();
        }

        // 设置工具栏
        setupToolbar(view);
        
        // 初始化管理器
        initManagers();
        
        // 初始化UI
        initViews(view);
        setupSearch();
        
        // 如果数据已加载，直接显示；否则异步加载
        if (isDataLoaded && !allApps.isEmpty()) {
            filterApps(etSearch.getText().toString());
        } else {
            loadAppsAsync();
        }
        
        return view;
    }
    
    /**
     * 恢复菜单选中状态
     */
    private void restoreMenuState() {
        Menu menu = toolbar.getMenu();
        if (menu != null) {
            MenuItem userAppsItem = menu.findItem(R.id.filter_user_apps);
            MenuItem systemAppsItem = menu.findItem(R.id.filter_system_apps);
            MenuItem enabledItem = menu.findItem(R.id.filter_enabled);
            MenuItem disabledItem = menu.findItem(R.id.filter_disabled);
            
            if (userAppsItem != null && systemAppsItem != null) {
                userAppsItem.setChecked(true);
            }
            
            if (enabledItem != null && disabledItem != null) {
                enabledItem.setChecked(true);
            }
        }
    }
    
    /**
     * 设置工具栏
     * @param view 根视图
     */
    private void setupToolbar(View view) {
        toolbar = view.findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showBottomNavigation();
            }
            Navigation.findNavController(v).navigateUp();
        });
        
        // 启用菜单组之间的分割线
        MenuCompat.setGroupDividerEnabled(toolbar.getMenu(), true);
        
        // 设置菜单点击监听
        toolbar.setOnMenuItemClickListener(this::handleMenuItemClick);
    }
    
    /**
     * 处理菜单项点击
     * @param item 菜单项
     * @return 是否处理了点击事件
     */
    private boolean handleMenuItemClick(MenuItem item) {
        int itemId = item.getItemId();
        boolean needRefresh = false;
        
        // 双开设置按钮
        if (itemId == R.id.action_clone_settings) {
            CloneUserSettingsDialogFragment dialog = CloneUserSettingsDialogFragment.newInstance();
            dialog.show(getChildFragmentManager(), "CloneUserSettingsDialog");
            return true;
        }
        
        // 应用类型组
        if (itemId == R.id.filter_user_apps) {
            if (isSystemApp) {
                isSystemApp = false;
                needRefresh = true;
            }
            item.setChecked(true);
        } else if (itemId == R.id.filter_system_apps) {
            if (!isSystemApp) {
                isSystemApp = true;
                needRefresh = true;
            }
            item.setChecked(true);
        }
        // 应用状态组
        else if (itemId == R.id.filter_enabled) {
            if (!isEnabled) {
                isEnabled = true;
                needRefresh = true;
            }
            item.setChecked(true);
        } else if (itemId == R.id.filter_disabled) {
            if (isEnabled) {
                isEnabled = false;
                needRefresh = true;
            }
            item.setChecked(true);
        }
        
        if (needRefresh) {
            filterApps(etSearch.getText().toString());
            recyclerView.scrollToPosition(LIST_TOP_POSITION);
        }
        return true;
    }
    
    /**
     * 初始化管理器
     */
    private void initManagers() {
        dataLoader = new AppDataLoader(requireContext());
        stateManager = new AppStateManager(requireContext(), this);
        cloneManager = new AppCloneManager(requireContext(), this);
        networkManager = new AppNetworkManager(requireContext(), this);
    }

    /**
     * 初始化UI组件
     * @param view 根视图
     */
    private void initViews(View view) {
        recyclerView = view.findViewById(R.id.rv_app_list);
        etSearch = view.findViewById(R.id.et_search);
        loadingContainer = view.findViewById(R.id.loading_container);
        tvLoadingText = view.findViewById(R.id.tv_loading_text);
        tvLoadingProgress = view.findViewById(R.id.tv_loading_progress);
        tvLoadingPercentage = view.findViewById(R.id.tv_loading_percentage);
        circularProgress = view.findViewById(R.id.circular_progress);
        linearProgress = view.findViewById(R.id.linear_progress);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new AppListAdapter(requireContext(), createAppActionListener());
        recyclerView.setAdapter(adapter);

        // 设置FAB重置按钮点击事件
        setupFabResetButton(view);
    }
    
    /**
     * 创建应用操作监听器
     * @return AppListAdapter.OnAppActionListener
     */
    private AppListAdapter.OnAppActionListener createAppActionListener() {
        return new AppListAdapter.OnAppActionListener() {
            @Override
            public void onToggleAppState(AppInfo appInfo, MaterialButton button) {
                stateManager.toggleAppState(appInfo, button, new AppStateManager.OnStateChangeListener() {
                    @Override
                    public void onStateChanged(AppInfo appInfo, boolean newState) {
                        // 重新过滤列表以反映状态变化
                        filterApps(etSearch.getText().toString());
                    }
                    
                    @Override
                    public void onStateChangeFailed(AppInfo appInfo, String error) {
                        // 错误处理已在StateManager中完成
                    }
                });
            }
            
            @Override
            public void onCloneApp(AppInfo appInfo, MaterialButton button) {
                cloneManager.cloneApp(appInfo, button, new AppCloneManager.OnCloneListener() {
                    @Override
                    public void onCloneSuccess(AppInfo appInfo) {
                        // 双开成功，无需额外处理
                    }
                    
                    @Override
                    public void onCloneFailed(AppInfo appInfo, String error) {
                        // 错误处理已在CloneManager中完成
                    }
                    
                    @Override
                    public void onHideCloneButton(AppInfo appInfo) {
                        // 通知适配器更新
                        adapter.notifyDataSetChanged();
                    }
                });
            }
            
            @Override
            public void onToggleNetworkState(AppInfo appInfo, MaterialButton button) {
                networkManager.toggleNetworkState(appInfo, button, new AppNetworkManager.OnNetworkStateChangeListener() {
                    @Override
                    public void onNetworkStateChanged(AppInfo appInfo, boolean isBlocked) {
                        // 更新AppInfo对象中的状态
                        appInfo.isNetworkBlocked = isBlocked;
                        Log.i(TAG, "应用 " + appInfo.packageName + " 网络状态已更新: " + 
                            (isBlocked ? "已禁用" : "已允许"));
                    }
                    
                    @Override
                    public void onNetworkStateChangeFailed(AppInfo appInfo, String error) {
                        // 错误处理已在NetworkManager中完成
                        Log.e(TAG, "应用 " + appInfo.packageName + " 网络状态更新失败: " + error);
                    }
                });
            }
            
            @Override
            public void onUpdateAppStateButton(MaterialButton button, boolean isEnabled) {
                stateManager.updateAppStateButton(button, isEnabled);
            }
            
            @Override
            public void onUpdateNetworkButton(MaterialButton button, boolean isBlocked) {
                networkManager.updateNetworkButton(button, isBlocked);
            }
            
            @Override
            public void onShowToast(String message) {
                showToast(message);
            }
        };
    }
    
    /**
     * 设置FAB重置按钮
     * @param view 根视图
     */
    private void setupFabResetButton(View view) {
        FloatingActionButton btnReset = view.findViewById(R.id.btn_reset);
        if (btnReset != null) {
            btnReset.setOnClickListener(v -> {
                // 清空搜索框
                etSearch.setText("");
                
                // 重置过滤条件到默认状态（用户应用 + 已启用）
                boolean needRefresh = false;
                if (isSystemApp) {
                    isSystemApp = false;
                    needRefresh = true;
                }
                if (!isEnabled) {
                    isEnabled = true;
                    needRefresh = true;
                }
                
                // 更新菜单选中状态
                if (needRefresh) {
                    Menu menu = toolbar.getMenu();
                    if (menu != null) {
                        MenuItem userAppsItem = menu.findItem(R.id.filter_user_apps);
                        MenuItem enabledItem = menu.findItem(R.id.filter_enabled);
                        if (userAppsItem != null) {
                            userAppsItem.setChecked(true);
                        }
                        if (enabledItem != null) {
                            enabledItem.setChecked(true);
                        }
                    }
                }
                
                // 刷新列表并滚动到顶部
                filterApps("");
                recyclerView.scrollToPosition(LIST_TOP_POSITION);
            });
        }
    }

    /**
     * 设置搜索监听（带防抖功能）
     */
    private void setupSearch() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                // 移除之前的搜索任务
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }
                
                // 创建新的搜索任务
                searchRunnable = () -> {
                    filterApps(s.toString());
                    recyclerView.scrollToPosition(LIST_TOP_POSITION);
                };
                
                // 延迟执行搜索
                searchHandler.postDelayed(searchRunnable, SEARCH_DELAY_MS);
            }
        });
    }

    /**
     * 异步加载应用列表
     */
    private void loadAppsAsync() {
        if (dataLoader.isLoading()) {
            Log.w(TAG, "数据正在加载中，忽略重复请求");
            return;
        }
        
        dataLoader.loadAppsAsync(createDataLoadListener());
    }
    
    /**
     * 创建数据加载监听器
     * @return AppDataLoader.OnDataLoadListener
     */
    private AppDataLoader.OnDataLoadListener createDataLoadListener() {
        return new AppDataLoader.OnDataLoadListener() {
            @Override
            public void onLoadStart() {
                showLoading(true);
                // 显示线性进度条，准备开始扫描
                showLinearProgress(true);
                // 不在这里设置状态文本，由 onStatusUpdate 统一控制
                if (tvLoadingProgress != null) {
                    tvLoadingProgress.setText("0 / 0");
                    tvLoadingProgress.setVisibility(View.VISIBLE);
                }
                if (tvLoadingPercentage != null) {
                    tvLoadingPercentage.setText("0%");
                    tvLoadingPercentage.setVisibility(View.VISIBLE);
                }
            }
            
            @Override
            public void onProgressUpdate(int current, int total) {
                // 只更新进度数字，不覆盖状态文本
                if (total > 0) {
                    if (tvLoadingProgress != null) {
                        tvLoadingProgress.setText(current + " / " + total);
                    }
                    if (linearProgress != null) {
                        linearProgress.setMax(total);
                        linearProgress.setProgress(current);
                    }
                    if (tvLoadingPercentage != null) {
                        int percentage = (int) ((current * 100.0) / total);
                        tvLoadingPercentage.setText(percentage + "%");
                    }
                }
            }
            
            @Override
            public void onStatusUpdate(String statusText) {
                // 更新状态文本但保持进度条
                Log.d(TAG, "onStatusUpdate: " + statusText);
                if (tvLoadingText != null) {
                    tvLoadingText.setText(statusText);
                }
            }
            
            @Override
            public void onFirstPhaseComplete(List<AppInfo> appList, long loadTime) {
                allApps.clear();
                allApps.addAll(appList);
                isDataLoaded = true;
                
                Log.d(TAG, "第一阶段加载完成，耗时: " + loadTime + "ms");
                
                // 显示扫描完成
                int totalApps = appList.size();
                updateLoadingStatusWithProgress("扫描完成", totalApps, totalApps);
                
                // 延迟一下让用户看到扫描完成提示
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    // 先批量预加载网络状态，然后再显示列表（避免闪烁）
                    preloadNetworkStatesBeforeDisplay();
                }, 300);
            }
            
            @Override
            public void onLoadComplete(List<AppInfo> appList, long totalLoadTime) {
                // 更新额外信息并刷新显示
                adapter.notifyDataSetChanged();
                Log.d(TAG, "全部加载完成，总耗时: " + totalLoadTime + "ms");
            }
            
            @Override
            public void onLoadError(String error) {
                showLoading(false);
                showLinearProgress(false);
                showToast(error);
            }
        };
    }

    /**
     * 显示/隐藏加载界面
     * @param show 是否显示
     */
    private void showLoading(boolean show) {
        if (show) {
            loadingContainer.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            loadingContainer.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("isDataLoaded", isDataLoaded);
        outState.putBoolean("isSystemApp", isSystemApp);
        outState.putBoolean("isEnabled", isEnabled);
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        if (savedInstanceState != null) {
            isDataLoaded = savedInstanceState.getBoolean("isDataLoaded", false);
            isSystemApp = savedInstanceState.getBoolean("isSystemApp", false);
            isEnabled = savedInstanceState.getBoolean("isEnabled", true);
        }
        // 恢复后刷新UI
        if (isDataLoaded && !allApps.isEmpty()) {
            filterApps(etSearch.getText().toString());
            showLoading(false);
        } else {
            loadAppsAsync();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        // 返回时如已加载，确保UI恢复
        if (isDataLoaded && !allApps.isEmpty()) {
            showLoading(false);
            filterApps(etSearch.getText().toString());
        }
    }

    /**
     * 根据关键词和过滤条件筛选应用列表
     * @param keyword 搜索关键词，匹配应用名或包名
     */
    private void filterApps(String keyword) {
        if (allApps == null) return;
        
        filteredApps.clear();
        keyword = keyword.toLowerCase().trim();
        
        for (AppInfo app : allApps) {
            // 应用类型过滤
            if (app.isSystemApp != isSystemApp) continue;
            
            // 应用状态过滤
            if (app.isEnabled != isEnabled) continue;
            
            // 关键词过滤
            if (keyword.isEmpty() ||
                app.appName.toLowerCase().contains(keyword) ||
                app.packageName.toLowerCase().contains(keyword)) {
                filteredApps.add(app);
            }
        }
        
        // 更新列表
        adapter.setData(filteredApps);
        adapter.notifyDataSetChanged();
        
        // 移除了搜索结果提示，提升用户体验
        
        // 更新UI可见性
        showLoading(false);
    }
    
    /**
     * 显示Toast消息的便捷方法
     * @param msg 要显示的消息
     */
    private void showToast(String msg) {
        ToastUtils.showShort(getContext(), msg);
    }
    
    /**
     * 在显示列表前批量预加载所有应用的网络状态
     * 一次性查询所有 iptables 规则，避免多次执行 su 命令
     * 在后台线程执行，完成后再显示列表，避免闪烁
     */
    private void preloadNetworkStatesBeforeDisplay() {
        if (allApps == null || allApps.isEmpty()) {
            // 如果没有应用，直接显示
            showLinearProgress(false);
            filterApps(etSearch.getText().toString());
            return;
        }
        
        // 更新加载提示（线性进度条已在扫描阶段显示，这里保持显示）
        updateLoadingStatus("正在查询网络状态...", "", false);
        
        new Thread(() -> {
            try {
                long startTime = System.currentTimeMillis();
                
                // 显示查询进度（切换为不确定模式）
                switchToIndeterminateMode();
                updateLoadingStatus("正在查询网络规则...", "执行 iptables 命令", true);
                
                // 一次性查询所有被禁网的 UID
                java.util.Set<Integer> blockedUids = dev.xw.androidtoolkit.util.NetworkPolicyUtils.getAllBlockedUids(requireContext());
                
                // 切换回确定模式，开始匹配应用状态
                int totalApps = allApps.size();
                switchToDeterminateMode();
                updateLoadingStatusWithProgress("正在匹配网络状态...", 0, totalApps);
                
                // 遍历所有应用，根据 UID 匹配设置状态
                int count = 0;
                for (AppInfo app : allApps) {
                    try {
                        if (app.applicationInfo != null) {
                            int uid = app.applicationInfo.uid;
                            boolean isBlocked = blockedUids.contains(uid);
                            app.isNetworkBlocked = isBlocked;
                            
                            // 同时更新缓存，避免后续单个查询
                            dev.xw.androidtoolkit.util.NetworkPolicyUtils.updateCache(
                                requireContext(), app.packageName, isBlocked);
                            count++;
                            
                            // 每处理5个应用或到达最后一个，更新一次进度
                            if (count % 5 == 0 || count == totalApps) {
                                final int currentCount = count;
                                updateLoadingStatusWithProgress("正在匹配应用状态...", currentCount, totalApps);
                            }
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "设置网络状态失败: " + app.packageName, e);
                    }
                }
                
                long duration = System.currentTimeMillis() - startTime;
                Log.i(TAG, "网络状态批量加载完成: " + count + "个应用, 耗时: " + duration + "ms, 其中 " + blockedUids.size() + " 个被禁网");
                
                // 显示完成提示
                String summaryText = blockedUids.size() > 0 ? 
                    "共 " + blockedUids.size() + " 个应用被禁网" : 
                    "所有应用均可联网";
                updateLoadingStatusWithProgress("加载完成", totalApps, totalApps);
                updateLoadingStatus(summaryText, "", false);
                
                // 短暂延迟后显示列表，让用户看到完成提示
                Thread.sleep(400);
                
                // 在UI线程显示列表（状态已准确，无需刷新，不会闪烁）
                if (getActivity() != null) {
                    requireActivity().runOnUiThread(() -> {
                        showLinearProgress(false);
                        filterApps(etSearch.getText().toString());
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "批量预加载网络状态异常", e);
                // 即使失败也要显示列表
                if (getActivity() != null) {
                    requireActivity().runOnUiThread(() -> {
                        showLinearProgress(false);
                        filterApps(etSearch.getText().toString());
                    });
                }
            }
        }).start();
    }
    
    /**
     * 更新加载状态显示
     * @param text 主要文本
     * @param progress 进度文本
     * @param showProgress 是否显示进度文本
     */
    private void updateLoadingStatus(String text, String progress, boolean showProgress) {
        if (getActivity() != null) {
            requireActivity().runOnUiThread(() -> {
                if (tvLoadingText != null) {
                    tvLoadingText.setText(text);
                }
                if (tvLoadingProgress != null) {
                    tvLoadingProgress.setText(progress);
                    tvLoadingProgress.setVisibility(showProgress ? View.VISIBLE : View.GONE);
                }
            });
        }
    }
    
    /**
     * 更新加载状态并显示线性进度条
     * @param text 主要文本
     * @param current 当前进度
     * @param total 总进度
     */
    private void updateLoadingStatusWithProgress(String text, int current, int total) {
        if (getActivity() != null) {
            requireActivity().runOnUiThread(() -> {
                if (tvLoadingText != null) {
                    tvLoadingText.setText(text);
                }
                if (tvLoadingProgress != null) {
                    tvLoadingProgress.setText(current + " / " + total);
                    tvLoadingProgress.setVisibility(View.VISIBLE);
                }
                if (linearProgress != null && total > 0) {
                    linearProgress.setMax(total);
                    linearProgress.setProgress(current);
                }
                if (tvLoadingPercentage != null && total > 0) {
                    int percentage = (int) ((current * 100.0) / total);
                    tvLoadingPercentage.setText(percentage + "%");
                    tvLoadingPercentage.setVisibility(View.VISIBLE);
                }
            });
        }
    }
    
    /**
     * 显示/隐藏线性进度条
     * @param show 是否显示
     */
    private void showLinearProgress(boolean show) {
        if (getActivity() != null) {
            requireActivity().runOnUiThread(() -> {
                if (linearProgress != null) {
                    linearProgress.setVisibility(show ? View.VISIBLE : View.GONE);
                    if (show) {
                        linearProgress.setProgress(0);
                        linearProgress.setIndeterminate(false);
                    }
                }
                if (tvLoadingPercentage != null) {
                    tvLoadingPercentage.setVisibility(show ? View.VISIBLE : View.GONE);
                    if (show) {
                        tvLoadingPercentage.setText("0%");
                    }
                }
                if (circularProgress != null) {
                    // 显示线性进度条时，圆形进度条改为确定模式
                    circularProgress.setIndeterminate(!show);
                }
            });
        }
    }
    
    /**
     * 切换到不确定模式（旋转动画）
     * 用于执行 iptables 命令等不确定时长的操作
     */
    private void switchToIndeterminateMode() {
        if (getActivity() != null) {
            requireActivity().runOnUiThread(() -> {
                if (linearProgress != null) {
                    linearProgress.setIndeterminate(true);
                }
                if (tvLoadingPercentage != null) {
                    tvLoadingPercentage.setVisibility(View.GONE);
                }
            });
        }
    }
    
    /**
     * 切换到确定模式（显示具体进度）
     * 用于可以计算百分比的操作
     */
    private void switchToDeterminateMode() {
        if (getActivity() != null) {
            requireActivity().runOnUiThread(() -> {
                if (linearProgress != null) {
                    linearProgress.setIndeterminate(false);
                    linearProgress.setProgress(0);
                }
                if (tvLoadingPercentage != null) {
                    tvLoadingPercentage.setVisibility(View.VISIBLE);
                    tvLoadingPercentage.setText("0%");
                }
            });
        }
    }

    /**
     * 更新加载进度显示
     * @param current 当前进度
     * @param total 总数
     */
    private void updateLoadingProgress(int current, int total) {
        if (tvLoadingProgress != null) {
            tvLoadingProgress.setText(String.format(Locale.getDefault(), "%d / %d", current, total));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).showBottomNavigation();
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        // 清理管理器资源
        if (dataLoader != null) {
            dataLoader.destroy();
        }
    }
}