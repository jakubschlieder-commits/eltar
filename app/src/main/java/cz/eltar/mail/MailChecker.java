package cz.eltar.mail;

import android.content.Context;
import java.util.Calendar;
import java.util.List;

/** Serializes checks so manual and periodic runs cannot generate duplicate alerts. */
public final class MailChecker {
    private static final Object CHECK_LOCK = new Object();
    static volatile Runnable onFinished;
    private MailChecker() {}

    public static void checkAll(Context context) {
        synchronized (CHECK_LOCK) {
            Context c = context.getApplicationContext();
            List<Account> accounts = AppStore.all(c);
            for (Account old : accounts) {
                if (old.paused) continue;
                checkOne(c, old);
            }
            new android.os.Handler(c.getMainLooper()).post(() -> {
                Runnable refresh = onFinished;
                if (refresh != null) refresh.run();
            });
        }
    }

    private static void checkOne(Context c, Account snapshot) {
        try {
            String password = AppStore.decrypt(snapshot.passwordEncrypted);
            ImapClient.Result result;
            try (ImapClient imap = new ImapClient(snapshot.host)) {
                result = imap.inspect(snapshot.email, password);
            }
            final long now = System.currentTimeMillis();
            Calendar localMidnight = Calendar.getInstance();
            localMidnight.set(Calendar.HOUR_OF_DAY, 0);
            localMidnight.set(Calendar.MINUTE, 0);
            localMidnight.set(Calendar.SECOND, 0);
            localMidnight.set(Calendar.MILLISECOND, 0);
            final long startOfToday = localMidnight.getTimeInMillis();
            int arrivedToday = 0;
            int newMessages = 0;
            long highestReturnedUid = 0;
            for (ImapClient.Mail message : result.recent) {
                highestReturnedUid = Math.max(highestReturnedUid, message.uid);
                if (message.internalDate >= startOfToday && message.internalDate <= now + 300000L)
                    arrivedToday++;
                // A message delivered shortly before midnight must still trigger a notification
                // even though it no longer belongs to today's counter.
                if (snapshot.initialized && result.uidValidity == snapshot.uidValidity
                        && message.uid > snapshot.lastUid) newMessages++;
            }
            synchronized (AppStore.LOCK) {
                Account latest = AppStore.byId(c, snapshot.id);
                if (latest == null || latest.paused || !latest.email.equals(snapshot.email)
                        || !latest.host.equals(snapshot.host)
                        || !latest.passwordEncrypted.equals(snapshot.passwordEncrypted)) return;
                // If this account was reset while checking, do not alert on existing emails.
                if (!latest.initialized || latest.uidValidity != snapshot.uidValidity
                        || latest.lastUid != snapshot.lastUid) newMessages = 0;
                latest.initialized = true;
                latest.uidValidity = result.uidValidity;
                latest.lastUid = Math.max(highestReturnedUid, Math.max(0, result.uidNext - 1));
                latest.countToday = arrivedToday;
                latest.lastSuccess = now; latest.lastCheck = now;
                latest.failureCount = 0; latest.lastError = "";
                AppStore.save(c, latest);
                if (newMessages > 0) {
                    try { Notices.newMail(c, latest, newMessages); }
                    catch (RuntimeException ignored) { /* Notification failure must not invalidate the IMAP result. */ }
                }
            }
        } catch (Exception e) {
            synchronized (AppStore.LOCK) {
                Account latest = AppStore.byId(c, snapshot.id);
                if (latest == null || latest.paused || !latest.email.equals(snapshot.email)
                        || !latest.host.equals(snapshot.host) ||
                        !latest.passwordEncrypted.equals(snapshot.passwordEncrypted)) return;
                latest.lastCheck = System.currentTimeMillis();
                latest.failureCount++;
                latest.lastError = "Nepodařilo se zkontrolovat poštu";
                AppStore.save(c, latest);
                // Avoid spamming on momentary Wi-Fi outages; alert on third failure only.
                if (latest.failureCount == 3) {
                    try { Notices.error(c, latest); }
                    catch (RuntimeException ignored) { /* Continue monitoring remaining accounts. */ }
                }
            }
        }
    }
}
