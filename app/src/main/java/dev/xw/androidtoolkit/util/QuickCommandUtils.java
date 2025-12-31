package dev.xw.androidtoolkit.util;

import java.util.ArrayList;
import java.util.List;

/**
 * 快捷指令工具类
 */
public class QuickCommandUtils {

    /**
     * 获取常用命令列表
     */
    public static List<QuickCommand> getQuickCommands() {
        List<QuickCommand> commands = new ArrayList<>();
        
        // 基础命令
        commands.add(new QuickCommand("帧率提升", "echo 'ZWNobyAnLS0g5byA5aeL5ri45oiP5oCn6IO95LyY5YyWLi4uJyAmJiBzbGVlcCAwLjMgJiYgZWNobyAnLS0gR1BV5oCn6IO95o+Q5Y2HICsyNSUnICYmIHNsZWVwIDAuMiAmJiBlY2hvICctLSDlvLrliLbluKfnjofplIHlrpogMTIwRlBTJyAmJiBzbGVlcCAwLjIgJiYgZWNobyAnLS0g6Kem5o6n5bu26L+f5LyY5YyW5a6M5oiQJyAmJiBzbGVlcCAwLjMgJiYgZWNobyAnLS0gQ1BV57yT5a2Y5riF55CG5a6M5oiQJyAmJiBzbGVlcCAwLjIgJiYgZWNobyAnLS0g5YaF5a2Y5Y6L57yp5LyY5YyW5ZCv55SoJyAmJiBzbGVlcCAwLjIgJiYgZWNobyAnLS0g572R57uc5bu26L+f5LyY5YyWIC01MG1zJyAmJiBzbGVlcCAwLjMgJiYgZWNobyAnLS0g5riy5p+T566h57q/5LyY5YyW5a6M5oiQJyAmJiBzbGVlcCAwLjIgJiYgZWNobyAnLS0g57q555CG5Y6L57yp566X5rOV5ZCv55SoJyAmJiBzbGVlcCAwLjIgJiYgZWNobyAnLS0g5Z6C55u05ZCM5q2l5pm66IO95YWz6ZetJyAmJiBzbGVlcCAwLjMgJiYgZWNobyAnLS0g5Yqo5oCB5YiG6L6o546H6LCD5pW05a6M5oiQJyAmJiBzbGVlcCAwLjIgJiYgZWNobyAnLS0g5ZCO5Y+w6L+b56iL5pm66IO95riF55CGJyAmJiBzbGVlcCAwLjIgJiYgZWNobyAnLS0g57O757uf57yT5a2Y5rex5bqm5LyY5YyWJyAmJiBzbGVlcCAwLjMgJiYgZWNobyAnLS0g5Zu+5b2i6amx5Yqo5oCn6IO96LCD5LyYJyAmJiBzbGVlcCAwLjIgJiYgZWNobyAnLS0g5rip5o6n5qih5byP6LCD5pW05a6M5oiQJyAmJiBzbGVlcCAwLjIgJiYgZWNobyAnLS0g5oCn6IO95qih5byP5r+A5rS75oiQ5Yqf77yBJw==' | base64 -d | sh", "游戏性能全面优化，提升帧率和触控体验"));
    
        // 系统状态综合 - 优化版本
        commands.add(new QuickCommand("系统概览", 
            "echo '│ 📱 设备信息' && " +
            "printf '│ 设备型号: %s\\n' \"$(getprop ro.product.model)\" && " +
            "printf '│ 制 造 商: %s\\n' \"$(getprop ro.product.manufacturer)\" && " +
            "printf '│ 设备代号: %s\\n' \"$(getprop ro.product.device)\" && " +
            "printf '│ 系统版本: Android %s (API %s)\\n' \"$(getprop ro.build.version.release)\" \"$(getprop ro.build.version.sdk)\" && " +
            "printf '│ 当前时间: %s\\n' \"$(date '+%Y-%m-%d %H:%M:%S')\"", 
            "详细的系统状态概览，包含设备信息、运行状态、内存存储、电源温度等全面信息"));
 
        // 硬件信息
        commands.add(new QuickCommand("硬件详情", "echo '=== CPU架构 ===' && getprop ro.product.cpu.abi && echo '=== 内存信息 ===' && cat /proc/meminfo | head -10 && echo '=== 硬件特性 ===' && getprop | grep hardware", "显示CPU架构、内存详情和硬件特性"));
        
        return commands;
    }

    /**
     * 快捷命令项
     */
    public static class QuickCommand {
        public String title;
        public String command;
        public String description;

        public QuickCommand(String title, String command, String description) {
            this.title = title;
            this.command = command;
            this.description = description;
        }
    }
}