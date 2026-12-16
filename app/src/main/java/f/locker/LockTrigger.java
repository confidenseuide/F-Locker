package f.locker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.session.MediaSession;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.app.KeyguardManager;

public class LockTrigger {

    public static final int NOTIFICATION_ID = 1001;
    private static BroadcastReceiver screenOnReceiver;
    private static MediaSession activeMediaSession;
        
    public static void registerScreenOnReceiver(Context context) {
        if (screenOnReceiver != null) return;

        Context appContext = context.getApplicationContext();
        screenOnReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_ON.equals(action)) {
                    if (SecurityPrefs.hasMainPassword(ctx)) {
                        MyDeviceAdminReceiver.setMaxFailedPasswords(ctx, 1);                                        
                        showLockerFullScreen(ctx);
                    }
                } else if (Intent.ACTION_SCREEN_OFF.equals(action) && SecurityPrefs.hasMainPassword(ctx)) {
                    MyDeviceAdminReceiver.setMaxFailedPasswords(ctx, 1);                         
                }
            }
        };

        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) {
            appContext.registerReceiver(screenOnReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            appContext.registerReceiver(screenOnReceiver, filter);
        }
    }

    public static void showLockerFullScreen(Context context) {        
    Context appContext = context.getApplicationContext();
    NotificationManager notificationManager = (NotificationManager) appContext.getSystemService(Context.NOTIFICATION_SERVICE);
    if (notificationManager == null) return;

    String baseChannelId = "locker_fsi_silent";
    String channelId = baseChannelId;

    NotificationChannel activeChannel = null;

    for (NotificationChannel ch : notificationManager.getNotificationChannels()) {
        if (ch.getId().startsWith(baseChannelId)) {
              if (ch.getImportance() == NotificationManager.IMPORTANCE_NONE) {
                   notificationManager.deleteNotificationChannel(ch.getId());
              } else {
                  activeChannel = ch;
              }
        }
    }

    if (activeChannel != null) {
        channelId = activeChannel.getId();
    } else {
      channelId = baseChannelId + "_" + System.currentTimeMillis();
      NotificationChannel newChannel = new NotificationChannel(
                channelId,
                "lock",
                 NotificationManager.IMPORTANCE_HIGH
          );
      newChannel.setSound(null, null);
      newChannel.enableVibration(false);
      notificationManager.createNotificationChannel(newChannel);
    }
    
    Intent fullScreenIntent = new Intent(appContext, LockerActivity.class);
    fullScreenIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

    PendingIntent fullScreenPendingIntent = PendingIntent.getActivity(
            appContext,
            0,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
    );

    releaseMediaSession();
    activeMediaSession = new MediaSession(appContext, "LockerMediaSession");
    activeMediaSession.setActive(true);

    Notification.Builder builder = new Notification.Builder(appContext, channelId);

    Notification notification = builder
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("")
            .setContentText("")
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setStyle(new Notification.MediaStyle().setMediaSession(activeMediaSession.getSessionToken()))
            .build();

    notificationManager.notify(NOTIFICATION_ID, notification);

    new Handler(Looper.getMainLooper()).postDelayed(() -> cancelNotification(appContext), 1500);
    }

    public static void cancelNotification(Context context) {
        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.cancel(NOTIFICATION_ID);
        }
        releaseMediaSession();
    }

    private static void releaseMediaSession() {
        if (activeMediaSession != null) {
            try {
                activeMediaSession.setActive(false);
                activeMediaSession.release();
            } catch (Exception ignored) {
            }
            activeMediaSession = null;
        }
    }
}
