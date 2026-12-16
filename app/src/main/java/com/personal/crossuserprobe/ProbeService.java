package com.personal.crossuserprobe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ProbeService extends Service {
    static final String ACTION_START = "com.personal.crossuserprobe.START";
    static final String ACTION_STOP = "com.personal.crossuserprobe.STOP";
    static final String LOG_NAME = "cross-user-probe.log";
    private static final String CHANNEL_ID = "cross_user_probe";
    private static final int NOTIFICATION_ID = 4107;
    private static final long INTERVAL_MS = 2000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean monitoring;
    private Context ownerContext;

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (!monitoring) return;
            recordProbe();
            handler.postDelayed(this, INTERVAL_MS);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            monitoring = false;
            handler.removeCallbacks(poll);
            append("MONITORING_STOPPED");
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        startForeground(NOTIFICATION_ID, buildNotification());
        if (!monitoring) {
            monitoring = true;
            append("MONITORING_STARTED package=" + getPackageName() + " targetUser=0 intervalMs=" + INTERVAL_MS);
            handler.post(poll);
        }
        return START_STICKY;
    }

    private void recordProbe() {
        int uid = Process.myUid();
        int userId = uid / 100000;
        int appId = uid % 100000;
        StringBuilder line = new StringBuilder();
        line.append("PROBE callerUid=").append(uid)
            .append(" callerUserId=").append(userId)
            .append(" callerAppId=").append(appId)
            .append(" pid=").append(Process.myPid())
            .append(" targetUserId=0")
            .append(" expectedTargetUid=").append(appId);

        try {
            if (ownerContext == null) {
                Method method = Context.class.getMethod("createContextAsUser", UserHandle.class, int.class);
                ownerContext = (Context) method.invoke(this, UserHandle.getUserHandleForUid(0), 0);
            }
            PackageManager pm = ownerContext.getPackageManager();

            try {
                List<ApplicationInfo> installed = pm.getInstalledApplications(0);
                boolean listed = false;
                for (ApplicationInfo info : installed) {
                    if (getPackageName().equals(info.packageName)) { listed = true; break; }
                }
                line.append(" listQuery=OK listCount=").append(installed.size())
                    .append(" packageInList=").append(listed);
            } catch (Throwable t) {
                line.append(" listQuery=ERROR:").append(errorName(t));
            }

            try {
                ApplicationInfo target = pm.getApplicationInfo(getPackageName(), 0);
                int targetUid = target.uid;
                line.append(" directLookup=FOUND targetUid=").append(targetUid)
                    .append(" targetUserId=").append(targetUid / 100000)
                    .append(" targetAppId=").append(targetUid % 100000);
            } catch (Throwable t) {
                line.append(" directLookup=NOT_FOUND_OR_FILTERED error=").append(errorName(t));
            }
        } catch (Throwable t) {
            line.append(" crossUserContext=ERROR:").append(errorName(t));
            ownerContext = null;
        }
        append(line.toString());
    }

    private String errorName(Throwable t) {
        Throwable cause = t;
        while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
        return cause.getClass().getSimpleName() + "(" + String.valueOf(cause.getMessage()).replace('\n', ' ') + ")";
    }

    private synchronized void append(String message) {
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date());
        String entry = stamp + " " + message + "\n";
        File file = new File(getFilesDir(), LOG_NAME);
        try (FileOutputStream out = new FileOutputStream(file, true)) {
            out.write(entry.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (Exception ignored) { }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Cross-user Probe", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Persistent notification while package visibility is monitored");
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);
        return builder.setContentTitle("Cross-user Probe")
            .setContentText("Monitoring Owner package visibility")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .build();
    }

    @Override public void onDestroy() {
        monitoring = false;
        handler.removeCallbacks(poll);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
