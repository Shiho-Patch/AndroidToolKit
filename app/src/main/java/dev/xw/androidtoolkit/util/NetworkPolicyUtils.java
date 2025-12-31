package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.pm.PackageManager;
import android.util.Log;

import java.util.HashMap;
import java.util.Map;

/**
 * 网络策略管理工具类 - 基于 Shizuku 权限
 * 
 * 实现原理：
 * 使用 Shizuku 权限执行 iptables/ip6tables 命令控制应用网络访问
 * 同时禁用 IPv4 和 IPv6 网络：
 *   - iptables -I OUTPUT -m owner --uid-owner <UID> -j DROP (禁用 IPv4)
 *   - ip6tables -I OUTPUT -m owner --uid-owner <UID> -j DROP (禁用 IPv6)
 *   - iptables -D OUTPUT -m owner --uid-owner <UID> -j DROP (恢复 IPv4)
 *   - ip6tables -D OUTPUT -m owner --uid-owner <UID> -j DROP (恢复 IPv6)
 * 
 * 使用带时效性的智能缓存，平衡性能与准确性：
 * - 缓存有效期：3秒（可配置）
 * - 超时后自动重新查询系统 iptables 规则
 * - 修改操作后立即失效相关缓存
 * 
 * 支持版本：Android 5.0 (API 21) 及以上
 * 要求：需要安装并启动 Shizuku 服务
 */
public class NetworkPolicyUtils {
    private static final String TAG = "NetworkPolicyUtils";
    
    // 缓存配置
    private static final long CACHE_VALIDITY_MS = 3000; // 3秒缓存有效期
    
    // 缓存项类
    private static class CacheEntry {
        final boolean isBlocked;
        final long timestamp;
        
        CacheEntry(boolean isBlocked, long timestamp) {
            this.isBlocked = isBlocked;
            this.timestamp = timestamp;
        }
        
        boolean isValid() {
            return System.currentTimeMillis() - timestamp < CACHE_VALIDITY_MS;
        }
    }
    
    // 内存缓存：packageName -> CacheEntry
    private static final Map<String, CacheEntry> statusCache = new HashMap<>();
    
    /**
     * 获取网络禁用状态 - 带智能缓存
     * 优先使用缓存，超时后自动查询系统 iptables 规则
     * 确保即使 app 数据被清空或重新安装，也能正确识别禁网状态
     */
    public static boolean isNetworkBlocked(Context context, String packageName) {
        // 检查缓存
        synchronized (statusCache) {
            CacheEntry cached = statusCache.get(packageName);
            if (cached != null && cached.isValid()) {
                return cached.isBlocked;
            }
        }
        
        // 缓存失效或不存在，查询系统
        try {
            int uid = context.getPackageManager()
                    .getApplicationInfo(packageName, 0).uid;
            
            // 实时查询系统 iptables 规则
            boolean isBlocked = checkIptablesRuleExists(context, uid);
            
            // 更新缓存
            synchronized (statusCache) {
                statusCache.put(packageName, new CacheEntry(isBlocked, System.currentTimeMillis()));
            }
            
            return isBlocked;
        } catch (Exception e) {
            Log.e(TAG, "查询网络状态异常: " + packageName, e);
            return false;
        }
    }
    
    /**
     * 使缓存失效（在修改网络策略后调用）
     * @param packageName 应用包名
     */
    private static void invalidateCache(String packageName) {
        synchronized (statusCache) {
            statusCache.remove(packageName);
        }
        Log.d(TAG, "缓存已失效: " + packageName);
    }
    
    /**
     * 清空所有缓存
     */
    public static void clearCache() {
        synchronized (statusCache) {
            statusCache.clear();
        }
        Log.d(TAG, "已清空所有缓存");
    }
    
    /**
     * 检查 iptables 规则是否存在
     * 通过执行 iptables -L 命令查询指定 uid 的 DROP 规则
     * @param context 上下文
     * @param uid 应用的UID
     * @return 规则是否存在
     */
    private static boolean checkIptablesRuleExists(Context context, int uid) {
        if (!isAvailable()) {
            return false;
        }
        
        // 查询 IPv4 规则
        String checkCommand = "iptables -L OUTPUT -n | grep 'owner UID match " + uid + "'";
        ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(
                context, "su", "-c", checkCommand);
        
        // 如果输出不为空且包含 DROP，说明规则存在
        String output = result.getOutput().trim();
        boolean hasRule = !output.isEmpty() && output.contains("DROP");
        
        Log.d(TAG, "查询 iptables 规则: uid=" + uid + " 存在=" + hasRule);
        if (!output.isEmpty()) {
            Log.d(TAG, "规则详情: " + output);
        }
        
        return hasRule;
    }
    
