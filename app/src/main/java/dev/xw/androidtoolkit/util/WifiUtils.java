package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.Parcel;
import android.util.Log;
import android.text.TextUtils;
import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuBinderWrapper;
import rikka.shizuku.SystemServiceHelper;
import java.lang.reflect.Method;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;

/**
 * WiFi密码查看工具类
 * 使用Shizuku权限直接调用IWifiManager系统服务的getPrivilegedConfiguredNetworks方法
 * 通过Shizuku API绕过应用层权限限制，直接与系统服务通信获取WiFi配置信息
 * 支持Android 10+版本，包含不同版本的兼容性处理
 */
public class WifiUtils {
    private static final String TAG = "WifiUtils";

    /**
     * WiFi网络信息类
     */
    public static class WifiNetworkInfo {
        public String ssid;
        public String password;
        public int networkId;
        public boolean isConnected;

        public WifiNetworkInfo(String ssid, String password, int networkId, boolean isConnected) {
            this.ssid = ssid;
            this.password = password;
            this.networkId = networkId;
            this.isConnected = isConnected;
        }

        /**
         * 获取清理后的SSID（去掉引号）
         */
        public String getCleanSSID() {
            if (ssid != null && ssid.startsWith("\"") && ssid.endsWith("\"")) {
                return ssid.substring(1, ssid.length() - 1);
            }
            return ssid;
        }
    }

    /**
     * 结果回调接口
     */
    public interface WifiPasswordCallback {
        void onSuccess(List<WifiNetworkInfo> wifiNetworks);
        void onError(String error);
    }

    /**
     * 检查是否可以获取WiFi密码
     * 需要满足：Shizuku服务可用、有Shizuku权限、Android 10+、WifiManager接口可用
     */
    public static boolean canGetWifiPasswords() {
        if (!ShizukuShellUtils.isShizukuAvailable() 
                || Shizuku.checkSelfPermission() != 0
                || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return false;
        }
        
        // 检查IWifiManager接口是否可用
        try {
            Class.forName("android.net.wifi.IWifiManager");
            Class.forName("android.net.wifi.IWifiManager$Stub");
            return true;
        } catch (ClassNotFoundException e) {
            Log.w(TAG, "IWifiManager接口不可用");
            return false;
        }
    }

    /**
     * 获取所有已保存的WiFi网络密码
     * 通过Shizuku API直接调用WifiManager系统服务，绕过应用层权限检查
     */
    public static void getWifiPasswords(Context context, WifiPasswordCallback callback) {
        // 检查Shizuku服务可用性
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            callback.onError("Shizuku服务不可用，请先启动Shizuku并授予权限");
            return;
        }
        
        // 检查Shizuku权限
        if (Shizuku.checkSelfPermission() != 0) {
            callback.onError("Shizuku权限未授予，请在应用中授予Shizuku权限");
            return;
        }

