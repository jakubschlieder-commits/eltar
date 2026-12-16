package cz.eltar.mail;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Minimal read-only IMAP client. Sends LOGIN, EXAMINE, UID SEARCH and UID FETCH.
 * It never requests bodies, subjects, senders, attachments and never marks mail as read.
 */
public final class ImapClient implements Closeable {
    private static final Pattern UIDVALIDITY = Pattern.compile("\\[UIDVALIDITY\\s+(\\d+)\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern UIDNEXT = Pattern.compile("\\[UIDNEXT\\s+(\\d+)\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern FETCH = Pattern.compile("\\bUID\\s+(\\d+)\\s+INTERNALDATE\\s+\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern FETCH_REVERSED = Pattern.compile("\\bINTERNALDATE\\s+\"([^\"]+)\"\\s+UID\\s+(\\d+)", Pattern.CASE_INSENSITIVE);
    private final SSLSocket socket;
    private final BufferedReader reader;
    private final BufferedWriter writer;
    private int seq = 0;

    public static final class Mail {
        public long uid; public long internalDate;
        Mail(long uid, long internalDate) { this.uid = uid; this.internalDate = internalDate; }
    }
    public static final class Result {
        public long uidValidity;
        public long uidNext;
        public final List<Mail> recent = new ArrayList<>();
    }

    public ImapClient(String host) throws Exception {
        socket = (SSLSocket) SSLSocketFactory.getDefault().createSocket();
        socket.setSoTimeout(20000);
        SSLParameters params = socket.getSSLParameters();
        params.setEndpointIdentificationAlgorithm("HTTPS"); // Enforce hostname verification.
        socket.setSSLParameters(params);
        socket.connect(new java.net.InetSocketAddress(host, 993), 20000);
        socket.startHandshake(); // Never allow plaintext or ignore a bad certificate.
        reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
        String greeting = readLine();
        if (!greeting.startsWith("* OK")) throw new IllegalStateException("IMAP server odmítl spojení.");
    }

    private String readLine() throws Exception {
        String line = reader.readLine();
        if (line == null) throw new IllegalStateException("Spojení bylo přerušeno.");
        if (line.length() > 2000000) throw new IllegalStateException("Odpověď serveru je příliš dlouhá.");
        if (line.startsWith("* BYE")) throw new IllegalStateException("IMAP server ukončil spojení.");
        return line;
    }

    private static String quote(String text) {
        if (text.indexOf('\r') >= 0 || text.indexOf('\n') >= 0 || text.indexOf('\0') >= 0)
            throw new IllegalArgumentException("Nepovolený znak v přihlašovacích údajích.");
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private List<String> command(String cmd) throws Exception {
        String tag = "A" + (++seq);
        writer.write(tag + " " + cmd + "\r\n"); writer.flush();
        ArrayList<String> response = new ArrayList<>();
        int bytes = 0;
        while (true) {
            String line = readLine();
            bytes += line.length();
            if (bytes > 5000000) throw new IllegalStateException("IMAP odpověď překročila limit.");
            if (line.startsWith(tag + " ")) {
                if (!line.regionMatches(true, tag.length() + 1, "OK", 0, 2))
                    throw new IllegalStateException("IMAP server odmítl požadavek.");
                return response;
            }
            response.add(line);
        }
    }

    public Result inspect(String email, String password) throws Exception {
        command("LOGIN " + quote(email) + " " + quote(password));
        Result r = new Result();
        for (String line : command("EXAMINE INBOX")) {
            Matcher v = UIDVALIDITY.matcher(line);
            if (v.find()) r.uidValidity = Long.parseLong(v.group(1));
            Matcher n = UIDNEXT.matcher(line);
            if (n.find()) r.uidNext = Long.parseLong(n.group(1));
        }
        if (r.uidValidity == 0) throw new IllegalStateException("Server nevrátil UIDVALIDITY.");
        if (r.uidNext == 0) {
            // Some servers omit UIDNEXT on EXAMINE; use last message UID as fallback.
            for (String line : command("FETCH * (UID)")) {
                Matcher u = Pattern.compile("\\bUID\\s+(\\d+)", Pattern.CASE_INSENSITIVE).matcher(line);
                if (u.find()) r.uidNext = Math.max(r.uidNext, Long.parseLong(u.group(1)) + 1);
            }
            if (r.uidNext == 0) r.uidNext = 1; // Empty inbox.
        }
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        cal.add(Calendar.DAY_OF_MONTH, -2);
        String date = new SimpleDateFormat("dd-MMM-yyyy", Locale.US).format(cal.getTime());
        ArrayList<Long> ids = new ArrayList<>();
        for (String line : command("UID SEARCH SINCE " + date)) {
            if (!line.regionMatches(true, 0, "* SEARCH", 0, 8)) continue;
            String[] parts = line.substring(8).trim().split("\\s+");
            for (String p : parts) {
                if (!p.isEmpty() && p.matches("[0-9]+")) ids.add(Long.parseLong(p));
            }
        }
        // Batches keep responses moderate even for a busy company inbox.
        for (int i = 0; i < ids.size(); i += 100) {
            StringBuilder query = new StringBuilder();
            for (int j = i; j < Math.min(ids.size(), i + 100); j++) {
                if (query.length() > 0) query.append(',');
                query.append(ids.get(j));
            }
            for (String line : command("UID FETCH " + query + " (UID INTERNALDATE)")) {
                Matcher m = FETCH.matcher(line);
                String dateText = null;
                long uid = 0;
                if (m.find()) { uid = Long.parseLong(m.group(1)); dateText = m.group(2); }
                else {
                    m = FETCH_REVERSED.matcher(line);
                    if (m.find()) { uid = Long.parseLong(m.group(2)); dateText = m.group(1); }
                }
                if (dateText != null) {
                    try {
                        SimpleDateFormat df = new SimpleDateFormat("dd-MMM-yyyy HH:mm:ss Z", Locale.US);
                        df.setLenient(false);
                        Date d = df.parse(dateText.replaceFirst("^\\s", "0"));
                        if (d != null) r.recent.add(new Mail(uid, d.getTime()));
                    } catch (Exception ignored) { /* malformed date ignored, not miscounted */ }
                }
            }
        }
        return r;
    }

    @Override public void close() {
        try { command("LOGOUT"); } catch (Exception ignored) {}
        try { socket.close(); } catch (Exception ignored) {}
    }
}
