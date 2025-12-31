package dev.xw.androidtoolkit.util;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import dev.xw.androidtoolkit.R;

/**
 * 用户协议和隐私政策管理类
 */
public class AgreementManager {
    
    private static final String PREFS_NAME = "agreement_prefs";
    private static final String KEY_AGREEMENT_ACCEPTED = "agreement_accepted";
    
    /**
     * 检查用户是否已同意协议
     * @param context 上下文
     * @return 是否已同意
     */
    public static boolean isAgreementAccepted(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_AGREEMENT_ACCEPTED, false);
    }
    
    /**
     * 保存用户同意协议的状态
     * @param context 上下文
     * @param accepted 是否同意
     */
    public static void setAgreementAccepted(Context context, boolean accepted) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(KEY_AGREEMENT_ACCEPTED, accepted);
        editor.apply();
    }
    
    /**
     * 获取用户协议内容
     * @param context 上下文
     * @return 用户协议文本
     */
    public static String getUserAgreement(Context context) {
        return readRawTextFile(context, R.raw.user_agreement);
    }
    
    /**
     * 获取隐私政策内容
     * @param context 上下文
     * @return 隐私政策文本
     */
    public static String getPrivacyPolicy(Context context) {
        return readRawTextFile(context, R.raw.privacy_policy);
    }
    
    /**
     * 读取raw资源文件中的文本内容
     * @param context 上下文
     * @param resourceId 资源ID
     * @return 文本内容
     */
    private static String readRawTextFile(Context context, int resourceId) {
        StringBuilder content = new StringBuilder();
        try (InputStream inputStream = context.getResources().openRawResource(resourceId);
             BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
            
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
            }
        } catch (IOException e) {
            e.printStackTrace();
            return "无法加载内容";
        }
        return content.toString();
    }
}