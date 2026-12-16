package cz.eltar.mail;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class AppStore {
    public static final Object LOCK = new Object();
    private static final String KEY_ALIAS = "eltar_mail_aes_v1";
    private AppStore() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("mail_settings_v1", Context.MODE_PRIVATE);
    }

    public static List<Account> all(Context c) {
        synchronized (LOCK) {
            List<Account> accounts = new ArrayList<>();
            try {
                JSONArray ja = new JSONArray(prefs(c).getString("accounts", "[]"));
                for (int i = 0; i < ja.length(); i++) accounts.add(Account.fromJson(ja.getJSONObject(i)));
            } catch (Exception ignored) { /* A damaged database will not reveal a password. */ }
            return accounts;
        }
    }

    public static Account byId(Context c, String id) {
        for (Account a : all(c)) if (a.id.equals(id)) return a;
        return null;
    }

    public static void save(Context c, Account account) {
        synchronized (LOCK) {
            List<Account> list = all(c);
            boolean found = false;
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).id.equals(account.id)) { list.set(i, account); found = true; break; }
            }
            if (!found) list.add(account);
            write(c, list);
        }
    }

    public static void delete(Context c, String id) {
        synchronized (LOCK) {
            List<Account> list = all(c);
            Account gone = null;
            for (Account a : list) if (a.id.equals(id)) gone = a;
            list.removeIf(a -> a.id.equals(id));
            write(c, list);
            if (gone != null && !gone.iconFilename.isEmpty())
                c.deleteFile(gone.iconFilename);
        }
    }

    private static void write(Context c, List<Account> accounts) {
        try {
            JSONArray j = new JSONArray();
            for (Account a : accounts) j.put(a.toJson());
            if (!prefs(c).edit().putString("accounts", j.toString()).commit())
                throw new IllegalStateException("Nelze uložit nastavení.");
        } catch (Exception e) { throw new IllegalStateException("Nelze uložit nastavení.", e); }
    }

    private static SecretKey aesKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) return (SecretKey) ks.getKey(KEY_ALIAS, null);
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256).build());
        return kg.generateKey();
    }

    public static String encrypt(String plaintext) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, aesKey());
        byte[] iv = cipher.getIV();
        byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        byte[] packed = new byte[iv.length + ciphertext.length];
        System.arraycopy(iv, 0, packed, 0, iv.length);
        System.arraycopy(ciphertext, 0, packed, iv.length, ciphertext.length);
        return Base64.encodeToString(packed, Base64.NO_WRAP);
    }

    public static String decrypt(String packedText) throws Exception {
        byte[] data = Base64.decode(packedText, Base64.NO_WRAP);
        if (data.length < 29) throw new IllegalArgumentException("Poškozené přihlašovací údaje.");
        byte[] iv = new byte[12];
        System.arraycopy(data, 0, iv, 0, 12);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, aesKey(), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(data, 12, data.length - 12), StandardCharsets.UTF_8);
    }
}
