package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.util.Log;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NetworkUtils {
    private static final String TAG = "NetworkUtils";
    
    // 默认仓库配置
    private static final Config DEFAULT_CONFIG = new Config(
        "xiaowan12", "v-app-info", "master", "README.md"
    );
    
    // JSON提取策略
    private enum JsonExtractionStrategy {
        CODE_BLOCK("```json\\s*([\\s\\S]*?)```"),
        DIRECT("(\\{[\\s\\S]*\\})");
        
        private final Pattern pattern;
        
        JsonExtractionStrategy(String regex) {
            this.pattern = Pattern.compile(regex);
        }
        
        String extract(String content) {
            Matcher matcher = pattern.matcher(content);
            return matcher.find() ? matcher.group(1).trim() : null;
        }
    }
    
    // 配置类
    public static class Config {
        public final String owner;
        public final String repo;
        public final String branch;
        public final String fileName;
        
        public Config(String owner, String repo, String branch, String fileName) {
            this.owner = owner;
            this.repo = repo;
            this.branch = branch;
            this.fileName = fileName;
        }
    }
    
    // 更新信息
    public static class UpdateInfo {
        public final int versionCode;
        public final String versionName;
        public final String description;
        public final String downloadUrl;
        
        public UpdateInfo(int versionCode, String versionName, String description, String downloadUrl) {
            this.versionCode = versionCode;
            this.versionName = versionName;
            this.description = description;
            this.downloadUrl = downloadUrl;
        }
    }
    
    // 版本信息
    public static class VersionInfo {
        public final String apkNamePrefix;
        public final String versionName;
        public final int versionCode;
        
        public VersionInfo(String apkNamePrefix, String versionName, int versionCode) {
            this.apkNamePrefix = apkNamePrefix;
            this.versionName = versionName;
            this.versionCode = versionCode;
        }
    }
    
    // URL构建器
    public static class UrlBuilder {
        private final Config config;
        
        public UrlBuilder(Config config) {
            this.config = config;
        }
        
        public String buildRawUrl(String path) {
            return String.format("https://gitee.com/%s/%s/raw/%s/%s", 
                config.owner, config.repo, config.branch, path);
        }
        
        public String buildDownloadUrl(VersionInfo versionInfo) {
            try {
                String baseUrl = String.format("https://gitee.com/%s/%s/raw/%s/releases/", 
                    config.owner, config.repo, config.branch);
                
                String fileName = String.format("%s_%s_%d.apk", 
                    versionInfo.apkNamePrefix, versionInfo.versionName, versionInfo.versionCode);
                
                String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8.toString());
                return baseUrl + encodedFileName;
            } catch (Exception e) {
                throw new RuntimeException("构建下载URL失败: " + e.getMessage(), e);
            }
        }
    }

    public static boolean isNetworkAvailable(Context context) {
        ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager != null) {
            NetworkInfo activeNetworkInfo = connectivityManager.getActiveNetworkInfo();
            return activeNetworkInfo != null && activeNetworkInfo.isConnected();
        }
        return false;
    }

    // 主要的更新检查方法
    public static CompletableFuture<UpdateInfo> checkUpdate() {
        return checkUpdate(DEFAULT_CONFIG);
    }

    public static CompletableFuture<UpdateInfo> checkUpdate(String owner, String repo, String branch) {
        return checkUpdate(new Config(owner, repo, branch, "README.md"));
    }
    
    public static CompletableFuture<UpdateInfo> checkUpdate(Config config) {
        return fetchContent(config)
                .thenApply(content -> parseUpdateInfo(content, config))
                .exceptionally(throwable -> {
                    Log.e(TAG, "检查更新失败", throwable);
                    throw new RuntimeException("检查更新失败: " + throwable.getMessage(), throwable);
                });
    }

    // 获取远程内容
    private static CompletableFuture<String> fetchContent(Config config) {
        return CompletableFuture.supplyAsync(() -> {
            UrlBuilder urlBuilder = new UrlBuilder(config);
            String url = urlBuilder.buildRawUrl(config.fileName);
            
            try {
                return downloadContent(url);
            } catch (Exception e) {
                Log.e(TAG, "获取内容失败: " + e.getMessage(), e);
                throw new RuntimeException("获取内容失败: " + e.getMessage(), e);
            }
        });
    }
    
    // 下载内容（使用try-with-resources）
    private static String downloadContent(String urlString) throws IOException {
        URL url = URI.create(urlString).toURL();
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        
        try {
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP请求失败: " + responseCode);
            }
            
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                
                StringBuilder content = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    content.append(line).append("\n");
                }
                return content.toString();
            }
        } finally {
            connection.disconnect();
        }
    }

    // 解析更新信息（使用第三方库优化）
    private static UpdateInfo parseUpdateInfo(String content, Config config) {
        try {
            // 使用CommonMark-java库来处理Markdown解析
            UpdateInfo updateInfo = MarkdownExtractor.extractUpdateInfo(content, config);
            if (updateInfo == null) {
                throw new RuntimeException("无法从Markdown内容中提取更新信息");
            }
            return updateInfo;
            
        } catch (Exception e) {
            Log.e(TAG, "解析更新信息失败，尝试使用备用方法", e);
            
            // 备用方法：使用原来的解析逻辑
            try {
                String jsonContent = extractJson(content);
                JSONObject json = new JSONObject(jsonContent);
                
                String lastUpdate = json.getString("lastUpdate");
                String description = json.getString("description");
                
                VersionInfo versionInfo = parseVersionInfo(lastUpdate);
                UrlBuilder urlBuilder = new UrlBuilder(config);
                String downloadUrl = urlBuilder.buildDownloadUrl(versionInfo);
                
                return new UpdateInfo(versionInfo.versionCode, versionInfo.versionName, description, downloadUrl);
                
            } catch (Exception fallbackException) {
                throw new RuntimeException("解析更新信息失败: " + fallbackException.getMessage(), fallbackException);
            }
        }
    }

    // 提取JSON（使用策略模式）
    private static String extractJson(String content) {
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("内容不能为空");
        }
        
        // 尝试不同的提取策略
        for (JsonExtractionStrategy strategy : JsonExtractionStrategy.values()) {
            String jsonContent = strategy.extract(content);
            if (jsonContent != null && !jsonContent.isEmpty()) {
                Log.d(TAG, "使用策略 " + strategy.name() + " 提取JSON成功");
                return jsonContent;
            }
        }
        
        throw new IllegalArgumentException("无法从内容中提取JSON数据");
    }

    // 解析版本信息
    private static VersionInfo parseVersionInfo(String lastUpdate) {
        if (lastUpdate == null || lastUpdate.trim().isEmpty()) {
            throw new IllegalArgumentException("lastUpdate不能为空");
        }
        
        // 使用正则表达式解析：apkName_versionName_versionCode
        Pattern pattern = Pattern.compile("^(.+?)_([^_]+)_(\\d+)$");
        Matcher matcher = pattern.matcher(lastUpdate);
        
        if (!matcher.matches()) {
            throw new IllegalArgumentException("lastUpdate格式错误，期望格式：apkName_versionName_versionCode");
        }
        
        try {
            String apkNamePrefix = matcher.group(1);
            String versionName = matcher.group(2);
            int versionCode = Integer.parseInt(matcher.group(3));
            
            return new VersionInfo(apkNamePrefix, versionName, versionCode);
            
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("版本号格式错误: " + e.getMessage(), e);
        }
    }

    // 向后兼容的方法
    @Deprecated
    public static CompletableFuture<String> fetchGiteeRawContent(String owner, String repo, String branch, String path) {
        Config config = new Config(owner, repo, branch, path);
        return fetchContent(config);
    }
}