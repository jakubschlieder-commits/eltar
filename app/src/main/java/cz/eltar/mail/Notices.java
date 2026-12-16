package cz.eltar.mail;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;

public final class Notices {
    private static final String CHANNEL_NEW = "eltar_mail_new";
    private static final String CHANNEL_ERROR = "eltar_mail_errors";
    private Notices() {}

    public static void init(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel newChannel = new NotificationChannel(CHANNEL_NEW, "Nové e-maily", NotificationManager.IMPORTANCE_DEFAULT);
        newChannel.setDescription("Upozornění při doručení nových e-mailů");
        NotificationChannel errorChannel = new NotificationChannel(CHANNEL_ERROR, "Chyby spojení", NotificationManager.IMPORTANCE_DEFAULT);
        errorChannel.setDescription("Upozornění při opakovaném selhání kontroly schránky");
        nm.createNotificationChannel(newChannel); nm.createNotificationChannel(errorChannel);
    }

    private static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    public static void newMail(Context c, Account a, int amount) {
        if (!allowed(c)) return;
        String title = amount == 1 ? "ELTAR Mail – nový e-mail" : "ELTAR Mail – nové e-maily";
        String body = amount == 1 ? "Schránka: " + a.displayName()
                : a.displayName() + ": " + amount + (amount <= 4 ? " nové e-maily" : " nových e-mailů");
        send(c, CHANNEL_NEW, a.id.hashCode(), title, body, a.webUrl, a.id);
    }

    public static void error(Context c, Account a) {
        if (!allowed(c)) return;
        send(c, CHANNEL_ERROR, a.id.hashCode() ^ 0x7f7f7f7f, "ELTAR Mail – chyba", a.displayName() + ": kontrola schránky opakovaně selhala.", "", a.id + "error");
    }

    private static void send(Context c, String channel, int id, String title, String body, String webUrl, String requestId) {
        Intent i;
        if (webUrl != null && webUrl.startsWith("https://")) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse(webUrl));
        } else {
            i = new Intent(c, MainActivity.class);
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, requestId.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, channel)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setColor(Color.rgb(41, 146, 250))
                .setContentTitle(title).setContentText(body)
                .setContentIntent(pi).setAutoCancel(true).build();
        ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id, n);
    }
}
