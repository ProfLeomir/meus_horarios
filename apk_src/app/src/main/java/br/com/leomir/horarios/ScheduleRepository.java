package br.com.leomir.horarios;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ScheduleRepository {

    private static final String PREFS = "horarios_leomir_prefs";
    private static final String KEY_JSON = "cached_json";
    private static final String KEY_LAST_SYNC = "last_sync_label";
    public static final String DEFAULT_SYNC_URL = "https://leomir.com.br/horarios/horarios.json";

    public static ScheduleModel.ScheduleData load(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = sp.getString(KEY_JSON, null);
        if (saved != null && saved.contains("\"school\"")) {
            try {
                return ScheduleModel.parse(saved);
            } catch (Exception ignored) {
            }
        }
        String fallback = readRawDefault(ctx);
        try {
            return ScheduleModel.parse(fallback);
        } catch (Exception e) {
            throw new RuntimeException("Falha ao carregar horários padrão", e);
        }
    }

    public static String getLastSyncLabel(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getString(KEY_LAST_SYNC, "Grade embutida (toque ↻ para sincronizar)");
    }

    /**
     * Fetches fresh JSON from leomir.com.br/horarios/horarios.json.
     * Must be called from a background thread.
     * Returns true if synced successfully.
     */
    public static boolean syncFromWeb(Context ctx) {
        ScheduleModel.ScheduleData current = load(ctx);
        String baseUrl = (current.syncUrl != null && !current.syncUrl.isEmpty())
                ? current.syncUrl : DEFAULT_SYNC_URL;
        String urlStr = baseUrl + (baseUrl.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis();

        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("Cache-Control", "no-cache");
            conn.setRequestProperty("User-Agent", "HorariosLeomir-Android/1.0");

            if (conn.getResponseCode() != 200) {
                return false;
            }

            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }

            String freshJson = sb.toString().trim();
            // Validate before saving
            ScheduleModel.ScheduleData parsed = ScheduleModel.parse(freshJson);
            if (parsed.classes.isEmpty()) {
                return false;
            }

            String nowLabel = "Sincronizado às " +
                    new SimpleDateFormat("HH:mm (dd/MM)", Locale.getDefault()).format(new Date());

            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_JSON, freshJson)
                    .putString(KEY_LAST_SYNC, nowLabel)
                    .apply();

            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readRawDefault(Context ctx) {
        StringBuilder sb = new StringBuilder();
        try (InputStream is = ctx.getResources().openRawResource(R.raw.horarios_default);
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (Exception e) {
            return "{\"classes\":[]}";
        }
        return sb.toString();
    }
}
