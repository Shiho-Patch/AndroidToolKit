package dev.xw.androidtoolkit;

import android.Manifest;
import android.app.Dialog;
import android.app.DownloadManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import dev.xw.androidtoolkit.util.NetworkUtils.UpdateInfo;

import java.io.File;

public class UpdateDialogFragment extends DialogFragment {
    private static final String TAG = "UpdateDialogFragment";
    private static final String ARG_UPDATE_INFO = "update_info";
    private static final int REQUEST_WRITE_STORAGE = 112;
    private static final int REQUEST_INSTALL_PACKAGES = 113;
    private static final int REQUEST_POST_NOTIFICATIONS = 114;
    
    // 通知相关常量
    private static final String NOTIFICATION_CHANNEL_ID = "androidtoolkit_download_channel";
    private static final String NOTIFICATION_CHANNEL_NAME = "AndroidToolKit 下载";
    private static final int NOTIFICATION_ID = 1001;

    private UpdateInfo updateInfo;
    private DownloadManager downloadManager;
    private NotificationManagerCompat notificationManager;
    private long downloadId = -1;
    
    // UI组件
    private LinearLayout llDownloadProgress;
    private TextView tvDownloadStatus;
    private LinearProgressIndicator progressDownload;
    private TextView tvDownloadProgress;
    private android.widget.Button btnCancel;
    private android.widget.Button btnAutoInstall;
    private androidx.appcompat.app.AlertDialog dialog;
    
    // 下载状态
    private boolean isDownloading = false;
    private boolean isReceiverRegistered = false;
    private boolean isDownloadCompleted = false;
    private Handler progressHandler = new Handler(Looper.getMainLooper());
    private Runnable progressRunnable;

    public static UpdateDialogFragment newInstance(UpdateInfo updateInfo) {
        UpdateDialogFragment fragment = new UpdateDialogFragment();
        Bundle args = new Bundle();
        args.putInt("versionCode", updateInfo.versionCode);
        args.putString("versionName", updateInfo.versionName);
        args.putString("description", updateInfo.description);
        args.putString("downloadUrl", updateInfo.downloadUrl);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            updateInfo = new UpdateInfo(
                args.getInt("versionCode"),
                args.getString("versionName"),
                args.getString("description"),
                args.getString("downloadUrl")
            );
        }
        
        downloadManager = (DownloadManager) requireContext().getSystemService(Context.DOWNLOAD_SERVICE);
        notificationManager = NotificationManagerCompat.from(requireContext());
        
        // 创建通知渠道
        createNotificationChannel();
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        View view = LayoutInflater.from(getContext()).inflate(R.layout.dialog_update, null);

        initViews(view);

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
            .setView(view)
            .setNegativeButton("稍后再说", null)
            .setPositiveButton("立即升级", null);
        
        dialog = builder.create();
        
        // 在对话框显示后，设置按钮的点击监听器
        dialog.setOnShowListener(d -> {
            btnCancel = dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE);
            btnAutoInstall = dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE);
            
