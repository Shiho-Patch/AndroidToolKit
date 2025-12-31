package dev.xw.androidtoolkit.model;

/**
 * 版本更新日志数据模型（简化版）
 * 只存储版本号和原始内容
 */
public class VersionChangelog {
    private String version;    // 版本号，如 "v1.26.6"
    private String content;    // 该版本的所有更新内容（原始文本）

    public VersionChangelog() {
    }

    public VersionChangelog(String version, String content) {
        this.version = version;
        this.content = content;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}

