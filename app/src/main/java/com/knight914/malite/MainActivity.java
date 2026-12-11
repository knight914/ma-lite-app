package com.knight914.malite;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    SharedPreferences sp;
    Handler ui = new Handler(Looper.getMainLooper());
    FrameLayout root;
    ImageView art;
    TextView title, artist, status;
    SeekBar progress;
    boolean playing = false;
    Bitmap lastArt;
    int dominant = Color.parseColor("#1E88E5");

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sp = getSharedPreferences("malite", MODE_PRIVATE);
        root = new FrameLayout(this);
        setContentView(root);
        if (sp.getString("token", "").isEmpty()) showSetup(); else showPlayer();
    }

    private int dp(int v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    private void showSetup() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(60), dp(40), dp(60), dp(40));
        col.setBackgroundColor(Color.parseColor("#101418"));
        TextView t = new TextView(this);
        t.setText("连接 Music Assistant");
        t.setTextColor(Color.WHITE); t.setTextSize(24);
        t.setPadding(0, 0, 0, dp(20));
        col.addView(t);
        final EditText host = field("服务器地址（如 192.168.110.15）", false);
        final EditText port = field("端口 8095", true);
        final EditText token = field("访问令牌（MA 用户令牌）", false);
        col.addView(host); col.addView(port); col.addView(token);
        Button go = new Button(this);
        go.setText("保存并连接");
        go.setOnClickListener(v -> {
            sp.edit().putString("host", host.getText().toString().trim())
                     .putString("port", port.getText().toString().trim())
                     .putString("token", token.getText().toString().trim()).apply();
            root.removeAllViews(); showPlayer();
        });
        col.addView(go);
        root.addView(col);
    }

    private EditText field(String hint, boolean number) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(Color.GRAY);
        if (number) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setPadding(0, dp(8), 0, dp(8));
        return e;
    }

    private void showPlayer() {
        root.removeAllViews();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(28), dp(20), dp(28), dp(20));

        FrameLayout artBox = new FrameLayout(this);
        art = new ImageView(this);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 4f);
        artBox.addView(art, new FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        row.addView(artBox, alp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(28), 0, 0, 0);
        title = new TextView(this);
        title.setTextColor(Color.WHITE); title.setTextSize(26);
        artist = new TextView(this);
        artist.setTextColor(Color.parseColor("#CCFFFFFF")); artist.setTextSize(16);
        artist.setPadding(0, dp(6), 0, dp(18));
        progress = new SeekBar(this);
        progress.setEnabled(false);
        status = new TextView(this);
        status.setTextColor(Color.parseColor("#99FFFFFF")); status.setTextSize(12);
        LinearLayout ctrl = new LinearLayout(this);
        ctrl.setOrientation(LinearLayout.HORIZONTAL);
        ctrl.setGravity(Gravity.CENTER);
        Button prev = btn("⏮"), play = btn("⏯"), next = btn("⏭");
        ctrl.addView(prev); ctrl.addView(play); ctrl.addView(next);
        col.addView(title); col.addView(artist); col.addView(progress); col.addView(status); col.addView(ctrl);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 5f);
        row.addView(col, clp);

        prev.setOnClickListener(v -> cmd("player_queues/previous"));
        next.setOnClickListener(v -> cmd("player_queues/next"));
        play.setOnClickListener(v -> cmd(playing ? "player_queues/pause" : "player_queues/play"));

        root.addView(row, new FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        paint();
        poll();
    }

    private Button btn(String s) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(22);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setTextColor(Color.WHITE);
        b.setPadding(dp(20), 0, dp(20), 0);
        return b;
    }

    private void paint() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{dominant, Color.parseColor("#12161A")});
        root.setBackground(g);
    }

    private String base() {
        return "http://" + sp.getString("host", "192.168.110.15") + ":" + sp.getString("port", "8095");
    }

    private String api(String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(base() + "/api").openConnection();
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Authorization", "Bearer " + sp.getString("token", ""));
        c.setDoOutput(true);
        c.setConnectTimeout(4000); c.setReadTimeout(6000);
        c.getOutputStream().write(body.getBytes("UTF-8"));
        InputStream in = c.getInputStream();
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        in.close();
        return new String(o.toByteArray(), "UTF-8");
    }

    private void cmd(String command) {
        new Thread(() -> {
            try {
                api("{\"message_id\":1,\"command\":\"" + command + "\",\"args\":{\"queue_id\":\"" + sp.getString("player", "up400bde4c") + "\"}}");
                ui.post(this::poll);
            } catch (Exception e) { status.setText("命令失败: " + e.getMessage()); }
        }).start();
    }

    private void poll() {
        new Thread(() -> {
            try {
                String pid = sp.getString("player", "up400bde4c");
                String r = api("{\"message_id\":2,\"command\":\"players/get\",\"args\":{\"player_id\":\"" + pid + "\"}}");
                JSONObject o = new JSONObject(r).optJSONObject("result");
                if (o == null) o = new JSONObject(r);
                JSONObject cm = o.optJSONObject("current_media");
                String t = cm != null ? cm.optString("title", "") : "";
                String a = cm != null ? cm.optString("artist", "") : "";
                String img = cm != null ? cm.optString("image_url", "") : "";
                String st = o.optString("playback_state", "idle");
                int el = o.optInt("elapsed_time", 0);
                int dur = cm != null ? cm.optInt("duration", 0) : 0;
                boolean p = "playing".equals(st);
                ui.post(() -> {
                    playing = p;
                    title.setText(t.isEmpty() ? "未在播放" : t);
                    artist.setText(a);
                    status.setText(st + (dur > 0 ? "  " + el + "s / " + dur + "s" : ""));
                    if (dur > 0) { progress.setMax(dur); progress.setProgress(el); }
                });
                if (!img.isEmpty() && (lastArt == null || !img.equals(lastArtTag))) loadArt(img);
            } catch (Exception ignored) {}
            ui.postDelayed(this::poll, 2500);
        }).start();
    }

    String lastArtTag;
    private void loadArt(String url) {
        lastArtTag = url;
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestProperty("Authorization", "Bearer " + sp.getString("token", ""));
                c.setConnectTimeout(5000); c.setReadTimeout(8000);
                Bitmap bm = BitmapFactory.decodeStream(c.getInputStream());
                if (bm == null) return;
                int col = dominantOf(bm);
                ui.post(() -> { art.setImageBitmap(bm); dominant = col; paint(); });
            } catch (Exception ignored) {}
        }).start();
    }

    private int dominantOf(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight(); long r = 0, g = 0, bl = 0; int cnt = 0;
        for (int y = h / 8; y < h * 7 / 8; y += Math.max(1, h / 24)) {
            for (int x = w / 8; x < w * 7 / 8; x += Math.max(1, w / 24)) {
                int p = b.getPixel(x, y);
                r += (p >> 16) & 0xFF; g += (p >> 8) & 0xFF; bl += p & 0xFF; cnt++;
            }
        }
        if (cnt == 0) return Color.DKGRAY;
        return Color.rgb((int) (r / cnt), (int) (g / cnt), (int) (bl / cnt));
    }
}