            setupButtonListeners();
        });
            
        // 禁止点击空白处关闭
        dialog.setCanceledOnTouchOutside(false);
        // 禁止按返回键关闭
        dialog.setCancelable(false);
        
        return dialog;
    }

    private void initViews(View view) {
        TextView tvUpdateDescription = view.findViewById(R.id.tv_update_description);
        
        llDownloadProgress = view.findViewById(R.id.ll_download_progress);
        tvDownloadStatus = view.findViewById(R.id.tv_download_status);
        progressDownload = view.findViewById(R.id.progress_download);
        tvDownloadProgress = view.findViewById(R.id.tv_download_progress);

        tvUpdateDescription.setText(updateInfo.description);
    }

    private void setupButtonListeners() {
        if (btnCancel == null || btnAutoInstall == null) return;
        
        btnCancel.setOnClickListener(v -> {
            if (isDownloading) {
                cancelDownload();
            }
            dismiss();
            if (getActivity() instanceof SplashActivity) {
                ((SplashActivity) getActivity()).startMainActivityDirectly();
            }
        });

        btnAutoInstall.setOnClickListener(v -> {
            if (checkPermissions()) {
                startAutoDownload();
            }
        });
    }

    private boolean checkPermissions() {
        // 检查通知权限 (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) 
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(requireActivity(), 
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_POST_NOTIFICATIONS);
                return false;
            }
        }

        // 检查安装权限
        if (!requireContext().getPackageManager().canRequestPackageInstalls()) {
            showInstallPermissionDialog();
            return false;
        }

        return true;
    }

    private void showInstallPermissionDialog() {
        new MaterialAlertDialogBuilder(requireContext())
            .setTitle("需要安装权限")
            .setMessage("为了自动升级更新，需要允许从未知来源安装应用。")
            .setPositiveButton("去设置", (dialog, which) -> {
                Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                intent.setData(Uri.parse("package:" + requireContext().getPackageName()));
                startActivityForResult(intent, REQUEST_INSTALL_PACKAGES);
            })
            .setNegativeButton("取消", null)
            .show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_WRITE_STORAGE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (checkPermissions()) {
                    startAutoDownload();
                }
            } else {
                Toast.makeText(requireContext(), "需要存储权限才能下载文件", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQUEST_POST_NOTIFICATIONS) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (checkPermissions()) {
                    startAutoDownload();
                }
            } else {
                Toast.makeText(requireContext(), "建议允许通知权限以获得更好的下载体验", Toast.LENGTH_SHORT).show();
                // 即使没有通知权限也继续下载
                if (checkPermissions()) {
                    startAutoDownload();
                }
            }
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_INSTALL_PACKAGES) {
            if (checkPermissions()) {
                startAutoDownload();
            }
        }
    }

    private void startAutoDownload() {
        if (isDownloading) {
            Toast.makeText(requireContext(), "已在下载中...", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            // 创建下载请求
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(updateInfo.downloadUrl));
            
            // 设置下载参数
            request.setTitle("AndroidToolKit 更新");
            request.setDescription("正在下载 v" + updateInfo.versionName);
            // 使用兼容的通知可见性设置，只在完成时显示系统通知
            try {
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_ONLY_COMPLETION);
            } catch (Exception e) {
                // 如果不支持VISIBILITY_VISIBLE_NOTIFY_ONLY_COMPLETION，回退到标准可见性
                Log.w(TAG, "设备不支持VISIBILITY_VISIBLE_NOTIFY_ONLY_COMPLETION，使用标准可见性", e);
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            }
            request.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI | DownloadManager.Request.NETWORK_MOBILE);
            request.setAllowedOverRoaming(false);
            
            // 设置MIME类型，确保文件以正确格式下载
            request.setMimeType("application/vnd.android.package-archive");
            
            // 添加请求头，确保远程仓库返回正确的内容类型
            request.addRequestHeader("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*");
            request.addRequestHeader("User-Agent", "AndroidToolKit-UpdateDownloader/1.0");
            
            // 设置下载路径
            String fileName = "AndroidToolKit_" + updateInfo.versionName + "_" + updateInfo.versionCode + ".apk";
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
            
            // 开始下载
            downloadId = downloadManager.enqueue(request);
            
            // 更新UI状态
            showDownloadProgress();
            isDownloading = true;
            isDownloadCompleted = false;
            
            // 注册下载完成广播接收器
            registerDownloadReceiver();
            
            // 创建下载开始通知
            createDownloadNotification();
            
            // 开始监听下载进度
            startProgressTracking();
            
            Log.d(TAG, "开始下载，下载ID: " + downloadId);
            
        } catch (Exception e) {
            Log.e(TAG, "下载失败", e);
            Toast.makeText(requireContext(), "下载失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            hideDownloadProgress();
        }
    }

    private void showDownloadProgress() {
        llDownloadProgress.setVisibility(View.VISIBLE);
        btnCancel.setText("取消下载");
        btnAutoInstall.setEnabled(false);
    }

    private void hideDownloadProgress() {
        llDownloadProgress.setVisibility(View.GONE);
        btnCancel.setText("稍后再说");
        btnAutoInstall.setEnabled(true);
        isDownloading = false;
        isDownloadCompleted = false;
    }

    private void startProgressTracking() {
        progressRunnable = new Runnable() {
            @Override
            public void run() {
                if (isDownloading && downloadId != -1) {
                    updateDownloadProgress();
                    progressHandler.postDelayed(this, 1000); // 每秒更新一次
                }
            }
        };
        progressHandler.post(progressRunnable);
    }

    private void updateDownloadProgress() {
        if (downloadManager == null || downloadId == -1) return;

        try {
            DownloadManager.Query query = new DownloadManager.Query();
            query.setFilterById(downloadId);
            
            Cursor cursor = downloadManager.query(query);
            if (cursor != null && cursor.moveToFirst()) {
                int statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                int totalSizeIndex = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                int downloadedSizeIndex = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                int reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
                
                int status = cursor.getInt(statusIndex);
                long totalSize = cursor.getLong(totalSizeIndex);
                long downloadedSize = cursor.getLong(downloadedSizeIndex);
                int reason = cursor.getInt(reasonIndex);
                
                Log.d(TAG, "当前下载状态: " + status + ", 进度: " + downloadedSize + "/" + totalSize + ", 原因: " + reason);
                
                // 检查是否下载完成但没有触发广播
                if (status == DownloadManager.STATUS_SUCCESSFUL && downloadedSize > 0 && downloadedSize == totalSize) {
                    if (!isDownloadCompleted) {
                        Log.w(TAG, "检测到下载已完成但可能没有收到广播，手动触发完成处理");
                        handleDownloadComplete();
                    }
                    return;
                }
                
                // 检查是否下载失败
                if (status == DownloadManager.STATUS_FAILED) {
                    if (!isDownloadCompleted) {
                        Log.e(TAG, "检测到下载失败，状态: " + status + ", 原因: " + reason);
                        handleDownloadComplete();
                    }
                    return;
                }
                
                if (totalSize > 0) {
                    int progress = (int) ((downloadedSize * 100) / totalSize);
                    progressDownload.setProgress(progress);
                    tvDownloadProgress.setText(progress + "%");
                    
                    String sizeText = formatFileSize(downloadedSize) + " / " + formatFileSize(totalSize);
                    tvDownloadStatus.setText("正在下载... " + sizeText);
                    
                    // 更新通知进度
                    updateDownloadNotification(progress, sizeText);
                }
                
                cursor.close();
            } else {
                Log.w(TAG, "查询下载状态失败，cursor为空或无数据");
            }
        } catch (Exception e) {
            Log.e(TAG, "更新下载进度失败", e);
        }
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private void cancelDownload() {
        if (downloadId != -1) {
            downloadManager.remove(downloadId);
            downloadId = -1;
        }
        
        // 重置状态标志
        isDownloadCompleted = false;
        
        // 取消通知
        cancelDownloadNotification();
        
        hideDownloadProgress();
        stopProgressTracking();
        unregisterDownloadReceiver();
    }

    private void stopProgressTracking() {
        if (progressRunnable != null) {
            progressHandler.removeCallbacks(progressRunnable);
            progressRunnable = null;
        }
    }

    private BroadcastReceiver downloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
            if (id == downloadId) {
                handleDownloadComplete();
            }
        }
    };

    private void registerDownloadReceiver() {
        if (getContext() != null && !isReceiverRegistered) {
            try {
                IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    // Android 13+ 需要明确指定RECEIVER_NOT_EXPORTED标志
                    getContext().registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    getContext().registerReceiver(downloadReceiver, filter);
                }
                isReceiverRegistered = true;
                Log.d(TAG, "下载广播接收器注册成功");
            } catch (Exception e) {
                Log.e(TAG, "注册下载广播接收器失败", e);
                isReceiverRegistered = false;
            }
        }
    }

    private void unregisterDownloadReceiver() {
        if (isReceiverRegistered) {
            try {
                if (getContext() != null) {
                    getContext().unregisterReceiver(downloadReceiver);
                    Log.d(TAG, "下载广播接收器取消注册成功");
                }
            } catch (Exception e) {
                Log.e(TAG, "取消注册下载广播接收器失败", e);
            } finally {
                isReceiverRegistered = false;
            }
        }
    }

    private void handleDownloadComplete() {
        // 防止重复处理下载完成
        if (isDownloadCompleted) {
            Log.d(TAG, "下载完成已处理过，跳过重复处理");
            return;
        }
        
        Log.d(TAG, "处理下载完成回调，下载ID: " + downloadId);
        isDownloadCompleted = true;
        stopProgressTracking();
        
        try {
            DownloadManager.Query query = new DownloadManager.Query();
            query.setFilterById(downloadId);
            
            Cursor cursor = downloadManager.query(query);
            if (cursor != null && cursor.moveToFirst()) {
                int statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                int reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
                int localUriIndex = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
                
                int status = cursor.getInt(statusIndex);
                int reason = cursor.getInt(reasonIndex);
                String uriString = cursor.getString(localUriIndex);
                
                Log.d(TAG, "下载状态: " + status + ", 原因: " + reason + ", URI: " + uriString);
                
                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                    if (uriString != null && !uriString.isEmpty()) {
                        Log.d(TAG, "下载成功，开始安装过程");
                        // 更新通知为下载完成状态
                        updateDownloadCompleteNotification();
                        installApk(uriString);
                    } else {
                        Log.e(TAG, "下载成功但URI为空");
                        Toast.makeText(requireContext(), "下载完成但文件路径获取失败", Toast.LENGTH_SHORT).show();
                        hideDownloadProgress();
                    }
                } else {
                    Log.e(TAG, "下载失败，状态: " + status + ", 原因: " + reason);
                    // 更新通知为下载失败状态
                    updateDownloadFailedNotification();
                    String errorMsg = getDownloadErrorMessage(status, reason);
                    Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_SHORT).show();
                    hideDownloadProgress();
                }
                cursor.close();
            } else {
                Log.e(TAG, "无法查询下载状态，cursor为空或无数据");
                Toast.makeText(requireContext(), "无法获取下载状态", Toast.LENGTH_SHORT).show();
                hideDownloadProgress();
            }
        } catch (Exception e) {
            Log.e(TAG, "处理下载完成失败", e);
            Toast.makeText(requireContext(), "处理下载文件失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            hideDownloadProgress();
        }
        
        unregisterDownloadReceiver();
    }
    
    private String getDownloadErrorMessage(int status, int reason) {
        switch (status) {
            case DownloadManager.STATUS_FAILED:
                switch (reason) {
                    case DownloadManager.ERROR_CANNOT_RESUME:
                        return "下载失败：无法恢复下载";
                    case DownloadManager.ERROR_DEVICE_NOT_FOUND:
                        return "下载失败：存储设备未找到";
                    case DownloadManager.ERROR_FILE_ALREADY_EXISTS:
                        return "下载失败：文件已存在";
                    case DownloadManager.ERROR_FILE_ERROR:
                        return "下载失败：文件错误";
                    case DownloadManager.ERROR_HTTP_DATA_ERROR:
                        return "下载失败：HTTP数据错误";
                    case DownloadManager.ERROR_INSUFFICIENT_SPACE:
                        return "下载失败：存储空间不足";
                    case DownloadManager.ERROR_TOO_MANY_REDIRECTS:
                        return "下载失败：重定向次数过多";
                    case DownloadManager.ERROR_UNHANDLED_HTTP_CODE:
                        return "下载失败：未处理的HTTP错误码";
                    default:
                        return "下载失败，错误代码: " + reason;
                }
            case DownloadManager.STATUS_PAUSED:
                return "下载已暂停";
            default:
                return "下载失败，状态码: " + status;
        }
    }

    private void installApk(String uriString) {
        try {
            Log.d(TAG, "开始安装APK，URI: " + uriString);
            
            Uri uri = Uri.parse(uriString);
            File apkFile;
            
            // 处理不同的URI格式
            if (uriString.startsWith("file://")) {
                apkFile = new File(uri.getPath());
            } else {
                // 如果是content://形式，需要从Downloads目录构建文件路径
                String fileName = "AndroidToolKit_" + updateInfo.versionName + "_" + updateInfo.versionCode + ".apk";
                apkFile = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), fileName);
            }
            
            Log.d(TAG, "APK文件路径: " + apkFile.getAbsolutePath());
            Log.d(TAG, "文件是否存在: " + apkFile.exists());
            
            if (!apkFile.exists()) {
                Log.e(TAG, "安装文件不存在: " + apkFile.getAbsolutePath());
                Toast.makeText(requireContext(), "安装文件不存在: " + apkFile.getAbsolutePath(), Toast.LENGTH_LONG).show();
                hideDownloadProgress();
                return;
            }

            Log.d(TAG, "文件大小: " + apkFile.length() + " bytes");

            Intent intent = new Intent(Intent.ACTION_VIEW);
            
            // 使用 FileProvider
            try {
                Uri contentUri = FileProvider.getUriForFile(requireContext(), 
                    requireContext().getPackageName() + ".provider", apkFile);
                Log.d(TAG, "FileProvider URI: " + contentUri.toString());
                intent.setDataAndType(contentUri, "application/vnd.android.package-archive");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (IllegalArgumentException e) {
                Log.e(TAG, "FileProvider获取URI失败", e);
                // 尝试直接使用文件URI（可能在某些设备上仍然有效）
                intent.setDataAndType(Uri.fromFile(apkFile), "application/vnd.android.package-archive");
            }
            
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            
            Log.d(TAG, "启动安装Intent");
            startActivity(intent);
            
            // 更新UI状态
            tvDownloadStatus.setText("下载完成，请安装更新");
            progressDownload.setProgress(100);
            tvDownloadProgress.setText("100%");
            btnCancel.setText("完成");
            
            Toast.makeText(requireContext(), "下载完成，正在启动安装程序", Toast.LENGTH_SHORT).show();
            
            // 启动安装程序后自动关闭更新弹窗
            Log.d(TAG, "安装程序已启动，关闭更新弹窗");
            dismiss();
            
            // 如果是从SplashActivity启动的，需要跳转到主界面
            if (getActivity() instanceof SplashActivity) {
                ((SplashActivity) getActivity()).startMainActivityDirectly();
            }
            
        } catch (Exception e) {
            Log.e(TAG, "安装APK失败", e);
            Toast.makeText(requireContext(), "安装失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
            hideDownloadProgress();
        }
    }

    /**
     * 创建通知渠道
     */
    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            NOTIFICATION_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        );
        channel.setDescription("AndroidToolKit 应用更新下载通知");
        channel.setShowBadge(false);
            
        NotificationManager notificationManager = (NotificationManager) 
            requireContext().getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.createNotificationChannel(channel);
        }
    }

    /**
     * 创建下载开始通知
     */
    private void createDownloadNotification() {
        try {
            NotificationCompat.Builder builder = new NotificationCompat.Builder(requireContext(), NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_update)
                .setContentTitle("AndroidToolKit 更新")
                .setContentText("正在下载 v" + updateInfo.versionName)
                .setSubText("准备下载...")
                .setProgress(100, 0, false)
                .setOngoing(true)
                .setAutoCancel(false)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setShowWhen(false);

            notificationManager.notify(NOTIFICATION_ID, builder.build());
        } catch (Exception e) {
            Log.e(TAG, "创建下载通知失败", e);
        }
    }

    /**
     * 更新下载进度通知
     */
    private void updateDownloadNotification(int progress, String sizeText) {
        try {
            NotificationCompat.Builder builder = new NotificationCompat.Builder(requireContext(), NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_update)
                .setContentTitle("AndroidToolKit 更新")
                .setContentText("正在下载 v" + updateInfo.versionName + " - " + progress + "%")
                .setSubText(sizeText)
                .setProgress(100, progress, false)
                .setOngoing(true)
                .setAutoCancel(false)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setShowWhen(false);

            notificationManager.notify(NOTIFICATION_ID, builder.build());
        } catch (Exception e) {
            Log.e(TAG, "更新下载进度通知失败", e);
        }
    }

    /**
     * 更新下载完成通知
     */
    private void updateDownloadCompleteNotification() {
        try {
            NotificationCompat.Builder builder = new NotificationCompat.Builder(requireContext(), NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_check_circle)
                .setContentTitle("AndroidToolKit 更新")
                .setContentText("v" + updateInfo.versionName + " 已下载完成，点击安装")
                .setProgress(0, 0, false)
                .setOngoing(false)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setShowWhen(false);

            notificationManager.notify(NOTIFICATION_ID, builder.build());
        } catch (Exception e) {
            Log.e(TAG, "更新下载完成通知失败", e);
        }
    }

    /**
     * 更新下载失败通知
     */
    private void updateDownloadFailedNotification() {
        try {
            NotificationCompat.Builder builder = new NotificationCompat.Builder(requireContext(), NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_error)
                .setContentTitle("AndroidToolKit 更新")
                .setContentText("v" + updateInfo.versionName + " 下载失败，请重试")
                .setProgress(0, 0, false)
                .setOngoing(false)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_ERROR)
                .setShowWhen(false);

            notificationManager.notify(NOTIFICATION_ID, builder.build());
        } catch (Exception e) {
            Log.e(TAG, "更新下载失败通知失败", e);
        }
    }

    /**
     * 取消下载通知
     */
    private void cancelDownloadNotification() {
        try {
            notificationManager.cancel(NOTIFICATION_ID);
        } catch (Exception e) {
            Log.e(TAG, "取消下载通知失败", e);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopProgressTracking();
        unregisterDownloadReceiver();
        // 清理通知（如果对话框被销毁且下载未完成）
        if (isDownloading) {
            cancelDownloadNotification();
        }
    }
}