    /**
     * 一次性查询所有被禁网的应用UID列表
     * 执行一次命令获取所有规则，性能更优
     * @param context 上下文
     * @return 被禁网的UID集合
     */
    public static java.util.Set<Integer> getAllBlockedUids(Context context) {
        java.util.Set<Integer> blockedUids = new java.util.HashSet<>();
        
        if (!isAvailable()) {
            Log.w(TAG, "Shizuku 不可用，无法查询网络规则");
            return blockedUids;
        }
        
        try {
            // 一次性获取所有 OUTPUT 链的规则
            String checkCommand = "iptables -L OUTPUT -n";
            ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(
                    context, "su", "-c", checkCommand);
            
            if (!result.isSuccess()) {
                Log.e(TAG, "查询 iptables 规则失败，退出码: " + result.getExitCode());
                return blockedUids;
            }
            
            String output = result.getOutput();
            if (output.isEmpty()) {
                Log.d(TAG, "iptables OUTPUT 链为空");
                return blockedUids;
            }
            
            // 解析输出，提取被 DROP 的 UID
            // 输出格式示例：DROP  all  --  0.0.0.0/0  0.0.0.0/0  owner UID match 10123
            String[] lines = output.split("\n");
            int count = 0;
            
            for (String line : lines) {
                if (line.contains("DROP") && line.contains("owner UID match")) {
                    try {
                        // 提取 UID
                        int uidIndex = line.indexOf("owner UID match");
                        if (uidIndex != -1) {
                            String uidPart = line.substring(uidIndex + 16).trim(); // "owner UID match " 长度为16
                            // 获取第一个数字（UID）
                            String[] parts = uidPart.split("\\s+");
                            if (parts.length > 0) {
                                int uid = Integer.parseInt(parts[0]);
                                blockedUids.add(uid);
                                count++;
                            }
                        }
                    } catch (Exception e) {
                        Log.w(TAG, "解析规则失败: " + line, e);
                    }
                }
            }
            
            Log.i(TAG, "一次性查询完成，发现 " + count + " 个被禁网的应用");
            
        } catch (Exception e) {
            Log.e(TAG, "批量查询网络规则异常", e);
        }
        
        return blockedUids;
    }
    
    /**
     * 批量更新缓存
     * 在批量查询后调用，避免后续单个查询时再执行命令
     * @param context 上下文
     * @param packageName 应用包名
     * @param isBlocked 是否被禁网
     */
    public static void updateCache(Context context, String packageName, boolean isBlocked) {
        synchronized (statusCache) {
            statusCache.put(packageName, new CacheEntry(isBlocked, System.currentTimeMillis()));
        }
    }
    
    /**
     * 检查是否可以使用网络策略管理功能
     * 检查 Shizuku 服务和权限
     */
    public static boolean isAvailable() {
        return ShizukuShellUtils.isShizukuAvailable();
    }
    
    /**
     * 使用 Shizuku + iptables/ip6tables 禁用应用网络（IPv4 + IPv6）
     * @param context 上下文
     * @param uid 应用的UID
     * @return 是否成功
     */
    private static boolean blockAppNetworkWithShizuku(Context context, int uid) {
        Log.d(TAG, "  → 使用 Shizuku + iptables/ip6tables 禁用网络: uid=" + uid);
        
        // 合并 IPv4 和 IPv6 命令，使用 && 连接，这样只需要一次 su 调用
        String ipv4Command = "iptables -I OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        String ipv6Command = "ip6tables -I OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        String combinedCommand = ipv4Command + " && " + ipv6Command;
        
        Log.d(TAG, "  执行合并命令: " + combinedCommand);
        
        ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(
                context, "su", "-c", combinedCommand);
        
        boolean success = result.isSuccess();
        if (success) {
            Log.d(TAG, "  IPv4 和 IPv6 规则添加成功");
        } else {
            Log.e(TAG, "  命令执行失败，退出码: " + result.getExitCode());
            if (!result.getOutput().isEmpty()) {
                Log.e(TAG, "  错误信息: " + result.getOutput());
            }
            
            // 如果合并命令失败，可能是某个命令失败了（比如设备不支持IPv6）
            // 尝试单独执行 IPv4 命令
            Log.d(TAG, "  尝试仅执行 IPv4 命令...");
            ShizukuShellUtils.CommandResult ipv4Result = ShizukuShellUtils.executeShellCommandWithOutput(
                    context, "su", "-c", ipv4Command);
            if (ipv4Result.isSuccess()) {
                Log.d(TAG, "  IPv4 规则添加成功（IPv6 可能不支持）");
                return true;
            }
        }
        
        return success;
    }
    
