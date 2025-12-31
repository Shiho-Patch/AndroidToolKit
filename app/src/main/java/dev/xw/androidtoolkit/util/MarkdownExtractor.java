package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.util.Log;
import org.commonmark.node.*;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.text.TextContentRenderer;
import org.json.JSONObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 使用CommonMark-java库处理Markdown文档的工具类
 * 支持提取JSON数据、更新日志等功能
 */
public class MarkdownExtractor {
    private static final String TAG = "MarkdownExtractor";
    
    /**
     * 从Markdown内容中提取JSON数据
     * @param markdownContent Markdown文档内容
     * @return 提取的JSON字符串，如果没有找到则返回null
     */
    public static String extractJson(String markdownContent) {
        if (markdownContent == null || markdownContent.trim().isEmpty()) {
            Log.w(TAG, "Markdown内容为空");
            return null;
        }
        
        try {
            Parser parser = Parser.builder().build();
            Node document = parser.parse(markdownContent);
            
            // 使用访问者模式查找JSON代码块
            JsonExtractorVisitor visitor = new JsonExtractorVisitor();
            document.accept(visitor);
            
            String jsonContent = visitor.getJsonContent();
            if (jsonContent != null) {
                Log.d(TAG, "成功提取JSON内容");
                return jsonContent;
            }
            
            Log.w(TAG, "未找到JSON代码块");
            return null;
            
        } catch (Exception e) {
            Log.e(TAG, "解析Markdown失败: " + e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * 从Markdown内容中提取更新信息
     * @param markdownContent Markdown文档内容
     * @return UpdateInfo对象，解析失败返回null
     */
    public static NetworkUtils.UpdateInfo extractUpdateInfo(String markdownContent, NetworkUtils.Config config) {
        try {
            String jsonContent = extractJson(markdownContent);
            if (jsonContent == null) {
                throw new RuntimeException("无法从Markdown中提取JSON数据");
            }
            
            JSONObject json = new JSONObject(jsonContent);
            String lastUpdate = json.getString("lastUpdate");
            String description = json.getString("description");
            
            // 解析版本信息
            NetworkUtils.VersionInfo versionInfo = parseVersionInfo(lastUpdate);
            
            // 构建下载URL
            NetworkUtils.UrlBuilder urlBuilder = new NetworkUtils.UrlBuilder(config);
            String downloadUrl = urlBuilder.buildDownloadUrl(versionInfo);
            
            return new NetworkUtils.UpdateInfo(
                versionInfo.versionCode,
                versionInfo.versionName,
                description,
                downloadUrl
            );
            
        } catch (Exception e) {
            Log.e(TAG, "提取更新信息失败: " + e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * 解析版本信息字符串
     * @param lastUpdate 格式：apkName_versionName_versionCode
     * @return VersionInfo对象
     */
    private static NetworkUtils.VersionInfo parseVersionInfo(String lastUpdate) {
        if (lastUpdate == null || lastUpdate.trim().isEmpty()) {
            throw new IllegalArgumentException("lastUpdate不能为空");
        }
        
        String[] parts = lastUpdate.split("_");
        if (parts.length < 3) {
            throw new IllegalArgumentException("lastUpdate格式错误，期望格式：apkName_versionName_versionCode");
        }
        
        try {
            // 重新组装，支持APK名称中包含下划线的情况
            String apkNamePrefix = String.join("_", java.util.Arrays.copyOfRange(parts, 0, parts.length - 2));
            String versionName = parts[parts.length - 2];
            int versionCode = Integer.parseInt(parts[parts.length - 1]);
            
            return new NetworkUtils.VersionInfo(apkNamePrefix, versionName, versionCode);
            
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("版本号格式错误: " + e.getMessage(), e);
        }
    }
    
    /**
     * 访问者类，用于遍历Markdown节点并提取JSON代码块
     */
    private static class JsonExtractorVisitor extends AbstractVisitor {
        private String jsonContent = null;
        
        @Override
        public void visit(FencedCodeBlock fencedCodeBlock) {
            // 检查是否是JSON代码块
            String info = fencedCodeBlock.getInfo();
            if ("json".equals(info)) {
                jsonContent = fencedCodeBlock.getLiteral().trim();
                Log.d(TAG, "找到JSON代码块");
                return; // 找到第一个就返回
            }
            super.visit(fencedCodeBlock);
        }
        
        @Override
        public void visit(IndentedCodeBlock indentedCodeBlock) {
            // 如果还没找到JSON，尝试从缩进代码块中提取
            if (jsonContent == null) {
                String content = indentedCodeBlock.getLiteral().trim();
                if (isValidJson(content)) {
                    jsonContent = content;
                    Log.d(TAG, "从缩进代码块中找到JSON");
                }
            }
            super.visit(indentedCodeBlock);
        }
        
        public String getJsonContent() {
            return jsonContent;
        }
        
        /**
         * 简单检查字符串是否可能是JSON
         */
        private boolean isValidJson(String content) {
            return content.startsWith("{") && content.endsWith("}");
        }
    }
    
    // ===== 更新日志相关功能 =====
    

    
    /**
     * 从网络获取README.md文件的更新日志部分
     * 纯网络获取，不使用本地备用方案
     * @param context 上下文（保留参数以保持API兼容性）
     * @return 更新日志内容
     */
    public static String getChangelogFromProjectRoot(Context context) {
        // 仅从网络获取（同步方式，在后台线程中调用）
        try {
            String networkChangelog = getChangelogFromNetwork();
            if (networkChangelog != null && !networkChangelog.trim().isEmpty()) {
                Log.d(TAG, "成功从网络获取更新日志");
                return networkChangelog;
            }
        } catch (Exception e) {
            Log.e(TAG, "从网络获取更新日志失败: " + e.getMessage());
        }
        
        // 网络获取失败，返回错误消息
        return getNetworkFailureMessage();
    }
    
    /**
     * 异步从网络获取更新日志
     * @return CompletableFuture包装的更新日志内容
     */
    public static CompletableFuture<String> getChangelogFromNetworkAsync() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return getChangelogFromNetwork();
            } catch (Exception e) {
                Log.e(TAG, "异步获取网络更新日志失败", e);
                return getNetworkFailureMessage();
            }
        });
    }
    
    /**
     * 从网络获取README.md中的更新日志（同步方法）
     * @return 更新日志内容
     * @throws Exception 网络请求或解析失败时抛出异常
     */
    private static String getChangelogFromNetwork() throws Exception {
        // 使用NetworkUtils获取远程README.md内容
        CompletableFuture<String> contentFuture = NetworkUtils.fetchGiteeRawContent(
            "xiaowan12", "v-app-info", "master", "README.md"
        );
        
        // 等待网络请求完成（设置超时时间）
        String markdownContent = contentFuture.get(30, java.util.concurrent.TimeUnit.SECONDS);
        
        if (markdownContent == null || markdownContent.trim().isEmpty()) {
            throw new IOException("获取到的README.md内容为空");
        }
        
        Log.d(TAG, "成功获取远程README.md，长度: " + markdownContent.length());
        
        // 使用CommonMark解析更新日志章节
        return extractChangelogSection(markdownContent);
    }
    
    /**
     * 使用CommonMark解析器提取更新日志章节
     * @param markdownContent 完整的Markdown内容
     * @return 更新日志章节内容
     * @throws Exception 解析失败时抛出异常
     */
    private static String extractChangelogSection(String markdownContent) throws Exception {
        Parser parser = Parser.builder().build();
        Node document = parser.parse(markdownContent);
        
        ChangelogExtractorVisitor visitor = new ChangelogExtractorVisitor();
        document.accept(visitor);
        
        String changelog = visitor.getChangelogContent();
        if (changelog == null || changelog.trim().isEmpty()) {
            throw new Exception("未找到更新日志章节或章节为空");
        }
        
        return changelog;
    }
    
    /**
     * 将Markdown文本转换为适合在TextView中显示的格式
     * @param markdown 原始Markdown文本
     * @return 格式化后的文本
     */
    public static String formatMarkdownForDisplay(String markdown) {
        if (markdown == null || markdown.isEmpty()) {
            return "";
        }
        
        return markdown
                // 移除过多的换行符
                .replaceAll("\n{3,}", "\n\n")
                // 标题格式化 - 直接显示，不添加符号
                .replaceAll("### ([^\n]+)", "$1")
                .replaceAll("## ([^\n]+)", "$1")
                // 列表项格式化 - 简单的圆点格式
                .replaceAll("(?m)^- (.+)", "• $1")
                // 在版本标题前添加空行分隔（除了第一个版本）
                .replaceAll("(?m)\n(v\\d+\\.\\d+\\.\\d+)", "\n\n$1")
                // 移除开头可能的多余空行
                .replaceAll("^\\n+", "")
                // 移除空的标题行
                .replaceAll("\n\n\n", "\n\n")
                .trim();
    }
    

    
    /**
     * 获取网络失败时的提示消息
     */
    public static String getNetworkFailureMessage() {
        return "## 更新日志\n\n无法从远程仓库获取最新更新日志。\n\n请检查以下事项：\n- 网络连接是否正常\n- 是否能访问Gitee\n\n您也可以访问项目仓库查看最新更新日志：\nhttps://gitee.com/xiaowan12/v-app-info";
    }
    
    /**
     * 解析更新日志为简单的版本列表（不做复杂分类）
     * @param changelogContent 更新日志内容（Markdown格式）
     * @return VersionChangelog列表
     */
    public static List<dev.xw.androidtoolkit.model.VersionChangelog> parseChangelogToVersions(String changelogContent) {
        List<dev.xw.androidtoolkit.model.VersionChangelog> versions = new ArrayList<>();
        
        if (changelogContent == null || changelogContent.trim().isEmpty()) {
            return versions;
        }
        
        try {
            // 简单的正则匹配版本
            String[] lines = changelogContent.split("\n");
            dev.xw.androidtoolkit.model.VersionChangelog currentVersion = null;
            StringBuilder contentBuilder = new StringBuilder();
            
            // 匹配版本号，忽略日期部分
            Pattern versionPattern = Pattern.compile("###\\s+v?(\\d+\\.\\d+\\.\\d+)");
            
            for (String line : lines) {
                Matcher matcher = versionPattern.matcher(line);
                if (matcher.find()) {
                    // 保存上一个版本
                    if (currentVersion != null) {
                        currentVersion.setContent(contentBuilder.toString().trim());
                        versions.add(currentVersion);
                    }
                    
                    // 创建新版本（只存储版本号）
                    currentVersion = new dev.xw.androidtoolkit.model.VersionChangelog();
                    currentVersion.setVersion("v" + matcher.group(1));
                    contentBuilder = new StringBuilder();
                } else if (currentVersion != null && !line.trim().isEmpty() && !line.startsWith("##")) {
                    // 添加内容行
                    if (contentBuilder.length() > 0) {
                        contentBuilder.append("\n");
                    }
                    contentBuilder.append(line);
                }
            }
            
            // 添加最后一个版本
            if (currentVersion != null) {
                currentVersion.setContent(contentBuilder.toString().trim());
                versions.add(currentVersion);
            }
            
            Log.d(TAG, "成功解析更新日志，共 " + versions.size() + " 个版本");
            
        } catch (Exception e) {
            Log.e(TAG, "解析更新日志为版本列表失败", e);
        }
        
        return versions;
    }
    
    /**
     * 更新日志提取访问者类
     */
    private static class ChangelogExtractorVisitor extends AbstractVisitor {
        private StringBuilder changelogContent = new StringBuilder();
        private boolean inChangelogSection = false;
        private boolean foundChangelog = false;
        
        @Override
        public void visit(Heading heading) {
            String headingText = extractTextContent(heading);
            
            // 检查是否是更新日志章节
            if (headingText.contains("更新日志") || headingText.contains("Changelog")) {
                inChangelogSection = true;
                foundChangelog = true;
                changelogContent.append("## ").append(headingText).append("\n\n");
            } 
            // 如果在更新日志章节中遇到其他二级标题，则结束
            else if (inChangelogSection && heading.getLevel() <= 2) {
                inChangelogSection = false;
            }
            // 如果在更新日志章节中，添加版本标题
            else if (inChangelogSection) {
                String prefix = heading.getLevel() == 3 ? "### " : "#### ";
                changelogContent.append(prefix).append(headingText).append("\n\n");
            }
            
            super.visit(heading);
        }
        
        @Override
        public void visit(Paragraph paragraph) {
            if (inChangelogSection) {
                String text = extractTextContent(paragraph);
                if (!text.trim().isEmpty()) {
                    changelogContent.append(text).append("\n\n");
                }
            }
            super.visit(paragraph);
        }
        
        @Override
        public void visit(BulletList bulletList) {
            if (inChangelogSection) {
                super.visit(bulletList);
            }
        }
        
        @Override
        public void visit(ListItem listItem) {
            if (inChangelogSection) {
                String text = extractTextContent(listItem);
                if (!text.trim().isEmpty()) {
                    changelogContent.append("- ").append(text.trim()).append("\n");
                }
            }
            super.visit(listItem);
        }
        
        @Override
        public void visit(ThematicBreak thematicBreak) {
            // 遇到分割线，如果在更新日志章节中则结束
            if (inChangelogSection) {
                inChangelogSection = false;
            }
            super.visit(thematicBreak);
        }
        
        public String getChangelogContent() {
            return foundChangelog ? changelogContent.toString().trim() : null;
        }
        
        /**
         * 提取节点的文本内容
         */
        private String extractTextContent(Node node) {
            TextContentRenderer renderer = TextContentRenderer.builder().build();
            return renderer.render(node);
        }
    }
}