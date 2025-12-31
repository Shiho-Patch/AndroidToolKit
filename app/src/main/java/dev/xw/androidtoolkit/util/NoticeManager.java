package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.fragment.app.FragmentActivity;
import dev.xw.androidtoolkit.NoticeDialogFragment;
import org.json.JSONObject;
import java.util.concurrent.CompletableFuture;

/**
 * 通知管理器
 * 负责应用启动时获取并显示来自远程服务器的通知信息
 * 支持避免重复显示相同通知的功能
 */
public class NoticeManager {
    private static final String TAG = "NoticeManager";
    private static final String PREFS_NAME = "notice_prefs";
    private static final String KEY_LAST_NOTICE_HASH = "last_notice_hash";
    
    // 默认的仓库配置，与更新功能保持一致
    private static final NetworkUtils.Config DEFAULT_CONFIG = new NetworkUtils.Config(
        "xiaowan12", "v-app-info", "master", "README.md"
    );
    
    private static NoticeManager instance;
    private final Context context;
    private final SharedPreferences preferences;
    
    // 会话级别的检查标记，防止同一次应用启动中重复检查
    private static boolean hasCheckedInCurrentSession = false;
    
    private NoticeManager(Context context) {
        this.context = context.getApplicationContext();
        this.preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
    
    /**
     * 获取单例实例
     */
    public static synchronized NoticeManager getInstance(Context context) {
        if (instance == null) {
            instance = new NoticeManager(context);
        }
        return instance;
    }
    
    /**
     * 检查是否应该进行通知检查
     * 检查当前会话中尚未检查过
     */
    public boolean shouldCheckForNotice() {
        if (hasCheckedInCurrentSession) {
            Log.d(TAG, "当前会话已检查过通知，跳过重复检查");
            return false;
        }
        
        Log.d(TAG, "开始检查通知");
        return true;
    }
    
    /**
     * 执行通知检查
     * 在应用启动时调用，获取远程通知并判断是否需要显示
     */
    public void performNoticeCheck(FragmentActivity activity) {
        if (!shouldCheckForNotice()) {
            return;
        }
        
        if (!NetworkUtils.isNetworkAvailable(context)) {
            Log.d(TAG, "网络不可用，跳过通知检查");
            return;
        }
        
        Log.d(TAG, "开始检查通知...");
        
        // 标记当前会话已经检查过通知
        hasCheckedInCurrentSession = true;
        
        fetchNoticeFromRemote()
            .thenAccept(noticeContent -> {
                // 检查Activity是否仍然有效且未销毁
                if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                    activity.runOnUiThread(() -> {
                        // 再次检查Activity状态，因为UI线程切换可能有延迟
                        if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                            if (noticeContent != null && !noticeContent.trim().isEmpty()) {
                                // 检查是否是新通知（基于内容hash）
                                if (isNewNotice(noticeContent)) {
                                    Log.d(TAG, "发现新通知，准备显示");
                                    showNoticeDialog(activity, noticeContent);
                                    // 保存这次通知的hash，避免重复显示
                                    saveNoticeHash(noticeContent);
                                } else {
                                    Log.d(TAG, "通知内容未变更，跳过显示");
                                }
                            } else {
                                Log.d(TAG, "没有通知内容");
                            }
                        }
                    });
                }
            })
            .exceptionally(throwable -> {
                Log.e(TAG, "检查通知失败", throwable);
                return null;
            });
    }
    
    /**
     * 从远程获取通知内容
     * @return CompletableFuture包装的通知内容字符串
     */
    private CompletableFuture<String> fetchNoticeFromRemote() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                // 使用NetworkUtils获取远程README.md内容
                CompletableFuture<String> contentFuture = NetworkUtils.fetchGiteeRawContent(
                    DEFAULT_CONFIG.owner, DEFAULT_CONFIG.repo, DEFAULT_CONFIG.branch, DEFAULT_CONFIG.fileName
                );
                
                // 等待网络请求完成（设置超时时间）
                String markdownContent = contentFuture.get(30, java.util.concurrent.TimeUnit.SECONDS);
                
                if (markdownContent == null || markdownContent.trim().isEmpty()) {
                    Log.w(TAG, "获取到的README.md内容为空");
                    return null;
                }
                
                Log.d(TAG, "成功获取远程README.md，开始解析通知内容");
                
                // 使用MarkdownExtractor解析JSON中的notice字段
                return extractNoticeFromMarkdown(markdownContent);
                
            } catch (Exception e) {
                Log.e(TAG, "获取通知内容失败: " + e.getMessage(), e);
                return null;
            }
        });
    }
    
    /**
     * 从Markdown内容中提取notice字段
     * @param markdownContent Markdown文档内容
     * @return 通知内容，如果没有则返回null
     */
    private String extractNoticeFromMarkdown(String markdownContent) {
        try {
            // 使用MarkdownExtractor提取JSON数据
            String jsonContent = MarkdownExtractor.extractJson(markdownContent);
            if (jsonContent == null) {
                Log.w(TAG, "无法从Markdown中提取JSON数据");
                return null;
            }
            
            // 解析JSON获取notice字段
            JSONObject json = new JSONObject(jsonContent);
            if (json.has("notice")) {
                String notice = json.getString("notice");
                Log.d(TAG, "成功提取通知内容: " + notice);
                return notice;
            } else {
                Log.d(TAG, "JSON中没有notice字段");
                return null;
            }
            
        } catch (Exception e) {
            Log.e(TAG, "解析通知内容失败: " + e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * 检查是否是新通知
     * 通过比较通知内容的hash值来判断
     */
    private boolean isNewNotice(String noticeContent) {
        if (noticeContent == null || noticeContent.trim().isEmpty()) {
            return false;
        }
        
        String currentHash = generateHash(noticeContent);
        String lastHash = preferences.getString(KEY_LAST_NOTICE_HASH, "");
        
        boolean isNew = !currentHash.equals(lastHash);
        Log.d(TAG, "通知内容hash - 当前: " + currentHash + ", 上次: " + lastHash + ", 是否新通知: " + isNew);
        
        return isNew;
    }
    
    /**
     * 保存通知内容的hash值
     */
    private void saveNoticeHash(String noticeContent) {
        if (noticeContent != null && !noticeContent.trim().isEmpty()) {
            String hash = generateHash(noticeContent);
            preferences.edit()
                    .putString(KEY_LAST_NOTICE_HASH, hash)
                    .apply();
            Log.d(TAG, "保存通知hash: " + hash);
        }
    }
    
    /**
     * 生成内容的简单hash值
     */
    private String generateHash(String content) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("MD5");
            byte[] bytes = md.digest(content.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            Log.w(TAG, "生成hash失败，使用hashCode: " + e.getMessage());
            // 备用方案：使用Java的hashCode
            return String.valueOf(content.hashCode());
        }
    }
    
    /**
     * 显示通知弹窗
     */
    private void showNoticeDialog(FragmentActivity activity, String noticeContent) {
        try {
            NoticeDialogFragment.newInstance(noticeContent)
                    .show(activity.getSupportFragmentManager(), "notice_dialog");
            Log.d(TAG, "通知弹窗已显示");
        } catch (Exception e) {
            Log.e(TAG, "显示通知弹窗失败", e);
        }
    }
    
    /**
     * 重置会话检查标记（用于测试或特殊情况）
     */
    public static void resetSessionFlag() {
        hasCheckedInCurrentSession = false;
        Log.d(TAG, "重置会话检查标记");
    }
    
    /**
     * 清除保存的通知hash（用于测试）
     */
    public void clearNoticeHistory() {
        preferences.edit()
                .remove(KEY_LAST_NOTICE_HASH)
                .apply();
        Log.d(TAG, "清除通知历史");
    }
}