    /**
     * 使用 Shizuku + iptables/ip6tables 恢复应用网络（IPv4 + IPv6）
     * @param context 上下文
     * @param uid 应用的UID
     * @return 是否成功
     */
    private static boolean unblockAppNetworkWithShizuku(Context context, int uid) {
        Log.d(TAG, "  → 使用 Shizuku + iptables/ip6tables 恢复网络: uid=" + uid);
        
        // 合并 IPv4 和 IPv6 命令，使用 ; 连接（即使第一个失败也继续执行第二个）
        // 删除规则时使用 ; 而不是 && ，因为规则可能不存在
        String ipv4Command = "iptables -D OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        String ipv6Command = "ip6tables -D OUTPUT -m owner --uid-owner " + uid + " -j DROP";
        String combinedCommand = ipv4Command + " ; " + ipv6Command;
        
        Log.d(TAG, "  执行合并命令: " + combinedCommand);
        
        ShizukuShellUtils.CommandResult result = ShizukuShellUtils.executeShellCommandWithOutput(
                context, "su", "-c", combinedCommand);
        
        // 对于删除操作，我们需要更灵活的判断
        // 如果输出包含"不存在"相关信息，也视为成功
        String output = result.getOutput();
        boolean isRuleNotExist = output.contains("No chain/target/match") || 
                                 output.contains("does not exist") ||
                                 output.contains("Bad rule");
        
        boolean success = result.isSuccess() || isRuleNotExist;
        
        if (success) {
            Log.d(TAG, "  IPv4 和 IPv6 规则删除成功");
        } else {
            Log.e(TAG, "  命令执行失败，退出码: " + result.getExitCode());
            if (!output.isEmpty()) {
                Log.e(TAG, "  错误信息: " + output);
            }
            
            // 如果合并命令失败，尝试单独执行 IPv4 命令
            Log.d(TAG, "  尝试仅执行 IPv4 命令...");
            ShizukuShellUtils.CommandResult ipv4Result = ShizukuShellUtils.executeShellCommandWithOutput(
                    context, "su", "-c", ipv4Command);
            String ipv4Output = ipv4Result.getOutput();
            boolean ipv4NotExist = ipv4Output.contains("No chain/target/match") || 
                                   ipv4Output.contains("does not exist");
            if (ipv4Result.isSuccess() || ipv4NotExist) {
                Log.d(TAG, "  IPv4 规则删除成功");
                return true;
            }
        }
        
        return success;
    }
    
    
    /**
     * 完全禁用应用的网络访问（WiFi + 移动数据）
     * 使用 Shizuku + iptables 实现
     */
    public static boolean blockAppNetwork(Context context, String packageName) {
        try {
            int uid = context.getPackageManager()
                    .getApplicationInfo(packageName, 0).uid;
            
            Log.i(TAG, "==================== 开始禁用应用网络 ====================");
            Log.i(TAG, "应用: " + packageName + " (uid=" + uid + ")");
            Log.i(TAG, "Android 版本: " + android.os.Build.VERSION.SDK_INT);
            Log.i(TAG, "使用模式: Shizuku + iptables/ip6tables (IPv4+IPv6)");
            
            // 检查 Shizuku 服务和权限
            if (!isAvailable()) {
                Log.e(TAG, "Shizuku 不可用！");
                Log.e(TAG, "请确保 Shizuku 已启动并授权给本应用");
                return false;
            }
            
            // 使用 Shizuku 方式禁用网络
            boolean success = blockAppNetworkWithShizuku(context, uid);
            
            // 成功后立即失效缓存，确保下次查询获取最新状态
            if (success) {
                invalidateCache(packageName);
            }
            
            // 结果汇总
            Log.i(TAG, "========================================================");
            if (success) {
                Log.i(TAG, "网络禁用成功！");
                Log.i(TAG, "应用 " + packageName + " 已被禁止访问网络");
            } else {
                Log.e(TAG, "网络禁用失败！");
                Log.e(TAG, "请检查:");
                Log.e(TAG, "  1. Shizuku 服务是否正常运行");
                Log.e(TAG, "  2. Shizuku 是否已授权给本应用");
                Log.e(TAG, "  3. 设备是否支持 iptables 命令");
            }
            Log.i(TAG, "========================================================");
            
            return success;
        } catch (Exception e) {
            Log.e(TAG, "禁用应用网络异常: " + packageName, e);
            return false;
        }
    }
    
    /**
     * 恢复应用的网络访问
     * 使用 Shizuku + iptables 实现
     */
    public static boolean unblockAppNetwork(Context context, String packageName) {
        try {
            int uid = context.getPackageManager()
                    .getApplicationInfo(packageName, 0).uid;
            
            Log.i(TAG, "==================== 开始恢复应用网络 ====================");
            Log.i(TAG, "应用: " + packageName + " (uid=" + uid + ")");
            Log.i(TAG, "使用模式: Shizuku + iptables/ip6tables (IPv4+IPv6)");
            
            // 检查 Shizuku 服务和权限
            if (!isAvailable()) {
                Log.e(TAG, "Shizuku 不可用！");
                Log.e(TAG, "请确保 Shizuku 已启动并授权给本应用");
                return false;
            }
            
            // 使用 Shizuku 方式恢复网络
            boolean success = unblockAppNetworkWithShizuku(context, uid);
            
            // 成功后立即失效缓存，确保下次查询获取最新状态
            if (success) {
                invalidateCache(packageName);
            }
            
            // 结果汇总
            Log.i(TAG, "========================================================");
            if (success) {
                Log.i(TAG, "网络恢复成功！");
                Log.i(TAG, "应用 " + packageName + " 已恢复网络访问");
            } else {
                Log.e(TAG, "网络恢复失败！");
                Log.e(TAG, "建议: 请尝试重启应用或设备");
            }
            Log.i(TAG, "========================================================");
            
            return success;
        } catch (Exception e) {
            Log.e(TAG, "恢复应用网络异常: " + packageName, e);
            return false;
        }
    }
    
}

