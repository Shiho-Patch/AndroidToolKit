package dev.xw.androidtoolkit.model;

/**
 * 分区信息数据模型
 */
public class PartitionInfo {
    private String name;        // 分区名称
    private String path;        // 分区路径

    public PartitionInfo(String name, String path) {
        this.name = name;
        this.path = path;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    @Override
    public String toString() {
        return name + " " + path;
    }
}