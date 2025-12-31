package android.content.pm;

public class ApplicationInfo implements java.io.Serializable {
    public String packageName;
    public boolean enabled;
    public int flags;
    public static final int FLAG_SYSTEM = 1 << 0;
} 