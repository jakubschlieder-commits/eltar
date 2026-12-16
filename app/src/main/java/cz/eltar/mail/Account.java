package cz.eltar.mail;

import org.json.JSONException;
import org.json.JSONObject;
import java.util.UUID;

/** No message bodies, subjects, sender addresses or mail headers are stored. */
public class Account {
    public String id = UUID.randomUUID().toString();
    public String name = "";
    public String email = "";
    public String host = "";
    public String passwordEncrypted = "";
    public String webUrl = "";
    public String iconFilename = "";
    public long lastUid = 0;
    public long uidValidity = 0;
    public long lastSuccess = 0;
    public long lastCheck = 0;
    public int countToday = 0;
    public int failureCount = 0;
    public String lastError = "";
    public boolean initialized = false;
    public boolean paused = false;

    public JSONObject toJson() throws JSONException {
        JSONObject j = new JSONObject();
        j.put("id", id); j.put("name", name); j.put("email", email);
        j.put("host", host); j.put("p", passwordEncrypted); j.put("url", webUrl);
        j.put("icon", iconFilename); j.put("lastUid", lastUid);
        j.put("uidValidity", uidValidity); j.put("lastSuccess", lastSuccess);
        j.put("lastCheck", lastCheck); j.put("countToday", countToday);
        j.put("failureCount", failureCount); j.put("lastError", lastError);
        j.put("initialized", initialized); j.put("paused", paused);
        return j;
    }

    public static Account fromJson(JSONObject j) {
        Account a = new Account();
        a.id = j.optString("id", a.id); a.name = j.optString("name");
        a.email = j.optString("email"); a.host = j.optString("host");
        a.passwordEncrypted = j.optString("p"); a.webUrl = j.optString("url");
        a.iconFilename = j.optString("icon"); a.lastUid = j.optLong("lastUid");
        a.uidValidity = j.optLong("uidValidity");
        a.lastSuccess = j.optLong("lastSuccess"); a.lastCheck = j.optLong("lastCheck");
        // Migrate projects saved by version 1.1, where this value had the old name.
        a.countToday = j.has("countToday") ? j.optInt("countToday") : j.optInt("count24h");
        a.failureCount = j.optInt("failureCount");
        a.lastError = j.optString("lastError");
        a.initialized = j.optBoolean("initialized"); a.paused = j.optBoolean("paused");
        return a;
    }

    public String displayName() { return name.trim().isEmpty() ? email : name; }
    public void resetSync() {
        initialized = false; lastUid = 0; uidValidity = 0; lastSuccess = 0;
        lastCheck = 0; countToday = 0; failureCount = 0; lastError = "";
    }
}
