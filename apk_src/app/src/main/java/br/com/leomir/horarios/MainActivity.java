package br.com.leomir.horarios;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_NOTIF = 101;

    private int selectedDay;
    private ScheduleModel.ScheduleData schedule;
    private LinearLayout rootContent;
    private TextView syncLabelView;
    private GestureDetector swipeDetector;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            getWindow().setStatusBarColor(Color.parseColor("#0B1120"));
            getWindow().setNavigationBarColor(Color.parseColor("#0B1120"));
        } catch (Throwable ignored) {}

        try {
            NotificationHelper.ensureChannel(this);
        } catch (Throwable ignored) {}

        int today = ScheduleModel.todayIsoDay();
        selectedDay = (today >= 1 && today <= 5) ? today : 1;

        swipeDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > Math.abs(dy) * 1.3f && Math.abs(dx) > dp(55) && Math.abs(velocityX) > 200f) {
                    if (dx < 0) {
                        selectedDay = (selectedDay < 5) ? (selectedDay + 1) : 1;
                    } else {
                        selectedDay = (selectedDay > 1) ? (selectedDay - 1) : 5;
                    }
                    renderUI();
                    return true;
                }
                return false;
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0B1120"));
        scroll.setFillViewport(true);

        rootContent = new LinearLayout(this);
        rootContent.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        rootContent.setPadding(pad, dp(22), pad, dp(32));
        scroll.addView(rootContent);
        setContentView(scroll);

        try {
            schedule = ScheduleRepository.load(this);
            renderUI();
        } catch (Throwable t) {
            showErrorScreen(t);
            return;
        }

        // Schedule alarms & update all 5 widgets safely
        try {
            AlarmScheduler.scheduleAll(this);
        } catch (Throwable ignored) {}
        try {
            WidgetUpdater.updateAllWidgets(this);
        } catch (Throwable ignored) {}

        // Ask notification permission on Android 13+ if needed
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            }
        } catch (Throwable ignored) {}

        // Background auto-sync on launch
        triggerSync(false);
    }

    private void showErrorScreen(Throwable t) {
        rootContent.removeAllViews();
        TextView tv = new TextView(this);
        StringBuilder sb = new StringBuilder("Erro ao abrir Horários:\n\n");
        sb.append(t.toString()).append("\n");
        for (StackTraceElement el : t.getStackTrace()) {
            sb.append("  at ").append(el.toString()).append("\n");
        }
        tv.setText(sb.toString());
        tv.setTextColor(Color.parseColor("#FCA5A5"));
        tv.setTextSize(12);
        rootContent.addView(tv);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (swipeDetector != null && swipeDetector.onTouchEvent(ev)) {
            return true;
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            schedule = ScheduleRepository.load(this);
            renderUI();
            WidgetUpdater.updateAllWidgets(this);
        } catch (Throwable ignored) {}
    }

    private void triggerSync(boolean showToast) {
        if (syncLabelView != null) {
            syncLabelView.setText("Sincronizando com leomir.com.br...");
        }
        new Thread(() -> {
            boolean ok = false;
            try {
                ok = ScheduleRepository.syncFromWeb(getApplicationContext());
            } catch (Throwable ignored) {}
            final boolean finalOk = ok;
            runOnUiThread(() -> {
                try {
                    schedule = ScheduleRepository.load(this);
                    try { AlarmScheduler.scheduleAll(this); } catch (Throwable ignored) {}
                    try { WidgetUpdater.updateAllWidgets(this); } catch (Throwable ignored) {}
                    renderUI();
                    if (showToast) {
                        Toast.makeText(this,
                                finalOk ? "Horários atualizados!" : "Sem conexão — usando grade local.",
                                Toast.LENGTH_SHORT).show();
                    }
                } catch (Throwable ignored) {}
            });
        }).start();
    }

    private void renderUI() {
        rootContent.removeAllViews();

        // Header row
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("Horários");
        title.setTextColor(Color.parseColor("#F8FAFC"));
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        topRow.addView(title, tp);

        topRow.addView(makePillButton("🔔 Testar", "#1E293B", v -> {
            NotificationHelper.showClassNotification(
                    this, 9999, "Teste de Aviso", "Beep 5 min antes ativo",
                    "Notificação fica salva na lista",
                    Color.parseColor("#0EA5E9"), 5, 180_000L
            );
            Toast.makeText(this, "Aviso de teste enviado!", Toast.LENGTH_SHORT).show();
        }));

        View spacer = new View(this);
        topRow.addView(spacer, new LinearLayout.LayoutParams(dp(8), 1));

        topRow.addView(makePillButton("↻ Sync", "#2563EB", v -> triggerSync(true)));
        header.addView(topRow);

        syncLabelView = new TextView(this);
        syncLabelView.setText(ScheduleRepository.getLastSyncLabel(this) + "  •  Aviso " + schedule.alertMinutesBefore + " min antes");
        syncLabelView.setTextColor(Color.parseColor("#94A3B8"));
        syncLabelView.setTextSize(12);
        syncLabelView.setPadding(0, dp(4), 0, dp(14));
        header.addView(syncLabelView);
        rootContent.addView(header);

        // Permission banner if exact alarms or notifications are missing
        addPermissionBannerIfNeeded();

        // Hero: Agora & Próxima
        addNowNextHero();

        // Day selector tabs
        addDayTabs();

        // Classes for selected day
        int today = ScheduleModel.todayIsoDay();
        boolean isToday = (selectedDay == today);
        int nowMin = ScheduleModel.nowMinutes();

        addShiftSection("MANHÃ", schedule.getByDayAndShift(selectedDay, "manha"), isToday, nowMin);
        addShiftSection("TARDE", schedule.getByDayAndShift(selectedDay, "tarde"), isToday, nowMin);
    }

    private void addPermissionBannerIfNeeded() {
        boolean needNotif = Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        boolean needExact = Build.VERSION.SDK_INT >= 31 && am != null && !am.canScheduleExactAlarms();

        if (!needNotif && !needExact) return;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(roundedBg("#1E293B", 14, "#38BDF8"));
        box.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);

        TextView msg = new TextView(this);
        msg.setText(needNotif ? "Ative notificações para receber o beep 5 min antes."
                : "Permita alarmes exatos para avisos no minuto certo.");
        msg.setTextColor(Color.parseColor("#E2E8F0"));
        msg.setTextSize(12.5f);
        box.addView(msg, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        box.addView(makePillButton("Ativar", "#0EA5E9", v -> {
            if (needNotif && Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            } else if (Build.VERSION.SDK_INT >= 31) {
                Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            }
        }));

        rootContent.addView(box, lp);
    }

    private void addNowNextHero() {
        int today = ScheduleModel.todayIsoDay();
        int nowMin = ScheduleModel.nowMinutes();
        ScheduleModel.Lesson cur = (today <= 5) ? schedule.getCurrent(today, nowMin) : null;
        ScheduleModel.Lesson nxt = (today <= 5) ? schedule.getNext(today, nowMin) : null;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = dp(16);

        // Now card
        LinearLayout c1 = new LinearLayout(this);
        c1.setOrientation(LinearLayout.VERTICAL);
        c1.setBackground(roundedBg(cur != null ? cur.colorHex : "#131C31", 18,
                cur != null ? "#55FFFFFF" : "#1E293B"));
        c1.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout l1Row = new LinearLayout(this);
        l1Row.setOrientation(LinearLayout.HORIZONTAL);
        l1Row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l1 = new TextView(this);
        l1.setText("AGORA");
        l1.setTextColor(cur != null ? Color.parseColor("#DDFFFFFF") : Color.parseColor("#94A3B8"));
        l1.setTextSize(10.5f);
        l1.setTypeface(Typeface.DEFAULT_BOLD);
        l1Row.addView(l1, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (cur != null) {
            View badge = makeSchoolBadge(cur.school, 20);
            if (badge != null) l1Row.addView(badge);
        }
        c1.addView(l1Row);

        TextView t1 = new TextView(this);
        t1.setText(cur != null ? cur.title : (today <= 5 ? "Livre" : "Fim de semana"));
        t1.setTextColor(Color.WHITE);
        t1.setTextSize(18);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        t1.setPadding(0, dp(3), 0, dp(2));
        c1.addView(t1);

        TextView s1 = new TextView(this);
        if (cur != null) {
            int rem = Math.max(1, cur.endMinutes - nowMin);
            s1.setText(cur.timeRange() + " • -" + rem + "m");
        } else {
            s1.setText("Sem aula agora");
        }
        s1.setTextColor(cur != null ? Color.parseColor("#E6FFFFFF") : Color.parseColor("#94A3B8"));
        s1.setTextSize(12);
        c1.addView(s1);

        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        p1.rightMargin = dp(6);
        row.addView(c1, p1);

        // Next card
        LinearLayout c2 = new LinearLayout(this);
        c2.setOrientation(LinearLayout.VERTICAL);
        c2.setBackground(roundedBg("#131C31", 18, nxt != null ? nxt.colorHex : "#1E293B"));
        c2.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout l2Row = new LinearLayout(this);
        l2Row.setOrientation(LinearLayout.HORIZONTAL);
        l2Row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l2 = new TextView(this);
        l2.setText("PRÓXIMA");
        l2.setTextColor(Color.parseColor("#94A3B8"));
        l2.setTextSize(10.5f);
        l2.setTypeface(Typeface.DEFAULT_BOLD);
        l2Row.addView(l2, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (nxt != null) {
            View badge = makeSchoolBadge(nxt.school, 20);
            if (badge != null) l2Row.addView(badge);
        }
        c2.addView(l2Row);

        TextView t2 = new TextView(this);
        t2.setText(nxt != null ? nxt.title : "Concluído ✨");
        t2.setTextColor(Color.WHITE);
        t2.setTextSize(18);
        t2.setTypeface(Typeface.DEFAULT_BOLD);
        t2.setPadding(0, dp(3), 0, dp(2));
        c2.addView(t2);

        TextView s2 = new TextView(this);
        if (nxt != null) {
            int diff = nxt.startMinutes - nowMin;
            String wait = diff >= 60 ? ((diff / 60) + "h" + (diff % 60 > 0 ? (diff % 60) + "m" : "")) : (diff + " min");
            s2.setText(nxt.start + " • em " + wait);
        } else {
            s2.setText("Sem mais aulas hoje");
        }
        s2.setTextColor(Color.parseColor("#94A3B8"));
        s2.setTextSize(12);
        c2.addView(s2);

        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        p2.leftMargin = dp(6);
        row.addView(c2, p2);

        rootContent.addView(row, rlp);
    }

    private void addDayTabs() {
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = dp(14);

        int today = ScheduleModel.todayIsoDay();
        for (int d = 1; d <= 5; d++) {
            final int dayId = d;
            boolean sel = (d == selectedDay);
            TextView tab = new TextView(this);
            tab.setText(ScheduleModel.dayShort(d) + (d == today ? " •" : ""));
            tab.setGravity(Gravity.CENTER);
            tab.setTextSize(13);
            tab.setTypeface(Typeface.DEFAULT_BOLD);
            tab.setTextColor(sel ? Color.WHITE : Color.parseColor("#94A3B8"));
            tab.setBackground(roundedBg(sel ? "#2563EB" : "#131C31", 12,
                    sel ? "#38BDF8" : "#1E293B"));
            tab.setPadding(0, dp(10), 0, dp(10));
            tab.setOnClickListener(v -> {
                selectedDay = dayId;
                renderUI();
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (d < 5) lp.rightMargin = dp(6);
            tabs.addView(tab, lp);
        }
        rootContent.addView(tabs, tlp);
    }

    private void addShiftSection(String label, List<ScheduleModel.Lesson> list,
                                 boolean isToday, int nowMin) {
        LinearLayout hdrRow = new LinearLayout(this);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);
        hdrRow.setPadding(dp(4), dp(8), dp(2), dp(8));

        String school = "";
        for (ScheduleModel.Lesson l : list) {
            if (l.school != null && !l.school.isEmpty()) {
                school = l.school;
                break;
            }
        }
        String sName = "amado".equalsIgnoreCase(school) ? "Amado"
                : ("belarmino".equalsIgnoreCase(school) ? "Belarmino" : "");

        TextView hdr = new TextView(this);
        hdr.setText(sName.isEmpty() ? label : (label + " • " + sName));
        hdr.setTextColor(Color.parseColor("#94A3B8"));
        hdr.setTextSize(11.5f);
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdrRow.addView(hdr, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        View badge = makeSchoolBadge(school, 22);
        if (badge != null) hdrRow.addView(badge);
        rootContent.addView(hdrRow);

        if (list.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Turno livre ✨");
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setTextSize(14);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(roundedBg("#131C31", 14, "#1E293B"));
            empty.setPadding(dp(16), dp(16), dp(16), dp(16));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            rootContent.addView(empty, lp);
            return;
        }

        for (ScheduleModel.Lesson l : list) {
            boolean active = isToday && nowMin >= l.startMinutes && nowMin < l.endMinutes;
            boolean past = isToday && nowMin >= l.endMinutes;

            boolean isTwoPeriods = l.subtitle != null && l.subtitle.toUpperCase().contains("2P");
            boolean isFullShift = (list.size() == 1) && ((l.endMinutes - l.startMinutes) >= 180);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(roundedBg(l.colorHex, 16, active ? "#FFFFFF" : null));
            card.setAlpha(past ? 0.52f : 1.0f);
            card.setPadding(dp(16), l.isBreak ? dp(10) : dp(13), dp(16), l.isBreak ? dp(10) : dp(13));
            if (isFullShift) {
                card.setMinimumHeight(dp(260));
            } else if (isTwoPeriods) {
                card.setMinimumHeight(dp(128));
            } else if (!l.isBreak) {
                card.setMinimumHeight(dp(64));
            }

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);

            TextView t = new TextView(this);
            t.setText(l.title);
            t.setTextColor(Color.WHITE);
            t.setTextSize(17);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            left.addView(t);

            if (!l.subtitle.isEmpty()) {
                TextView sub = new TextView(this);
                sub.setText(l.subtitle);
                sub.setTextColor(Color.parseColor("#E6FFFFFF"));
                sub.setTextSize(12.5f);
                left.addView(sub);
            }

            card.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView time = new TextView(this);
            time.setText(l.timeRange());
            time.setTextColor(Color.WHITE);
            time.setTextSize(14);
            time.setTypeface(Typeface.DEFAULT_BOLD);
            card.addView(time);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(9);
            rootContent.addView(card, lp);
        }
    }

    private View makeSchoolBadge(String school, int heightDp) {
        if (school == null || school.isEmpty()) return null;
        int resId = "amado".equalsIgnoreCase(school) ? R.drawable.logo_amado
                : ("belarmino".equalsIgnoreCase(school) ? R.drawable.logo_belarmino : 0);
        if (resId == 0) return null;

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(roundedBg("#F8FFFFFF", 8, null));
        pill.setPadding(dp(4), dp(2), dp(4), dp(2));

        ImageView iv = new ImageView(this);
        iv.setImageResource(resId);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pill.addView(iv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(heightDp)));
        return pill;
    }

    private TextView makePillButton(String text, String bgHex, View.OnClickListener listener) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(12.5f);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setBackground(roundedBg(bgHex, 24, null));
        btn.setPadding(dp(13), dp(7), dp(13), dp(7));
        btn.setOnClickListener(listener);
        return btn;
    }

    private GradientDrawable roundedBg(String hexColor, int radiusDp, String strokeHex) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(ScheduleModel.parseColorSafe(hexColor));
        gd.setCornerRadius(dp(radiusDp));
        if (strokeHex != null) {
            gd.setStroke(dp(2), ScheduleModel.parseColorSafe(strokeHex));
        }
        return gd;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
