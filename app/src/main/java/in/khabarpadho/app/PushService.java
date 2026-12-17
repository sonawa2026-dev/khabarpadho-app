package in.khabarpadho.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

public class PushService extends FirebaseMessagingService {
    @Override
    public void onMessageReceived(RemoteMessage m) {
        String t = null, b = null;
        if (m.getNotification() != null) {
            t = m.getNotification().getTitle();
            b = m.getNotification().getBody();
        }
        if (t == null) t = m.getData().get("title");
        if (b == null) b = m.getData().get("body");
        if (t == null && b == null) return;
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "news") : new Notification.Builder(this);
        nb.setSmallIcon(R.drawable.ic_stat).setContentTitle(t == null ? "खबर पढ़ो" : t).setContentText(b).setAutoCancel(true).setContentIntent(pi);
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify((int) System.currentTimeMillis(), nb.build());
    }
}
