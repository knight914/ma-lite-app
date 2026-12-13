package com.knight914.malite;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    SharedPreferences sp;
    Handler ui = new Handler(Looper.getMainLooper());
    FrameLayout root;
    ImageView art;
    TextView artHint;
    TextView title, artist, status;
    SeekBar progress, volume;
    LinearLayout lyricsBox;
    ScrollView lrcScroll;
    List<Long> lrcTimes = new ArrayList<>();
    List<String> lrcTexts = new ArrayList<>();
    LinearLayout lrcLines;
    String lrcUri = "", lrcLoading = "";
    int lrcIndex = -1;
    boolean playing = false, dragging = false;
    String lastArtTag;
    JSONObject lyrCur;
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

    private EditText field(String hint, boolean num) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setTextColor(Color.WHITE); e.setHintTextColor(Color.GRAY);
        if (num) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        return e;
    }

    private void showSetup() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(80), dp(20), dp(80), dp(20));
        col.setBackgroundColor(Color.parseColor("#101418"));
        TextView t = new TextView(this);
        t.setText("连接 Music Assistant"); t.setTextColor(Color.WHITE); t.setTextSize(22);
        col.addView(t);
        final EditText host = field("服务器地址 192.168.110.15", false);
        final EditText port = field("端口 8095", true);
        final EditText token = field("访问令牌", false);
        port.setText("8095");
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

    private TextView iconBtn(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(18);
        t.setTextColor(Color.WHITE);
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        t.setOnClickListener(v -> {});
        return t;
    }

    private void showPlayer() {
        root.removeAllViews();
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(34), dp(12), dp(34), dp(14));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView pname = new TextView(this);
        pname.setText(playerName() + "  \u25BE");
        pname.setTextColor(Color.parseColor("#CCFFFFFF"));
        pname.setTextSize(14);
        pname.setPadding(dp(4), dp(6), dp(4), dp(6));
        pname.setOnClickListener(v -> showPlayerPicker());
        TextView search = iconBtn("\uD83D\uDD0D");
        search.setOnClickListener(v -> showSearch());
        TextView gear = iconBtn("\u2699");
        gear.setOnClickListener(v -> showSettings());
        bar.addView(pname, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(search);
        bar.addView(gear);
        page.addView(bar);

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.HORIZONTAL);
        main.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout artWrap = new FrameLayout(this);
        GradientDrawable artBg = new GradientDrawable();
        artBg.setColor(Color.parseColor("#1AFFFFFF"));
        artBg.setCornerRadius(dp(18));
        artWrap.setBackground(artBg);
        art = new ImageView(this);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artWrap.addView(art, new FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        artHint = new TextView(this);
        artHint.setText("\u266A");
        artHint.setTextSize(56);
        artHint.setTextColor(Color.parseColor("#40FFFFFF"));
        artHint.setGravity(Gravity.CENTER);
        artWrap.addView(artHint, new FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(440), dp(440));
        alp.rightMargin = dp(38);
        main.addView(artWrap, alp);

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        title = new TextView(this);
        title.setTextColor(Color.WHITE);
        title.setTextSize(30);
        title.setMaxLines(1);
        artist = new TextView(this);
        artist.setTextColor(Color.parseColor("#B3FFFFFF"));
        artist.setTextSize(16);
        artist.setPadding(0, dp(6), 0, dp(10));

        lrcScroll = new ScrollView(this);
        lrcScroll.setVerticalScrollBarEnabled(false);
        lyricsBox = new LinearLayout(this);
        lyricsBox.setOrientation(LinearLayout.VERTICAL);
        lyricsBox.setPadding(0, dp(6), 0, dp(60));
        lrcScroll.addView(lyricsBox);

        right.addView(title);
        right.addView(artist);
        right.addView(lrcScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        main.addView(right, new LinearLayout.LayoutParams(0, dp(400), 1f));
        page.addView(main, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        View divider = new View(this);
        divider.setBackgroundColor(Color.parseColor("#14FFFFFF"));
        page.addView(divider, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(0, dp(8), 0, 0);

        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        status = new TextView(this);
        status.setTextColor(Color.parseColor("#B3FFFFFF"));
        status.setTextSize(13);
        timeRow.addView(status, new LinearLayout.LayoutParams(dp(110), LinearLayout.LayoutParams.WRAP_CONTENT));
        progress = new SeekBar(this);
        progress.setEnabled(false);
        progress.setMinimumWidth(0);
        progress.setPadding(0, 0, 0, 0);
        try { progress.getThumb().setTint(Color.TRANSPARENT); } catch (Exception ignored) {}
        timeRow.addView(progress, new LinearLayout.LayoutParams(0, dp(40), 1f));
        TextView volLabel0 = new TextView(this);
        volLabel0.setText("音量");
        volLabel0.setTextColor(Color.parseColor("#8AFFFFFF"));
        volLabel0.setTextSize(12);
        timeRow.addView(volLabel0);
        volume = new SeekBar(this);
        volume.setMax(100);
        timeRow.addView(volume, new LinearLayout.LayoutParams(dp(150), LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout ctrlRow = new LinearLayout(this);
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        ctrlRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView prev = ctrlBtn("\u23EE", 32);
        TextView play = ctrlBtn("\u23EF", 38);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Color.parseColor("#26FFFFFF"));
        play.setBackground(circle);
        TextView next = ctrlBtn("\u23ED", 32);


        ctrlRow.addView(new TextView(this), new LinearLayout.LayoutParams(0, 1, 1f));
        ctrlRow.addView(prev);
        ctrlRow.addView(play, new LinearLayout.LayoutParams(dp(88), dp(88)));
        ctrlRow.addView(next);
        ctrlRow.addView(new TextView(this), new LinearLayout.LayoutParams(0, 1, 1f));

        bottom.addView(timeRow);
        bottom.addView(ctrlRow);
        page.addView(bottom);

        root.addView(page, new FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        prev.setOnClickListener(v -> cmd("player_queues/previous"));
        next.setOnClickListener(v -> cmd("player_queues/next"));
        play.setOnClickListener(v -> cmd(playing ? "player_queues/pause" : "player_queues/play"));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {}
            public void onStartTrackingTouch(SeekBar s) { dragging = true; }
            public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                String pid = sp.getString("player", "up400bde4c");
                apiAsync("{\"message_id\":9,\"command\":\"players/cmd/volume_set\",\"args\":{\"player_id\":\"" + pid + "\",\"volume_level\":" + s.getProgress() + "}}");
            }
        });

        paint();
        poll();
    }

    private TextView ctrlBtn(String s) { return ctrlBtn(s, 24); }

    private TextView ctrlBtn(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setPadding(dp(22), dp(6), dp(22), dp(6));
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(v -> {});
        return t;
    }

    private Button btn(String s) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(20); b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setPadding(dp(14), 0, dp(14), 0);
        return b;
    }

    private void paint() {
        int top = sp.getBoolean("dynamic", true) ? dominant : Color.parseColor("#1E88E5");
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, Color.parseColor("#12161A")}));
    }

    private String base() { return "http://" + sp.getString("host", "192.168.110.15") + ":" + sp.getString("port", "8095"); }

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

    private String apiLong(String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(base() + "/api").openConnection();
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Authorization", "Bearer " + sp.getString("token", ""));
        c.setDoOutput(true);
        c.setConnectTimeout(5000); c.setReadTimeout(30000);
        c.getOutputStream().write(body.getBytes("UTF-8"));
        InputStream in = c.getInputStream();
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        in.close();
        return new String(o.toByteArray(), "UTF-8");
    }

    private void apiAsync(String body) {
        new Thread(() -> { try { api(body); } catch (Exception ignored) {} }).start();
    }

    private void cmd(String command) {
        String qid = sp.getString("player", "up400bde4c");
        apiAsync("{\"message_id\":1,\"command\":\"" + command + "\",\"args\":{\"queue_id\":\"" + qid + "\"}}");
        ui.postDelayed(this::poll, 700);
    }

    private void poll() {
        new Thread(() -> {
            try {
                String pid = sp.getString("player", "up400bde4c");
                JSONObject r = new JSONObject(api("{\"message_id\":2,\"command\":\"players/get\",\"args\":{\"player_id\":\"" + pid + "\"}}"));
                JSONObject o = r.optJSONObject("result"); if (o == null) o = r;
                JSONObject cm = o.optJSONObject("current_media");
                final JSONObject cm2 = cm;
                String t = cm != null ? cm.optString("title", "") : "";
                String a = cm != null ? cm.optString("artist", "") : "";
                String img = cm != null ? cm.optString("image_url", "") : "";
                String st = o.optString("playback_state", "idle");
                int el = o.optInt("elapsed_time", 0);
                int dur = cm != null ? cm.optInt("duration", 0) : 0;
                int vol = o.optInt("volume_level", -1);
                boolean p = "playing".equals(st);
                ui.post(() -> {
                    playing = p;
                    title.setText(t.isEmpty() ? "未在播放" : t);
                    artist.setText(a);
                    status.setText(st + (dur > 0 ? "   " + el + "s / " + dur + "s" : ""));
                    if (dur > 0) { progress.setMax(dur); progress.setProgress(el); }
                    if (vol >= 0 && !dragging) volume.setProgress(vol);
                });
                if (!cm2.equals(lyrCur)) { lyrCur = cm2; fetchLyrics(cm2); }
                ui.post(() -> highlight(el * 1000));
                if (!img.isEmpty() && !img.equals(lastArtTag)) loadArt(img);
            } catch (Exception ignored) {}
            ui.postDelayed(this::poll, 3000);
        }).start();
    }

    private void loadArt(String url) {
        lastArtTag = url;
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestProperty("Authorization", "Bearer " + sp.getString("token", ""));
                c.setConnectTimeout(5000); c.setReadTimeout(8000);
                Bitmap bm = BitmapFactory.decodeStream(c.getInputStream());
                if (bm == null) return;
                lastArt = bm;
                int col = dominantOf(bm);
                ui.post(() -> { art.setImageBitmap(bm); if (artHint != null) artHint.setVisibility(View.GONE); dominant = col; paint(); });
            } catch (Exception ignored) {}
        }).start();
    }

    private int dominantOf(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight(); long r = 0, g = 0, bl = 0; int cnt = 0;
        int sx = Math.max(1, w / 20), sy = Math.max(1, h / 20);
        for (int y = h / 8; y < h * 7 / 8; y += sy)
            for (int x = w / 8; x < w * 7 / 8; x += sx) {
                int p = b.getPixel(x, y);
                r += (p >> 16) & 0xFF; g += (p >> 8) & 0xFF; bl += p & 0xFF; cnt++;
            }
        if (cnt == 0) return Color.DKGRAY;
        return Color.rgb((int) (r / cnt), (int) (g / cnt), (int) (bl / cnt));
    }

    private void showSettings() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(Color.parseColor("#101418"));
        col.setPadding(dp(60), dp(24), dp(60), dp(24));

        TextView h = new TextView(this); h.setText("设置"); h.setTextColor(Color.WHITE); h.setTextSize(20);
        col.addView(h);

        final EditText host = field("服务器主机", false); host.setText(sp.getString("host", "192.168.110.15"));
        final EditText port = field("端口", true); port.setText(sp.getString("port", "8095"));
        final EditText token = field("访问令牌", false); token.setText(sp.getString("token", ""));
        col.addView(host); col.addView(port); col.addView(token);

        final Spinner spn = new Spinner(this);
        final ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>());
        spn.setAdapter(ad);
        col.addView(spn);

        final Switch dyn = new Switch(this);
        dyn.setText("动态配色（跟随封面）"); dyn.setTextColor(Color.WHITE);
        dyn.setChecked(sp.getBoolean("dynamic", true));
        col.addView(dyn);

        new Thread(() -> {
            try {
                JSONObject r = new JSONObject(api("{\"message_id\":5,\"command\":\"players/all\",\"args\":{}}"));
                JSONArray arr = r.optJSONArray("result");
                final List<String> names = new ArrayList<>();
                final List<String> ids = new ArrayList<>();
                for (int pass = 0; pass < 2 && arr != null; pass++)
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i); if (o == null) continue;
                        boolean isGroup = "group".equals(o.optString("type"));
                        if (pass == 0 && !isGroup) continue;
                        if (pass == 1 && isGroup) continue;
                        names.add(o.optString("name") + (isGroup ? "   [组]" : ""));
                        ids.add(o.optString("player_id"));
                    }
                ui.post(() -> {
                    ad.clear(); ad.addAll(names); ad.notifyDataSetChanged();
                    int idx = ids.indexOf(sp.getString("player", "up400bde4c"));
                    if (idx >= 0) spn.setSelection(idx);
                    spn.setTag(ids);
                });
            } catch (Exception ignored) {}
        }).start();

        Button save = new Button(this);
        save.setText("保存");
        save.setOnClickListener(v -> {
            SharedPreferences.Editor e = sp.edit();
            e.putString("host", host.getText().toString().trim());
            e.putString("port", port.getText().toString().trim());
            e.putString("token", token.getText().toString().trim());
            e.putBoolean("dynamic", dyn.isChecked());
            Object tag = spn.getTag();
            if (tag instanceof List) {
                List<?> ids = (List<?>) tag;
                int i = spn.getSelectedItemPosition();
                if (i >= 0 && i < ids.size()) e.putString("player", String.valueOf(ids.get(i)));
            }
            e.apply();
            lastArt = null; lastArtTag = null;
            root.removeAllViews(); showPlayer();
        });
        col.addView(save);

        Button close = new Button(this);
        close.setText("返回");
        close.setOnClickListener(v -> { root.removeAllViews(); showPlayer(); });
        col.addView(close);

        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        root.removeAllViews();
        root.addView(sv);
    }

    private String playerName() {
        return sp.getString("player_name", "选择播放器");
    }

    private List<String> lastNames = new ArrayList<>();
    private List<String> lastIds = new ArrayList<>();

    private void showPlayerPicker() {
        final LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(Color.parseColor("#101418"));
        col.setPadding(dp(20), dp(16), dp(20), dp(16));
        TextView h = new TextView(this);
        h.setText("选择播放器"); h.setTextColor(Color.WHITE); h.setTextSize(18);
        col.addView(h);
        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        root.removeAllViews();
        root.addView(sv);
        new Thread(() -> {
            try {
                JSONObject r = new JSONObject(api("{\"message_id\":7,\"command\":\"players/all\",\"args\":{}}"));
                JSONArray arr = r.optJSONArray("result");
                final List<String> names = new ArrayList<>();
                final List<String> ids = new ArrayList<>();
                for (int pass = 0; pass < 2 && arr != null; pass++)
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i); if (o == null) continue;
                        boolean g = "group".equals(o.optString("type"));
                        if (pass == 0 && !g) continue;
                        if (pass == 1 && g) continue;
                        names.add(o.optString("name") + (g ? "   [组]" : ""));
                        ids.add(o.optString("player_id"));
                    }
                ui.post(() -> {
                    for (int i = 0; i < names.size(); i++) {
                        final int idx = i;
                        TextView tv = new TextView(this);
                        tv.setText(names.get(i));
                        tv.setTextColor(Color.WHITE);
                        tv.setTextSize(16);
                        tv.setPadding(dp(10), dp(14), dp(10), dp(14));
                        tv.setOnClickListener(v -> {
                            sp.edit().putString("player", ids.get(idx))
                                     .putString("player_name", names.get(idx).replace("   [组]", ""))
                                     .apply();
                            lastArt = null; lastArtTag = null;
                            root.removeAllViews(); showPlayer();
                        });
                        col.addView(tv);
                    }
                });
            } catch (Exception ignored) {}
        }).start();
    }

    private void showSearch() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(Color.parseColor("#101418"));
        col.setPadding(dp(20), dp(14), dp(20), dp(14));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        final EditText q = field("搜索歌曲", false);
        Button go = new Button(this);
        go.setText("搜索");
        Button back = new Button(this);
        back.setText("返回");
        back.setOnClickListener(v -> { root.removeAllViews(); showPlayer(); });
        row.addView(q, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(go);
        row.addView(back);
        col.addView(row);

        final LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(results);
        col.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.removeAllViews();
        root.addView(col);

        go.setOnClickListener(v -> {
            final String text = q.getText().toString().trim();
            if (text.isEmpty()) return;
            results.removeAllViews();
            TextView tip = new TextView(this);
            tip.setText("搜索中…"); tip.setTextColor(Color.GRAY);
            results.addView(tip);
            new Thread(() -> {
                try {
                    JSONObject r = new JSONObject(api("{\"message_id\":8,\"command\":\"music/search\",\"args\":{\"search_query\":\"" + text.replace("\"", "") + "\",\"media_types\":[\"track\"],\"limit\":20}}"));
                    JSONObject o = r.optJSONObject("result"); if (o == null) o = r;
                    JSONArray tracks = o.optJSONArray("tracks");
                    ui.post(() -> {
                        results.removeAllViews();
                        if (tracks == null || tracks.length() == 0) {
                            TextView t = new TextView(this);
                            t.setText("没有结果"); t.setTextColor(Color.GRAY);
                            results.addView(t);
                            return;
                        }
                        for (int i = 0; i < tracks.length(); i++) {
                            final JSONObject tr = tracks.optJSONObject(i);
                            if (tr == null) continue;
                            TextView tv = new TextView(this);
                            String nm = tr.optString("name", "");
                            String ar = "";
                            try { JSONArray ars = tr.optJSONArray("artists"); if (ars != null && ars.length() > 0) ar = ars.optJSONObject(0).optString("name", ""); } catch (Exception ignored) {}
                            tv.setText(nm + (ar.isEmpty() ? "" : "  ·  " + ar));
                            tv.setTextColor(Color.WHITE);
                            tv.setTextSize(16);
                            tv.setPadding(dp(8), dp(12), dp(8), dp(12));
                            tv.setOnClickListener(vv -> {
                                String qid = sp.getString("player", "up400bde4c");
                                apiAsync("{\"message_id\":9,\"command\":\"player_queues/play_media\",\"args\":{\"queue_id\":\"" + qid + "\",\"media\":" + tr.toString() + "}}");
                            });
                            results.addView(tv);
                        }
                    });
                } catch (Exception ignored) {}
            }).start();
        });
    }

    private String tryLyrics(JSONObject track) {
        try {
            String body = apiLong("{\"message_id\":11,\"command\":\"metadata/get_track_lyrics\",\"args\":{\"track\":" + track.toString() + "}}");
            JSONArray res;
            String bt = body.trim();
            if (bt.startsWith("[")) {
                res = new JSONArray(bt);
            } else {
                res = new JSONObject(bt).optJSONArray("result");
            }
            if (res != null) {
                for (int i = 0; i < res.length(); i++) {
                    String v = res.optString(i, "");
                    if (v != null && v.contains("[")) return v;
                }
            }
        } catch (Exception e) { android.util.Log.d("MALITE", "lyrics err: " + e); }
        return "";
    }

    private void fetchLyrics(final JSONObject track) {
        final String uri = track.optString("uri", "");
        if (uri.isEmpty() || uri.equals(lrcUri)) return;
        lrcUri = uri;
        ui.post(() -> {
            lyricsBox.removeAllViews();
            TextView t = new TextView(this);
            t.setText("加载歌词…");
            t.setTextColor(Color.parseColor("#66FFFFFF"));
            t.setTextSize(14);
            lyricsBox.addView(t);
        });
        new Thread(() -> {
            String lrc = "";
            {
                String nm = track.optString("title", "");
                if (nm.isEmpty()) nm = track.optString("name", "");
                String ar = track.optString("artist", "");
                int dash = nm.indexOf(" - ");
                if (dash > 0) {
                    String left = nm.substring(0, dash).trim();
                    String right = nm.substring(dash + 3).trim();
                    nm = right;
                    if (ar.isEmpty()) ar = left;
                }
                if (ar.isEmpty() && !nm.isEmpty()) { /* keep */ }
                JSONArray ars = track.optJSONArray("artists");
                if (ars != null && ars.length() > 0) {
                    JSONObject a0 = ars.optJSONObject(0);
                    if (a0 != null) ar = a0.optString("name", "");
                }
                String q = (nm + " " + ar).trim();
                if (!q.isEmpty()) {
                    try {
                        JSONObject r = new JSONObject(apiLong("{\"message_id\":12,\"command\":\"music/search\",\"args\":{\"search_query\":\"" + q.replace("\"", "") + "\",\"media_types\":[\"track\"],\"limit\":5}}"));
                        JSONObject o = r.optJSONObject("result");
                        if (o == null) o = r;
                        JSONArray arr = o.optJSONArray("tracks");
                        String want = uri;
                        JSONObject best = null;
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                JSONObject t2 = arr.optJSONObject(i);
                                if (t2 == null) continue;
                                if (best == null || want.equals(t2.optString("uri", ""))) best = t2;
                                if (want.equals(t2.optString("uri", ""))) break;
                            }
                        }
                        android.util.Log.d("MALITE", "search q=" + q + " got=" + (best == null ? "null" : best.optString("uri")));
                        if (best != null) lrc = tryLyrics(best);
                        android.util.Log.d("MALITE", "fallback lrc len=" + lrc.length());
                    } catch (Exception e) { android.util.Log.d("MALITE", "search err: " + e); }
                } else { android.util.Log.d("MALITE", "empty query"); }
            }
            android.util.Log.d("MALITE", "final lrc len=" + lrc.length());
            parseLrc(lrc);
        }).start();
    }

    private void parseLrc(String lrc) {
        final List<Long> times = new ArrayList<>();
        final List<String> texts = new ArrayList<>();
        if (lrc != null && !lrc.isEmpty()) {
            java.util.regex.Pattern pat = java.util.regex.Pattern.compile("\\[(\\d+):(\\d+)[.:](\\d+)\\](.*)");
            for (String line : lrc.split("\n")) {
                java.util.regex.Matcher m = pat.matcher(line.trim());
                if (m.find()) {
                    long ms = Long.parseLong(m.group(1)) * 60000 + Long.parseLong(m.group(2)) * 1000 + Long.parseLong(m.group(3));
                    times.add(ms);
                    texts.add(m.group(4).trim());
                }
            }
        }
        ui.post(() -> {
            lrcTimes = times;
            lrcTexts = texts;
            lrcIndex = -1;
            lyricsBox.removeAllViews();
            if (texts.isEmpty()) {
                TextView t = new TextView(this);
                t.setText("暂无歌词");
                t.setTextColor(Color.parseColor("#66FFFFFF"));
                t.setTextSize(14);
                lyricsBox.addView(t);
                return;
            }
            for (String tx : texts) {
                TextView tv = new TextView(this);
                tv.setText(tx.isEmpty() ? " " : tx);
                tv.setTextSize(18);
                tv.setTextColor(Color.parseColor("#66FFFFFF"));
                tv.setPadding(dp(8), dp(5), dp(8), dp(5));
                lyricsBox.addView(tv);
            }
        });
    }

    private void highlight(int posMs) {
        if (lrcTimes.isEmpty() || lyricsBox.getChildCount() != lrcTimes.size()) return;
        int idx = -1;
        for (int i = 0; i < lrcTimes.size(); i++) if (lrcTimes.get(i) <= posMs) idx = i; else break;
        if (idx == lrcIndex) return;
        lrcIndex = idx;
        for (int i = 0; i < lyricsBox.getChildCount(); i++) {
            View v = lyricsBox.getChildAt(i);
            if (!(v instanceof TextView)) continue;
            TextView tv = (TextView) v;
            tv.setTextColor(i == idx ? Color.WHITE : Color.parseColor("#66FFFFFF"));
            tv.setTextSize(i == idx ? 19 : 16);
        }
        if (idx >= 0 && idx < lyricsBox.getChildCount()) {
            final View tv = lyricsBox.getChildAt(idx);
            lrcScroll.post(() -> lrcScroll.smoothScrollTo(0, Math.max(0, tv.getTop() - lrcScroll.getHeight() / 2 + tv.getHeight() / 2)));
        }
    }
}
