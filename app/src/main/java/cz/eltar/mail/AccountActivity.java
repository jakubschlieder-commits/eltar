package cz.eltar.mail;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.Patterns;
import android.view.Gravity;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;
import java.io.FileOutputStream;

public class AccountActivity extends Activity {
    private Account editing;
    private EditText name, email, host, password, url;
    private Bitmap selectedIcon;
    private TextView iconButton;
    private static final int PICK_ICON = 402;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Ui.BG); getWindow().setNavigationBarColor(Ui.BG);
        String id = getIntent().getStringExtra("account_id");
        editing = id == null ? null : AppStore.byId(this, id);
        createUi();
    }
    private void label(LinearLayout l, String caption) {
        l.addView(Ui.label(this, caption, 13, Ui.MUTED, true)); Ui.vSpace(this,l,5);
    }
    private void control(LinearLayout l, EditText e) {
        l.addView(e, Ui.lp(this, -1, 50)); Ui.vSpace(this,l,14);
    }
    private void createUi() {
        LinearLayout root = Ui.col(this); root.setBackgroundColor(Ui.BG);
        if (Build.VERSION.SDK_INT >= 35) root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(0,bars.top,0,bars.bottom); return insets;
        });
        setContentView(root);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        root.addView(scroll);
        LinearLayout content = Ui.col(this); Ui.padding(this, content, 20, 24, 20, 32);
        scroll.addView(content);
        TextView title = Ui.label(this, editing == null ? "Přidat schránku" : "Upravit schránku", 25, Ui.TEXT, true);
        content.addView(title);
        Ui.vSpace(this, content, 18);
        iconButton = Ui.button(this, "▣  Vybrat vlastní ikonu (volitelné)", Ui.CARD);
        iconButton.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(i, "Vybrat ikonu"), PICK_ICON);
        });
        content.addView(iconButton, Ui.lp(this,-1,48));
        Ui.vSpace(this,content,18);
        label(content,"NÁZEV SCHRÁNKY");
        name = Ui.entry(this,"Například LOKIN",InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        control(content,name);
        label(content,"E-MAILOVÁ ADRESA");
        email = Ui.entry(this,"info@domena.cz",InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        control(content,email);
        label(content,"RYCHLÁ PŘEDVOLBA");
        LinearLayout presets = Ui.row(this);
        addPreset(presets,"Seznam", "imap.seznam.cz", "https://email.seznam.cz");
        addPreset(presets,"Centrum", "imap.centrum.cz", "https://webmail.centrum.cz");
        addPreset(presets,"WEDOS", "imap.wedos.net", "");
        content.addView(presets, Ui.lp(this,-1,42));
        Ui.vSpace(this,content,16);
        label(content,"IMAP SERVER (SSL, PORT 993)");
        host = Ui.entry(this,"imap.domena.cz",InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        control(content,host);
        label(content,"HESLO KE SCHRÁNCE");
        password = Ui.entry(this,editing == null ? "Heslo nebo heslo pro aplikaci" : "Ponechat prázdné = beze změny",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        control(content,password);
        label(content,"ADRESA WEBMAILU PRO OTEVŘENÍ V PROHLÍŽEČI");
        url = Ui.entry(this,"https://webmail.domena.cz",InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        control(content,url);
        TextView note = Ui.label(this,"Aplikace čte pouze technické údaje pro zjištění počtu doručených zpráv. Nečte jejich obsah ani je neoznačuje jako přečtené. Heslo zůstává šifrované v tomto telefonu.",12,Ui.MUTED,false);
        content.addView(note); Ui.vSpace(this,content,20);
        TextView save = Ui.button(this, editing == null ? "Přidat a začít hlídat" : "Uložit změny", Ui.BLUE);
        content.addView(save,Ui.lp(this,-1,52));
        save.setOnClickListener(v -> save());
        TextView cancel = Ui.button(this,"Zrušit",Ui.CARD);
        LinearLayout.LayoutParams cp = Ui.lp(this,-1,46); cp.topMargin = Ui.dp(this,10);
        content.addView(cancel,cp); cancel.setOnClickListener(v -> finish());
        if (editing != null) {
            name.setText(editing.name); email.setText(editing.email); host.setText(editing.host);
            url.setText(editing.webUrl);
            if (!editing.iconFilename.isEmpty()) iconButton.setText("✓ Vlastní ikona je nastavena");
        }
    }

    private void addPreset(LinearLayout parent, String title, String hostname, String webmail) {
        TextView b = Ui.button(this,title,Ui.CARD); b.setTextSize(12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,-1,1);
        lp.rightMargin = Ui.dp(this,6);
        parent.addView(b,lp);
        b.setOnClickListener(v -> {
            host.setText(hostname);
            if (!webmail.isEmpty() && url.getText().toString().trim().isEmpty()) url.setText(webmail);
        });
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if (requestCode == PICK_ICON && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                Uri location = data.getData();
                BitmapFactory.Options info = new BitmapFactory.Options();
                info.inJustDecodeBounds = true;
                try (InputStream in = getContentResolver().openInputStream(location)) {
                    BitmapFactory.decodeStream(in, null, info);
                }
                if (info.outWidth <= 0 || info.outHeight <= 0)
                    throw new IllegalStateException("Neznámý formát obrázku");
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 1;
                while (Math.max(info.outWidth,info.outHeight)/opts.inSampleSize > 768)
                    opts.inSampleSize *= 2;
                Bitmap bitmap;
                try (InputStream in = getContentResolver().openInputStream(location)) {
                    bitmap = BitmapFactory.decodeStream(in, null, opts);
                }
                if (bitmap == null) throw new IllegalStateException("Obrázek nelze načíst");
                // Center crop and scale; only the small icon is kept inside the app.
                int size = Math.min(bitmap.getWidth(),bitmap.getHeight());
                Bitmap cropped = Bitmap.createBitmap(bitmap, (bitmap.getWidth()-size)/2, (bitmap.getHeight()-size)/2,size,size);
                selectedIcon = Bitmap.createScaledBitmap(cropped,192,192,true);
                iconButton.setText("✓ Ikona vybrána");
            } catch (Exception e) { Toast.makeText(this,"Obrázek se nepodařilo načíst",Toast.LENGTH_LONG).show(); }
        }
    }

    private void save() {
        String n = name.getText().toString().trim();
        String e = email.getText().toString().trim();
        String h = host.getText().toString().trim();
        String pw = password.getText().toString();
        String u = url.getText().toString().trim();
        if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
            email.setError("Zadej platnou e-mailovou adresu."); return;
        }
        if (h.isEmpty() || h.contains("/") || h.contains(":") || h.contains(" ") || h.contains("@")) {
            host.setError("Zadej název IMAP serveru bez protokolu a portu."); return;
        }
        if (editing == null && pw.isEmpty()) {
            password.setError("Zadej heslo ke schránce."); return;
        }
        if (u.isEmpty()) {
            url.setError("Zadej adresu webmailu, která se otevře po klepnutí na schránku."); return;
        }
        if (!u.contains("://")) u = "https://" + u;
        Uri parsed = Uri.parse(u);
        if (!"https".equalsIgnoreCase(parsed.getScheme()) || parsed.getHost() == null) {
            url.setError("Zadej zabezpečenou https:// adresu."); return;
        }
        try {
            Account a = editing == null ? new Account() : editing;
            boolean changed = editing != null && (!e.equals(a.email) || !h.equals(a.host) || !pw.isEmpty());
            a.name = n; a.email = e; a.host = h; a.webUrl = u;
            if (!pw.isEmpty()) a.passwordEncrypted = AppStore.encrypt(pw);
            if (changed) a.resetSync();
            if (selectedIcon != null) {
                String previousIcon = a.iconFilename;
                String filename = "icon_" + a.id + ".webp";
                try (FileOutputStream out = openFileOutput(filename, MODE_PRIVATE)) {
                    if (!selectedIcon.compress(Bitmap.CompressFormat.WEBP,82,out))
                        throw new IllegalStateException("Ikonu nelze uložit");
                }
                a.iconFilename = filename;
                if (!previousIcon.isEmpty() && !previousIcon.equals(filename)) deleteFile(previousIcon);
            }
            AppStore.save(this,a);
            MailJobService.ensureScheduled(this);
            Toast.makeText(this, "Schránka uložena", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        } catch (Exception ex) {
            Toast.makeText(this,"Nastavení se nepodařilo uložit",Toast.LENGTH_LONG).show();
        }
    }
}