        try {
            // 通过Shizuku API直接调用WifiManager的getPrivilegedConfiguredNetworks
            List<WifiConfiguration> configurations = callPrivilegedConfiguredNetworksReflection(context);
            
            if (configurations != null && !configurations.isEmpty()) {
                
                // 转换为WiFi网络信息列表，并进行去重处理
                List<WifiNetworkInfo> wifiNetworks = new ArrayList<>();
                WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
                
                // 使用Map进行去重，key为SSID，value为最佳配置
                Map<String, WifiNetworkInfo> networkMap = new HashMap<>();
                
                for (WifiConfiguration config : configurations) {
                    String ssid = config.SSID;
                    String password = extractPassword(config);
                    boolean isConnected = false;

                    if (!TextUtils.isEmpty(ssid)) {
                        String cleanSSID = cleanQuotes(ssid);
                        WifiNetworkInfo newInfo = new WifiNetworkInfo(ssid, password, config.networkId, isConnected);
                        
                        // 检查是否已存在相同SSID的网络
                        WifiNetworkInfo existingInfo = networkMap.get(cleanSSID);
                        if (existingInfo == null) {
                            // 如果不存在，直接添加
                            networkMap.put(cleanSSID, newInfo);
                        } else {
                            // 如果已存在，选择优先级更高的配置
                            WifiNetworkInfo betterInfo = chooseBetterNetworkInfo(existingInfo, newInfo);
                            networkMap.put(cleanSSID, betterInfo);
                        }
                    }
                }
                
                // 将去重后的结果添加到列表中
                wifiNetworks.addAll(networkMap.values());

                Log.d(TAG, "原始配置数量: " + configurations.size() + "，去重后: " + wifiNetworks.size() + " 个WiFi网络");
                callback.onSuccess(wifiNetworks);
            } else {
                callback.onError("未找到任何WiFi配置信息，可能需要连接过WiFi网络");
            }

        } catch (Exception e) {
            Log.e(TAG, "获取WiFi密码失败", e);
            callback.onError("获取WiFi密码失败: " + e.getMessage());
        }
    }

    /**
     * 通过Shizuku API直接调用IWifiManager服务的getPrivilegedConfiguredNetworks方法
     */
    @SuppressWarnings("unchecked")
    private static List<WifiConfiguration> callPrivilegedConfiguredNetworksReflection(Context context) {
        try {
            if (Shizuku.checkSelfPermission() != 0) {
                Log.e(TAG, "Shizuku权限未授予");
                return null;
            }

            Object iWifiManager = createWifiManagerInterface();
            if (iWifiManager == null) {
                return null;
            }
            
            String user = getUserForShizuku();
            String pkg = "com.android.shell";
            
            Object privilegedConfigs = callGetPrivilegedConfiguredNetworks(iWifiManager, user, pkg);
            return extractWifiConfigurationsFromResult(privilegedConfigs);
            
        } catch (Exception e) {
            Log.e(TAG, "获取WiFi配置失败");
            return null;
        }
    }

    /**
     * 创建IWifiManager接口实例
     */
    private static Object createWifiManagerInterface() {
        try {
            IBinder wifiServiceBinder = SystemServiceHelper.getSystemService(Context.WIFI_SERVICE);
            if (wifiServiceBinder == null) {
                Log.e(TAG, "无法获取WiFi系统服务Binder");
                return null;
            }

            Class<?> stubClass = Class.forName("android.net.wifi.IWifiManager$Stub");
            Method asInterfaceMethod = stubClass.getMethod("asInterface", IBinder.class);
            
            ShizukuBinderWrapper wifiServiceWrapper = new ShizukuBinderWrapper(wifiServiceBinder);
            return asInterfaceMethod.invoke(null, wifiServiceWrapper);
            
        } catch (Exception e) {
            Log.e(TAG, "创建IWifiManager接口失败");
            return null;
        }
    }

    /**
     * 获取Shizuku用户标识
     */
    private static String getUserForShizuku() {
        int uid = Shizuku.getUid();
        switch (uid) {
            case 0: return "root";
            case 1000: return "system";
            case 2000: return "shell";
            default: 
                Log.w(TAG, "使用默认shell用户");
                return "shell";
        }
    }

    /**
     * 调用getPrivilegedConfiguredNetworks方法，支持多个版本
     */
    private static Object callGetPrivilegedConfiguredNetworks(Object iWifiManager, String user, String pkg) {
        Class<?> iWifiManagerClass = iWifiManager.getClass().getInterfaces()[0];
        
        // 尝试Android 13+版本（Bundle参数）
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.S_V2) {
            Object result = tryBundleVersionCall(iWifiManager, iWifiManagerClass, user, pkg);
            if (result != null) return result;
        }
        
        // 尝试两参数版本（Android 10-12）
        Object result = tryTwoParamCall(iWifiManager, iWifiManagerClass, user, pkg);
        if (result != null) return result;
        
        // 尝试三参数null Bundle版本
        return tryNullBundleCall(iWifiManager, iWifiManagerClass, user, pkg);
    }

    /**
     * 尝试Bundle参数版本的API调用
     */
    private static Object tryBundleVersionCall(Object iWifiManager, Class<?> iWifiManagerClass, String user, String pkg) {
        try {
            Method method = iWifiManagerClass.getMethod("getPrivilegedConfiguredNetworks", 
                String.class, String.class, android.os.Bundle.class);
            
            android.os.Bundle bundle = createAttributionBundle(pkg);
            return method.invoke(iWifiManager, user, pkg, bundle);
            
        } catch (Exception e) {
            Log.w(TAG, "Bundle版本API调用失败");
            return null;
        }
    }

    /**
     * 尝试两参数版本的API调用
     */
    private static Object tryTwoParamCall(Object iWifiManager, Class<?> iWifiManagerClass, String user, String pkg) {
        try {
            Method method = iWifiManagerClass.getMethod("getPrivilegedConfiguredNetworks", 
                String.class, String.class);
            return method.invoke(iWifiManager, user, pkg);
            
        } catch (Exception e) {
            Log.w(TAG, "两参数版本API调用失败");
            return null;
        }
    }

    /**
     * 尝试null Bundle参数版本的API调用
     */
    private static Object tryNullBundleCall(Object iWifiManager, Class<?> iWifiManagerClass, String user, String pkg) {
        try {
            Method method = iWifiManagerClass.getMethod("getPrivilegedConfiguredNetworks", 
                String.class, String.class, android.os.Bundle.class);
            return method.invoke(iWifiManager, user, pkg, null);
            
        } catch (Exception e) {
            Log.e(TAG, "所有版本API调用都失败");
            return null;
        }
    }

    /**
     * 创建AttributionSource Bundle
     */
    private static android.os.Bundle createAttributionBundle(String pkg) {
        android.os.Bundle bundle = new android.os.Bundle();
        try {
            Class<?> attributionSourceClass = Class.forName("android.content.AttributionSource");
            Constructor<?> constructor = attributionSourceClass.getConstructor(
                int.class, String.class, String.class, Set.class, attributionSourceClass);
                
            Object attributionSource = constructor.newInstance(
                Shizuku.getUid(), pkg, pkg, null, null);
            bundle.putParcelable("EXTRA_PARAM_KEY_ATTRIBUTION_SOURCE", (android.os.Parcelable) attributionSource);
            
        } catch (Exception e) {
            Log.w(TAG, "创建AttributionSource失败");
        }
        return bundle;
    }

    /**
     * 从API结果中提取WiFi配置列表
     */
    @SuppressWarnings("unchecked")
    private static List<WifiConfiguration> extractWifiConfigurationsFromResult(Object result) {
        if (result == null) {
            Log.w(TAG, "API调用返回null");
            return null;
        }
        
        try {
            // 尝试调用getList()方法
            Method getListMethod = result.getClass().getMethod("getList");
            return (List<WifiConfiguration>) getListMethod.invoke(result);
            
        } catch (NoSuchMethodException e) {
            // 如果没有getList方法，尝试直接转换
            if (result instanceof List) {
                return (List<WifiConfiguration>) result;
            }
            Log.w(TAG, "无法从结果中提取配置列表");
            return null;
        } catch (Exception e) {
            Log.e(TAG, "提取配置列表失败");
            return null;
        }
    }


    /**
     * 从WiFi配置中提取密码
     */
    private static String extractPassword(WifiConfiguration config) {
        // 输出完整的WiFi配置字段信息（包括隐藏字段）- 仅调试时启用
        // logAllWifiConfigurationFields(config);
        
        // 尝试WPA/WPA2密码（PSK）
        if (!TextUtils.isEmpty(config.preSharedKey)) {
            return cleanQuotes(config.preSharedKey);
        }
        
        // 尝试WEP密码
        if (config.wepKeys != null) {
            for (String wepKey : config.wepKeys) {
                if (!TextUtils.isEmpty(wepKey)) {
                    return cleanQuotes(wepKey);
                }
            }
        }
        
        return null;
    }


    /**
     * 通过反射获取并打印WifiConfiguration的所有字段信息
     * 包括toString()方法中隐藏的敏感字段
     */
    private static void logAllWifiConfigurationFields(WifiConfiguration config) {
        Log.d(TAG, "========== WifiConfiguration完整字段信息 ==========");
        Log.d(TAG, "标准toString()输出: " + config.toString());
        Log.d(TAG, "---------- 通过反射获取所有字段 ----------");
        
        try {
            Class<?> clazz = config.getClass();
            java.lang.reflect.Field[] fields = clazz.getFields(); // 获取所有public字段
            
            for (java.lang.reflect.Field field : fields) {
                try {
                    field.setAccessible(true);
                    Object value = field.get(config);
                    String fieldName = field.getName();
                    String fieldType = field.getType().getSimpleName();
                    
                    // 特殊处理数组类型
                    if (value != null && value.getClass().isArray()) {
                        if (value instanceof String[]) {
                            String[] strArray = (String[]) value;
                            Log.d(TAG, fieldName + " (" + fieldType + "[]): " + java.util.Arrays.toString(strArray));
                        } else if (value instanceof int[]) {
                            int[] intArray = (int[]) value;
                            Log.d(TAG, fieldName + " (" + fieldType + "[]): " + java.util.Arrays.toString(intArray));
                        } else {
                            Log.d(TAG, fieldName + " (" + fieldType + "[]): " + java.util.Arrays.toString((Object[]) value));
                        }
                    } else {
                        Log.d(TAG, fieldName + " (" + fieldType + "): " + value);
                    }
                    
                } catch (Exception e) {
                    Log.w(TAG, "无法访问字段: " + field.getName() + ", 错误: " + e.getMessage());
                }
            }
            
            // 同时尝试获取私有字段
            Log.d(TAG, "---------- 尝试获取私有/受保护字段 ----------");
            java.lang.reflect.Field[] declaredFields = clazz.getDeclaredFields();
            for (java.lang.reflect.Field field : declaredFields) {
                try {
                    field.setAccessible(true);
                    Object value = field.get(config);
                    String fieldName = field.getName();
                    String fieldType = field.getType().getSimpleName();
                    
                    // 只打印非public的字段
                    if (!java.lang.reflect.Modifier.isPublic(field.getModifiers())) {
                        if (value != null && value.getClass().isArray()) {
                            if (value instanceof String[]) {
                                String[] strArray = (String[]) value;
                                Log.d(TAG, "[私有] " + fieldName + " (" + fieldType + "[]): " + java.util.Arrays.toString(strArray));
                            } else {
                                Log.d(TAG, "[私有] " + fieldName + " (" + fieldType + "[]): " + java.util.Arrays.toString((Object[]) value));
                            }
                        } else {
                            Log.d(TAG, "[私有] " + fieldName + " (" + fieldType + "): " + value);
                        }
                    }
                } catch (Exception e) {
                    // 忽略无法访问的私有字段
                }
            }
            
            // 输出字段统计信息
            Log.d(TAG, "---------- 字段统计 ----------");
            Log.d(TAG, "公开字段数量: " + fields.length);
            Log.d(TAG, "所有声明字段数量: " + declaredFields.length);
            
        } catch (Exception e) {
            Log.e(TAG, "反射获取字段信息失败", e);
        }
        
        Log.d(TAG, "========== WifiConfiguration字段信息完成 ==========");
    }


    /**
     * 选择更优的WiFi网络配置
     * 优先级：当前连接 > 有密码 > 网络ID
     */
    private static WifiNetworkInfo chooseBetterNetworkInfo(WifiNetworkInfo existing, WifiNetworkInfo newInfo) {
        // 1. 优先选择当前连接的网络
        if (newInfo.isConnected && !existing.isConnected) {
            return newInfo;
        }
        if (existing.isConnected && !newInfo.isConnected) {
            return existing;
        }
        
        // 2. 优先选择有密码的网络
        boolean existingHasPassword = existing.password != null && !existing.password.isEmpty();
        boolean newHasPassword = newInfo.password != null && !newInfo.password.isEmpty();
        
        if (newHasPassword && !existingHasPassword) {
            return newInfo;
        }
        if (existingHasPassword && !newHasPassword) {
            return existing;
        }
        
        // 3. 其他情况保留原有配置
        return existing;
    }

    /**
     * 清理字符串中的引号
     */
    private static String cleanQuotes(String input) {
        if (input != null && input.startsWith("\"") && input.endsWith("\"")) {
            return input.substring(1, input.length() - 1);
        }
        return input;
    }

    /**
     * 获取WiFi服务可用性状态描述
     */
    public static String getWifiServiceStatus(Context context) {
        if (!ShizukuShellUtils.isShizukuAvailable()) {
            return "需要Shizuku服务";
        }
        
        if (Shizuku.checkSelfPermission() != 0) {
            return "需要Shizuku权限";
        }
        
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return "需要Android 10+";
        }
        
        WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        if (wifiManager == null) {
            return "WiFi服务不可用";
        }
        
        if (!wifiManager.isWifiEnabled()) {
            return "WiFi未开启";
        }
        
        return "可用";
    }

}
