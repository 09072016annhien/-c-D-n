package vn.sanlich;
import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.util.regex.*;
import org.json.*;

public class MainActivity extends Activity {
    private SharedPreferences p;
    private LinearLayout cards;
    private final SharedPreferences.OnSharedPreferenceChangeListener watch =
            (s, k) -> { if ("cards".equals(k)) draw(); };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = getSharedPreferences("cfg", MODE_PRIVATE);
        LinearLayout box = column();
        box.setPadding(30, 30, 30, 30);
        text(box, "Trợ Lý Tài Xế", 26, 0xFF1F2D4A).setGravity(17);

        Switch on = new Switch(this);
        on.setText("Săn lịch Zalo");
        on.setChecked(p.getBoolean("on", false));
        on.setOnCheckedChangeListener((v, c) -> p.edit().putBoolean("on", c).apply());
        box.addView(on);

        LinearLayout cfg = column();
        cfg.setVisibility(View.GONE);
        button(box, "⚙ Cài đặt", 0xFF5B6B85, () ->
                cfg.setVisibility(cfg.getVisibility() == View.GONE ? View.VISIBLE : View.GONE));
        EditText want = field(cfg, "Từ khoá cần nhận (trống = mọi tin có giá)", "want", "");
        EditText skip = field(cfg, "Từ khoá bỏ qua", "skip", "đã nhận, đã có xe, huỷ");
        EditText say = field(cfg, "Câu trả lời khi nhận cuốc", "say", "Nhận");
        button(cfg, "Lưu", 0xFF285E94, () -> {
            p.edit().putString("want", want.getText().toString())
                    .putString("skip", skip.getText().toString())
                    .putString("say", say.getText().toString()).apply();
            cfg.setVisibility(View.GONE);
        });
        button(cfg, "Cấp quyền đọc thông báo", 0xFF285E94, () ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        box.addView(cfg);

        cards = column();
        box.addView(cards);
        ScrollView s = new ScrollView(this);
        s.setFitsSystemWindows(true);
        s.setBackgroundColor(0xFFEAF0F8);
        s.addView(box);
        setContentView(s);
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    @Override protected void onResume() {
        super.onResume();
        p.registerOnSharedPreferenceChangeListener(watch);
        draw();
    }

    @Override protected void onPause() {
        super.onPause();
        p.unregisterOnSharedPreferenceChangeListener(watch);
    }

    private void draw() {
        cards.removeAllViews();
        try {
            JSONArray list = new JSONArray(p.getString("cards", "[]"));
            for (int i = 0; i < list.length(); i++) card(list.getJSONObject(i));
        } catch (JSONException e) { p.edit().remove("cards").apply(); }
    }

    private void card(JSONObject o) throws JSONException {
        String id = o.getString("id"), msg = o.getString("msg");
        LinearLayout c = column();
        c.setPadding(35, 30, 35, 30);
        c.setBackground(round(0xFFFFFFFF));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = 24;
        cards.addView(c, lp);
        text(c, o.getString("group") + "  ·  " + o.getString("time"), 16, 0xFF285E94);
        Matcher price = Pattern.compile("(?i)(\\d+)\\s*k\\b").matcher(msg);
        if (price.find()) text(c, price.group(1) + "k", 24, 0xFF357A4C).setGravity(5);
        Matcher seat = Pattern.compile("(?i)\\b(\\d{1,2})\\s*c\\b").matcher(msg);
        if (seat.find()) text(c, "Yêu cầu xe " + seat.group(1) + " chỗ", 14, 0xFF1F2D4A);
        text(c, msg, 18, 0xFF1F2D4A);
        button(c, Listener.reply.containsKey(id) ? "NHẬN CUỐC" : "MỞ ZALO", 0xFF52BD6C, () -> accept(id));
    }

    private void accept(String id) {
        try {
            Notification.Action a = Listener.reply.get(id);
            if (a != null) {
                Intent i = new Intent();
                Bundle r = new Bundle();
                for (RemoteInput in : a.getRemoteInputs())
                    r.putCharSequence(in.getResultKey(), p.getString("say", "Nhận"));
                RemoteInput.addResultsToIntent(a.getRemoteInputs(), i, r);
                a.actionIntent.send(this, 0, i);
                Listener.reply.remove(id);
                Toast.makeText(this, "Đã gửi, mở Zalo kiểm tra", Toast.LENGTH_LONG).show();
                draw();
            } else if (Listener.open.get(id) != null) {
                Listener.open.get(id).send();
            } else {
                startActivity(getPackageManager().getLaunchIntentForPackage("com.zing.zalo"));
            }
        } catch (Exception e) {
            Toast.makeText(this, "Không gửi được, hãy mở Zalo", Toast.LENGTH_LONG).show();
        }
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    private GradientDrawable round(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(40);
        return g;
    }
    private TextView text(LinearLayout box, String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (size >= 24 || size == 16) t.setTypeface(null, Typeface.BOLD);
        box.addView(t);
        return t;
    }
    private EditText field(LinearLayout box, String label, String key, String def) {
        text(box, label, 14, 0xFF1F2D4A);
        EditText e = new EditText(this);
        e.setTextColor(0xFF1F2D4A);
        e.setText(p.getString(key, def));
        box.addView(e);
        return e;
    }
    private void button(LinearLayout box, String label, int color, Runnable r) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(0xFFFFFFFF);
        b.setBackground(round(color));
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = 16;
        box.addView(b, lp);
    }
}
