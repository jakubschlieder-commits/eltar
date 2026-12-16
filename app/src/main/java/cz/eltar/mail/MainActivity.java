package cz.eltar.mail;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.FileInputStream;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

public class MainActivity extends Activity {
    private LinearLayout root;
    private boolean running = false;
    private ScrollView scroll;
    private TextView pill;
    private boolean failed;
    private ConnectivityManager connectivity;
    private final android.os.Handler statusHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable statusRefresh = new Runnable() {
        @Override public void run() {
            updateStatus();
            statusHandler.postDelayed(this, 2000);
        }
    };
    private final ConnectivityManager.NetworkCallback networkCallback = new ConnectivityManager.NetworkCallback() {
        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities caps) { updateStatus(); }
        @Override public void onLost(Network n) { updateStatus(); }
    };
    private final Runnable periodicRefresh = () -> {
        if (!isFinishing() && !isDestroyed() && !running) render();
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Ui.BG); getWindow().setNavigationBarColor(Ui.BG);
        Notices.init(this);
        MailJobService.ensureScheduled(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            getWindow().getDecorView().post(() -> requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100));
        }
        connectivity = getSystemService(ConnectivityManager.class);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
        connectivity.registerDefaultNetworkCallback(networkCallback, new android.os.Handler(getMainLooper()));
        MailChecker.onFinished = periodicRefresh;
        statusHandler.removeCallbacks(statusRefresh);
        statusHandler.postDelayed(statusRefresh, 2000);
    }

    @Override protected void onPause() {
        if (MailChecker.onFinished == periodicRefresh) MailChecker.onFinished = null;
        statusHandler.removeCallbacks(statusRefresh);
        connectivity.unregisterNetworkCallback(networkCallback);
        super.onPause();
    }

    private void updateStatus() {
        NetworkCapabilities caps = connectivity.getNetworkCapabilities(connectivity.getActiveNetwork());
        boolean online = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        boolean error = failed || !online;
        String label = error ? "●  CHYBA" : "●  OK";
        String description = !online ? "CHYBA – bez internetu" :
                failed ? "CHYBA – kontrola schránky se nezdařila" : "OK";
        if (!label.contentEquals(pill.getText())) {
            pill.setText(label);
            pill.setTextColor(error ? Ui.RED : Ui.GREEN);
        }
        if (!description.contentEquals(pill.getContentDescription() == null ? "" : pill.getContentDescription()))
            pill.setContentDescription(description);
    }

    private void addAccount() { startActivityForResult(new Intent(this, AccountActivity.class), 201); }
    private void editAccount(Account a) {
        Intent i = new Intent(this, AccountActivity.class);
        i.putExtra("account_id", a.id);
        startActivityForResult(i, 201);
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 201 && resultCode == RESULT_OK) manualCheck();
    }

    private String time(long millis) {
        if (millis == 0) return "zatím neproběhla";
        return DateFormat.format("dd.MM. HH:mm", new Date(millis)).toString();
    }

    private boolean isToday(long millis) {
        if (millis <= 0) return false;
        Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        return millis >= start.getTimeInMillis();
    }

    private String todayCount(int n) {
        if (n == 1) return "Dnes přišel 1 e-mail";
        if (n >= 2 && n <= 4) return "Dnes přišly " + n + " e-maily";
        return "Dnes přišlo " + n + " e-mailů";
    }

    private void render() {
        List<Account> accounts = AppStore.all(this);
        root = Ui.col(this); root.setBackgroundColor(Ui.BG);
        if (Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                v.setPadding(0,bars.top,0,bars.bottom);
                return insets;
            });
        }
        setContentView(root);
        int previousY = scroll == null ? 0 : scroll.getScrollY();
        scroll = new ScrollView(this);
        if (previousY > 0) scroll.post(() -> scroll.scrollTo(0, previousY));
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout body = Ui.col(this); Ui.padding(this, body, 17, 18, 17, 24);
        scroll.addView(body);
        long lastCheck = 0;
        failed = false;
        for (Account a : accounts) {
            if (a.paused) continue;
            failed |= a.failureCount > 0;
            lastCheck = Math.max(lastCheck, a.lastCheck);
        }
        addHeader(body);
        Ui.vSpace(this, body, 19);
        addCheckCard(body, lastCheck);
        Ui.vSpace(this, body, 17);
        View line = new View(this);
        line.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x00304C68, 0xFF365472, 0x00304C68}));
        body.addView(line, Ui.lp(this, -1, 1));
        Ui.vSpace(this, body, 17);
        if (accounts.isEmpty()) {
            TextView empty = Ui.label(this, "Zatím nehlídáš žádnou schránku.\n\nV nastavení vyber „Přidat schránku“.", 16, Ui.MUTED, false);
            empty.setGravity(Gravity.CENTER); Ui.padding(this, empty, 24, 28, 24, 28);
            empty.setBackground(Ui.bg(this, Ui.CARD, 18, Ui.BLUE, 1));
            body.addView(empty, Ui.lp(this, -1, -2));
        } else {
            for (Account a : accounts) {
                addAccountCard(body, a);
                Ui.vSpace(this, body, 10);
            }
        }
    }

    private void addHeader(LinearLayout body) {
        LinearLayout header = Ui.row(this);
        ImageView brand = new ImageView(this);
        brand.setImageResource(R.drawable.eltar_mail);
        brand.setContentDescription("ELTAR Mail");
        brand.setScaleType(ImageView.ScaleType.FIT_START);
        header.addView(brand, new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1));
        pill = Ui.label(this, "", 13, Ui.GREEN, true);
        Ui.padding(this, pill, 12, 8, 12, 8);
        pill.setBackground(Ui.bg(this, Ui.CARD, 11, 0, 0));
        header.addView(pill, Ui.lp(this, -2, -2));
        updateStatus();
        TextView gear = Ui.label(this, "⚙", 26, Ui.TEXT, true);
        gear.setGravity(Gravity.CENTER);
        gear.setContentDescription("Nastavení");
        LinearLayout.LayoutParams gp = Ui.lp(this, 48, 48); gp.leftMargin = Ui.dp(this, 10);
        header.addView(gear, gp);
        gear.setOnClickListener(v -> {
            new AlertDialog.Builder(this).setTitle("ELTAR Mail")
                .setItems(new String[]{"Přidat schránku", "Zkontrolovat teď", "O aplikaci"}, (d, choice) -> {
                    if (choice == 0) addAccount();
                    else if (choice == 1) manualCheck();
                    else new AlertDialog.Builder(this).setTitle("ELTAR Mail 1.2.4")
                            .setMessage("Jednoduchý lokální hlídač e-mailů. Kontroluje pouze příchod nových zpráv a dnešní počet. Žádné e-maily nečte ani neukládá.\n\nAutomatická kontrola probíhá přibližně každých 30 minut podle možností systému Android. Data neopouštějí telefon ani servery jednotlivých e-mailových služeb.")
                            .setPositiveButton("Rozumím",null).show();
                }).show();
        });
        body.addView(header);
    }

    private void addCheckCard(LinearLayout body, long lastCheck) {
        LinearLayout card = Ui.row(this);
        Ui.padding(this, card, 13, 12, 15, 12);
        card.setBackground(Ui.bg(this, 0xFF132D46, 16, 0xFF398DCC, 1));
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_check_mail);
        Ui.padding(this, icon, 9, 9, 9, 9);
        icon.setBackground(Ui.bg(this, 0xFF164465, 22, 0, 0));
        card.addView(icon, Ui.lp(this, 40, 40));
        LinearLayout content = Ui.col(this);
        Ui.padding(this, content, 12, 0, 5, 0);
        TextView t = Ui.label(this, "Zkontrolovat teď", 18, Ui.TEXT, true);
        String when = lastCheck == 0 ? "Zatím bez kontroly" :
                "Poslední kontrola " + (isToday(lastCheck)
                        ? "dnes v " + DateFormat.format("HH:mm", lastCheck) : time(lastCheck));
        TextView sub = Ui.label(this, running ? "Probíhá kontrola…" : when, 13, 0xFFA8BDD1, false);
        content.addView(t);
        Ui.vSpace(this, content, 2);
        content.addView(sub);
        card.addView(content, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(Ui.label(this, "›", 26, Ui.MUTED, false));
        card.setOnClickListener(v -> manualCheck());
        body.addView(card);
    }

    private void addAccountCard(LinearLayout body, Account a) {
        LinearLayout card = Ui.row(this);
        Ui.padding(this, card, 14, 13, 12, 13);
        card.setBackground(Ui.bg(this, Ui.CARD, 17, Color.rgb(48, 69, 94), 1));
        View symbol = makeSymbol(a);
        card.addView(symbol, Ui.lp(this, 54, 54));
        LinearLayout detail = Ui.col(this);
        Ui.padding(this, detail, 13, 0, 0, 0);
        TextView name = Ui.label(this, a.displayName(), 18, Ui.TEXT, true);
        TextView info = Ui.label(this, a.email, 12, Ui.MUTED, false);
        info.setSingleLine(true); info.setEllipsize(android.text.TextUtils.TruncateAt.END);
        String text;
        int color;
        if (a.paused) { text = "⏸ Pozastaveno"; color = Ui.MUTED; }
        else if (a.failureCount > 0) {
            text = "! Kontrola se nezdařila • " + time(a.lastCheck);
            color = Ui.RED;
        } else if (a.lastSuccess == 0) {
            text = "○ Čeká na první kontrolu"; color = Ui.MUTED;
        } else {
            int n = isToday(a.lastSuccess) ? a.countToday : 0;
            text = "✓ " + todayCount(n);
            color = Ui.GREEN;
        }
        TextView state = Ui.label(this, text, 13, color, false);
        detail.addView(name); Ui.vSpace(this, detail, 2); detail.addView(info);
        Ui.vSpace(this, detail, 4); detail.addView(state);
        card.addView(detail, new LinearLayout.LayoutParams(0, -2, 1));
        TextView arrow = Ui.label(this, "⋮", 28, Ui.MUTED, true);
        arrow.setGravity(Gravity.CENTER);
        arrow.setContentDescription("Nastavení schránky " + a.displayName());
        Ui.padding(this, arrow, 9, 0, 4, 0); card.addView(arrow, Ui.lp(this, 42, 54));
        arrow.setOnClickListener(v -> showAccount(a));
        card.setContentDescription("Otevřít webmail " + a.displayName());
        card.setOnClickListener(v -> openWebmail(a));
        body.addView(card);
    }

    private View makeSymbol(Account a) {
        if (!a.iconFilename.isEmpty()) {
            try (FileInputStream in = openFileInput(a.iconFilename)) {
                Bitmap b = BitmapFactory.decodeStream(in);
                if (b != null) {
                    ImageView img = new ImageView(this);
                    img.setImageBitmap(b); img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    img.setBackground(Ui.bg(this, Color.rgb(33, 54, 76), 50, 0, 0));
                    img.setClipToOutline(true); return img;
                }
            } catch (Exception ignored) {}
        }
        String text = a.host.contains("seznam") ? "S" : a.host.contains("centrum") ? "C" :
                (a.displayName().isEmpty() ? "✉" : a.displayName().substring(0, 1).toUpperCase());
        int color = a.host.contains("seznam") ? Color.rgb(237, 34, 52) :
                a.host.contains("centrum") ? Color.rgb(39, 154, 244) : Ui.BLUE;
        TextView icon = Ui.label(this, text, 25, color, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(Ui.bg(this, Color.rgb(32, 53, 78), 50, 0, 0));
        return icon;
    }

    private void openWebmail(Account a) {
        if (!a.webUrl.startsWith("https://")) {
            Toast.makeText(this, "V nastavení schránky doplň adresu webmailu", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(a.webUrl)));
        } catch (Exception e) {
            Toast.makeText(this, "Webmail nelze otevřít", Toast.LENGTH_SHORT).show();
        }
    }

    private void showAccount(Account old) {
        Account a = AppStore.byId(this, old.id);
        if (a == null) return;
        String[] actions = {"Upravit schránku", a.paused ? "Znovu zapnout hlídání" : "Pozastavit hlídání", "Smazat schránku"};
        LinearLayout dialogTitle = Ui.col(this);
        Ui.padding(this,dialogTitle,24,16,24,12);
        dialogTitle.addView(Ui.label(this,a.displayName(),20,Ui.TEXT,true));
        dialogTitle.addView(Ui.label(this,a.email + " • " + a.host,12,Ui.MUTED,false));
        dialogTitle.addView(Ui.label(this,"Poslední úspěšná kontrola: " + time(a.lastSuccess),12,Ui.MUTED,false));
        if (a.failureCount > 0)
            dialogTitle.addView(Ui.label(this,"! Poslední kontrola se nezdařila. Ověř heslo / IMAP.",12,Ui.RED,false));
        new AlertDialog.Builder(this).setCustomTitle(dialogTitle)
                .setItems(actions, (d, action) -> {
                    if (action == 0) editAccount(a);
                    else if (action == 1) { a.paused = !a.paused; AppStore.save(this,a); render(); }
                    else new AlertDialog.Builder(this).setTitle("Smazat schránku?")
                            .setMessage("Smaže se pouze nastavení hlídání. E-maily na serveru zůstanou beze změny.")
                            .setNegativeButton("Zrušit",null)
                            .setPositiveButton("Smazat",(d2,which)-> {
                                AppStore.delete(this,a.id);
                                render();
                            })
                            .show();
                }).setNegativeButton("Zavřít",null).show();
    }

    private void manualCheck() {
        if (running) return;
        if (AppStore.all(this).isEmpty()) {
            Toast.makeText(this, "Nejdřív přidej schránku v nastavení.", Toast.LENGTH_SHORT).show();
            return;
        }
        running = true; render();
        new Thread(() -> {
            try { MailChecker.checkAll(getApplicationContext()); }
            finally { runOnUiThread(() -> { running = false; if (!isFinishing() && !isDestroyed()) render(); }); }
        },"eltar-mail-manual").start();
    }
}
