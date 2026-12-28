package vn.sanlich;
import android.app.*;
import android.content.SharedPreferences;
import android.media.*;
import android.os.*;
import android.service.notification.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

public class Listener extends NotificationListenerService {
    static final Map<String, PendingIntent> open = new HashMap<>();
    static final Map<String, Notification.Action> reply = new HashMap<>();
    private final Map<String, Long> seen = new HashMap<>();

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (!"com.zing.zalo".equals(sbn.getPackageName())) return;
        SharedPreferences p = getSharedPreferences("cfg", MODE_PRIVATE);
        if (!p.getBoolean("on", false)) return;

        Bundle e = sbn.getNotification().extras;
        CharSequence title = e.getCharSequence(Notification.EXTRA_TITLE, "Zalo");
        CharSequence text = e.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (text == null) text = e.getCharSequence(Notification.EXTRA_TEXT);
        // lấy tin mới nhất nếu thông báo gộp nhiều tin
        Parcelable[] msgs = e.getParcelableArray(Notification.EXTRA_MESSAGES);
        CharSequence[] lines = e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (msgs != null && msgs.length > 0)
            text = ((Bundle) msgs[msgs.length - 1]).getCharSequence("text");
        else if (lines != null && lines.length > 0) text = lines[lines.length - 1];
        if (text == null) return;

        String msg = text.toString();
        String want = p.getString("want", "");
        // để trống từ khoá: nhận mọi tin có ghi giá
        boolean ok = want.trim().isEmpty()
                ? msg.matches("(?is).*\\d\\s*k\\b.*") && !Filter.has(Filter.clean(msg), p.getString("skip", ""))
                : Filter.match(msg, want, p.getString("skip", ""));
        if (!ok) return;

        long now = System.currentTimeMillis();
        String key = title + msg;
        Long last = seen.get(key);
        if (last != null && now - last < 60000) return;
        seen.put(key, now);

        String id = String.valueOf(now);
        Notification n = sbn.getNotification();
        open.put(id, n.contentIntent);
        if (n.actions != null)
            for (Notification.Action act : n.actions)
                if (act.getRemoteInputs() != null) reply.put(id, act);
        try {
            JSONArray old = new JSONArray(p.getString("cards", "[]"));
            JSONArray list = new JSONArray().put(new JSONObject()
                    .put("id", id).put("group", title.toString()).put("msg", msg)
                    .put("time", new SimpleDateFormat("HH:mm", Locale.US).format(new Date(now))));
            for (int i = 0; i < Math.min(old.length(), 29); i++) list.put(old.get(i));
            p.edit().putString("cards", list.toString()).apply();
        } catch (JSONException ex) { return; }

        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel("lich", "Lịch xe", NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        ch.enableVibration(true);
        nm.createNotificationChannel(ch);
        nm.notify((int) now, new Notification.Builder(this, "lich")
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("CÓ LỊCH: " + title)
                .setContentText(msg)
                .setStyle(new Notification.BigTextStyle().bigText(msg))
                .setContentIntent(sbn.getNotification().contentIntent)
                .setAutoCancel(true).build());
    }
}
