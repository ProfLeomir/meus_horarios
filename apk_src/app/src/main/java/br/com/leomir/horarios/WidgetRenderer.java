package br.com.leomir.horarios;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.List;

public class WidgetRenderer {

    public enum Type {
        NOW_NEXT,
        MORNING,
        AFTERNOON,
        FULL_DAY,
        WEEK
    }

    private static final int BG_CARD = Color.parseColor("#EC0F172A");
    private static final int BG_INNER = Color.parseColor("#FF19243B");
    private static final int BORDER_SUBTLE = Color.parseColor("#2AFFFFFF");
    private static final int TEXT_MAIN = Color.parseColor("#F8FAFC");
    private static final int TEXT_MUTED = Color.parseColor("#94A3B8");
    private static final int ACCENT = Color.parseColor("#38BDF8");

    private static Bitmap logoAmadoCache;
    private static Bitmap logoBelarminoCache;

    private static Bitmap getLogo(Context ctx, String school) {
        if (ctx == null || school == null) return null;
        try {
            if ("amado".equalsIgnoreCase(school)) {
                if (logoAmadoCache == null) {
                    logoAmadoCache = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.logo_amado);
                }
                return logoAmadoCache;
            } else if ("belarmino".equalsIgnoreCase(school)) {
                if (logoBelarminoCache == null) {
                    logoBelarminoCache = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.logo_belarmino);
                }
                return logoBelarminoCache;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String detectShiftSchool(List<ScheduleModel.Lesson> list) {
        for (ScheduleModel.Lesson l : list) {
            if (l.school != null && !l.school.isEmpty()) return l.school;
        }
        return "";
    }

    private static String schoolLabel(String school) {
        if ("amado".equalsIgnoreCase(school)) return "Amado";
        if ("belarmino".equalsIgnoreCase(school)) return "Belarmino";
        return "";
    }

    private static void drawSchoolBadge(Canvas c, Context ctx, String school, float rightX, float centerY, float badgeH) {
        Bitmap logo = getLogo(ctx, school);
        if (logo == null) return;

        float aspect = (float) logo.getWidth() / Math.max(1, logo.getHeight());
        float pad = Math.max(3f, badgeH * 0.10f);
        float imgH = badgeH - pad * 2f;
        float imgW = Math.min(badgeH * 1.45f, imgH * aspect);
        float badgeW = imgW + pad * 2f;

        RectF bg = new RectF(rightX - badgeW, centerY - badgeH / 2f, rightX, centerY + badgeH / 2f);
        Paint pBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        pBg.setColor(Color.parseColor("#F4FFFFFF"));
        c.drawRoundRect(bg, badgeH * 0.28f, badgeH * 0.28f, pBg);

        Rect src = new Rect(0, 0, logo.getWidth(), logo.getHeight());
        RectF dst = new RectF(bg.left + pad, bg.top + pad, bg.right - pad, bg.bottom - pad);
        Paint pImg = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        c.drawBitmap(logo, src, dst, pImg);
    }

    public static Bitmap render(Context ctx, ScheduleModel.ScheduleData data, Type type, int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        float rOuter = Math.min(w, h) * 0.08f;
        rOuter = Math.max(24f, Math.min(40f, rOuter));

        Paint pBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        pBg.setColor(BG_CARD);
        RectF outer = new RectF(2f, 2f, w - 2f, h - 2f);
        c.drawRoundRect(outer, rOuter, rOuter, pBg);

        Paint pBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        pBorder.setStyle(Paint.Style.STROKE);
        pBorder.setStrokeWidth(2.2f);
        pBorder.setColor(BORDER_SUBTLE);
        c.drawRoundRect(outer, rOuter, rOuter, pBorder);

        int today = ScheduleModel.todayIsoDay();
        int displayDay = (today >= 1 && today <= 5) ? today : 1;
        boolean isActualToday = (today == displayDay);
        int nowMin = ScheduleModel.nowMinutes();

        switch (type) {
            case NOW_NEXT:
                drawNowNext(c, ctx, data, today, nowMin, w, h);
                break;
            case MORNING:
                drawShift(c, ctx, data, displayDay, isActualToday, nowMin, "manha",
                        "MANHÃ • " + ScheduleModel.dayShort(displayDay), w, h);
                break;
            case AFTERNOON:
                drawShift(c, ctx, data, displayDay, isActualToday, nowMin, "tarde",
                        "TARDE • " + ScheduleModel.dayShort(displayDay), w, h);
                break;
            case FULL_DAY:
                drawFullDay(c, ctx, data, displayDay, isActualToday, nowMin, w, h);
                break;
            case WEEK:
                drawWeek(c, data, today, nowMin, w, h);
                break;
        }
        return bmp;
    }

    private static void drawNowNext(Canvas c, Context ctx, ScheduleModel.ScheduleData data,
                                    int today, int nowMin, int w, int h) {
        float pad = w * 0.036f;
        float gap = pad * 0.7f;
        float cardW = (w - pad * 2f - gap) / 2f;
        float cardH = h - pad * 2f;

        ScheduleModel.Lesson cur = (today <= 5) ? data.getCurrent(today, nowMin) : null;
        ScheduleModel.Lesson nxt = (today <= 5) ? data.getNext(today, nowMin) : null;

        // Left card: AGORA
        RectF left = new RectF(pad, pad, pad + cardW, pad + cardH);
        drawInnerCard(c, left, cur != null ? cur.colorInt : BG_INNER, cur != null);

        Paint pLabel = textPaint(Math.min(cardH * 0.11f, 24f), true,
                cur != null ? Color.parseColor("#DDFFFFFF") : TEXT_MUTED);
        Paint pTitle = textPaint(Math.min(cardH * 0.22f, 44f), true, TEXT_MAIN);
        Paint pSub = textPaint(Math.min(cardH * 0.14f, 28f), true,
                cur != null ? Color.WHITE : TEXT_MUTED);

        float lx = left.left + cardW * 0.08f;
        float ly = left.top + cardH * 0.22f;
        c.drawText("AGORA", lx, ly, pLabel);

        if (cur != null) {
            drawSchoolBadge(c, ctx, cur.school, left.right - cardW * 0.06f, left.top + cardH * 0.19f,
                    Math.min(cardH * 0.24f, 52f));
            c.drawText(fitText(cur.title, pTitle, cardW * 0.84f), lx, left.top + cardH * 0.52f, pTitle);
            int rem = Math.max(1, cur.endMinutes - nowMin);
            String meta = cur.start + "–" + cur.end + " • -" + rem + "m";
            c.drawText(fitText(meta, pSub, cardW * 0.84f), lx, left.top + cardH * 0.73f, pSub);

            float pct = Math.max(0f, Math.min(1f,
                    (float) (nowMin - cur.startMinutes) / Math.max(1, cur.endMinutes - cur.startMinutes)));
            float barY = left.bottom - cardH * 0.13f;
            float barW = cardW * 0.84f;
            Paint pTrack = new Paint(Paint.ANTI_ALIAS_FLAG);
            pTrack.setColor(Color.parseColor("#40000000"));
            c.drawRoundRect(new RectF(lx, barY, lx + barW, barY + 10f), 5f, 5f, pTrack);
            Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
            pFill.setColor(Color.WHITE);
            c.drawRoundRect(new RectF(lx, barY, lx + barW * pct, barY + 10f), 5f, 5f, pFill);
        } else {
            c.drawText(today <= 5 ? "Livre" : "Fim de semana", lx, left.top + cardH * 0.54f, pTitle);
            c.drawText("Sem aula agora", lx, left.top + cardH * 0.74f, pSub);
        }

        // Right card: PRÓXIMA
        RectF right = new RectF(left.right + gap, pad, w - pad, pad + cardH);
        drawInnerCard(c, right, BG_INNER, false);

        float rx = right.left + cardW * 0.08f;
        Paint pLabelR = textPaint(Math.min(cardH * 0.11f, 24f), true, TEXT_MUTED);
        c.drawText("PRÓXIMA", rx, ly, pLabelR);

        if (nxt != null) {
            drawSchoolBadge(c, ctx, nxt.school, right.right - cardW * 0.06f, right.top + cardH * 0.19f,
                    Math.min(cardH * 0.24f, 52f));

            Paint pPill = new Paint(Paint.ANTI_ALIAS_FLAG);
            pPill.setColor(nxt.colorInt);
            c.drawRoundRect(new RectF(rx, right.top + cardH * 0.30f, rx + 12f, right.bottom - cardH * 0.16f),
                    6f, 6f, pPill);

            float tx = rx + 24f;
            float avail = cardW * 0.84f - 24f;
            c.drawText(fitText(nxt.title, pTitle, avail), tx, right.top + cardH * 0.54f, pTitle);

            int diff = nxt.startMinutes - nowMin;
            String wait = diff >= 60 ? ("em " + (diff / 60) + "h" + (diff % 60 > 0 ? (diff % 60) + "m" : ""))
                    : ("em " + diff + " min");
            Paint pTimeR = textPaint(Math.min(cardH * 0.15f, 30f), true, TEXT_MAIN);
            c.drawText(fitText(nxt.start + " • " + wait, pTimeR, avail), tx, right.top + cardH * 0.75f, pTimeR);
            if (!nxt.subtitle.isEmpty()) {
                Paint pSubR = textPaint(Math.min(cardH * 0.12f, 22f), false, TEXT_MUTED);
                c.drawText(fitText(nxt.subtitle, pSubR, avail), tx, right.top + cardH * 0.90f, pSubR);
            }
        } else {
            Paint pSubR = textPaint(Math.min(cardH * 0.12f, 24f), false, TEXT_MUTED);
            c.drawText("Concluído", rx, right.top + cardH * 0.54f, pTitle);
            c.drawText("Sem mais aulas hoje", rx, right.top + cardH * 0.74f, pSubR);
        }
    }

    private static void drawShift(Canvas c, Context ctx, ScheduleModel.ScheduleData data, int day,
                                  boolean isToday, int nowMin, String shift,
                                  String header, int w, int h) {
        float pad = w * 0.036f;
        float headerH = Math.min(h * 0.17f, 48f);

        List<ScheduleModel.Lesson> list = data.getByDayAndShift(day, shift);
        String school = detectShiftSchool(list);
        String sName = schoolLabel(school);
        String fullHeader = sName.isEmpty() ? header : (header + " • " + sName);

        float badgeH = headerH * 0.92f;
        float badgeReserve = sName.isEmpty() ? 0f : (badgeH * 1.65f);
        Paint pHead = textPaint(headerH * 0.54f, true, ACCENT);
        c.drawText(fitText(fullHeader, pHead, w - pad * 2f - badgeReserve), pad, pad + headerH * 0.68f, pHead);
        drawSchoolBadge(c, ctx, school, w - pad, pad + headerH * 0.50f, badgeH);

        float topY = pad + headerH + 8f;
        float availH = h - topY - pad;
        drawLessonStack(c, list, pad, topY, w - pad * 2f, availH, isToday, nowMin);
    }

    private static void drawFullDay(Canvas c, Context ctx, ScheduleModel.ScheduleData data, int day,
                                    boolean isToday, int nowMin, int w, int h) {
        float pad = w * 0.034f;
        float headerH = Math.min(h * 0.11f, 42f);

        Paint pHead = textPaint(headerH * 0.66f, true, TEXT_MAIN);
        c.drawText("HOJE • " + ScheduleModel.dayName(day).toUpperCase(), pad, pad + headerH * 0.7f, pHead);

        float topY = pad + headerH + 8f;
        float colGap = pad * 0.7f;
        float colW = (w - pad * 2f - colGap) / 2f;

        drawDayColumn(c, ctx, data.getByDayAndShift(day, "manha"), "MANHÃ",
                pad, topY, colW, h - topY - pad, isToday, nowMin);
        drawDayColumn(c, ctx, data.getByDayAndShift(day, "tarde"), "TARDE",
                pad + colW + colGap, topY, colW, h - topY - pad, isToday, nowMin);
    }

    private static void drawDayColumn(Canvas c, Context ctx, List<ScheduleModel.Lesson> list, String label,
                                      float x, float y, float w, float h,
                                      boolean isToday, int nowMin) {
        float lblH = Math.min(h * 0.11f, 38f);
        String school = detectShiftSchool(list);
        String sName = schoolLabel(school);
        String fullLabel = sName.isEmpty() ? label : (label + " • " + sName);

        float badgeH = lblH * 0.92f;
        float badgeReserve = sName.isEmpty() ? 0f : (badgeH * 1.65f);
        Paint pLbl = textPaint(lblH * 0.56f, true, TEXT_MUTED);
        c.drawText(fitText(fullLabel, pLbl, w - 8f - badgeReserve), x + 4f, y + lblH * 0.68f, pLbl);

        drawSchoolBadge(c, ctx, school, x + w - 2f, y + lblH * 0.48f, badgeH);

        float startY = y + lblH + 6f;
        float availH = h - lblH - 6f;
        drawLessonStack(c, list, x, startY, w, availH, isToday, nowMin);
    }

    private static void drawLessonStack(Canvas c, List<ScheduleModel.Lesson> list,
                                        float x, float y, float w, float h,
                                        boolean isToday, int nowMin) {
        if (list.isEmpty()) {
            RectF r = new RectF(x, y, x + w, y + h);
            drawInnerCard(c, r, BG_INNER, false);
            Paint pE = textPaint(Math.min(w * 0.09f, 26f), true, TEXT_MUTED);
            pE.setTextAlign(Paint.Align.CENTER);
            c.drawText("Turno livre", r.centerX(), r.centerY() + pE.getTextSize() * 0.35f, pE);
            return;
        }

        float gap = 7f;
        float totalWeight = 0f;
        for (ScheduleModel.Lesson l : list) {
            totalWeight += l.isBreak ? 0.58f : 1.0f;
        }
        float usableH = h - gap * (list.size() - 1);
        float curY = y;

        for (ScheduleModel.Lesson l : list) {
            float rowH = usableH * ((l.isBreak ? 0.58f : 1.0f) / totalWeight);
            RectF r = new RectF(x, curY, x + w, curY + rowH);
            boolean active = isToday && nowMin >= l.startMinutes && nowMin < l.endMinutes;
            boolean past = isToday && nowMin >= l.endMinutes;
            drawLessonRow(c, r, l, active, past);
            curY += rowH + gap;
        }
    }

    private static void drawWeek(Canvas c, ScheduleModel.ScheduleData data,
                                 int today, int nowMin, int w, int h) {
        float pad = w * 0.025f;
        float colGap = 8f;
        float colW = (w - pad * 2f - colGap * 4f) / 5f;
        float headH = Math.min(h * 0.11f, 36f);

        for (int d = 1; d <= 5; d++) {
            float x = pad + (d - 1) * (colW + colGap);
            boolean isToday = (d == today);

            RectF colRect = new RectF(x, pad, x + colW, h - pad);
            Paint pCol = new Paint(Paint.ANTI_ALIAS_FLAG);
            pCol.setColor(isToday ? Color.parseColor("#FF1D2C4B") : BG_INNER);
            c.drawRoundRect(colRect, 14f, 14f, pCol);

            if (isToday) {
                Paint pHi = new Paint(Paint.ANTI_ALIAS_FLAG);
                pHi.setStyle(Paint.Style.STROKE);
                pHi.setStrokeWidth(2.4f);
                pHi.setColor(ACCENT);
                c.drawRoundRect(colRect, 14f, 14f, pHi);
            }

            Paint pDay = textPaint(headH * 0.56f, true, isToday ? ACCENT : TEXT_MUTED);
            pDay.setTextAlign(Paint.Align.CENTER);
            c.drawText(ScheduleModel.dayShort(d), x + colW / 2f, pad + headH * 0.72f, pDay);

            // In week view, keep it crisp by showing all non-break classes + Hora Atividade
            List<ScheduleModel.Lesson> all = data.getByDay(d);
            java.util.ArrayList<ScheduleModel.Lesson> list = new java.util.ArrayList<>();
            for (ScheduleModel.Lesson l : all) {
                if (!l.isBreak) list.add(l);
            }

            float topY = pad + headH + 4f;
            float innerPad = 6f;
            float availH = (h - pad - innerPad) - topY;
            int slots = Math.max(7, list.size());
            float gap = 5f;
            float pillH = (availH - gap * (slots - 1)) / slots;

            for (int i = 0; i < list.size(); i++) {
                ScheduleModel.Lesson l = list.get(i);
                float py = topY + i * (pillH + gap);
                RectF pr = new RectF(x + innerPad, py, x + colW - innerPad, py + pillH);
                boolean active = isToday && nowMin >= l.startMinutes && nowMin < l.endMinutes;
                boolean past = isToday && nowMin >= l.endMinutes;

                Paint pPill = new Paint(Paint.ANTI_ALIAS_FLAG);
                pPill.setColor(past ? applyAlpha(l.colorInt, 115) : l.colorInt);
                c.drawRoundRect(pr, 9f, 9f, pPill);

                if (active) {
                    Paint pAct = new Paint(Paint.ANTI_ALIAS_FLAG);
                    pAct.setStyle(Paint.Style.STROKE);
                    pAct.setStrokeWidth(2.5f);
                    pAct.setColor(Color.WHITE);
                    c.drawRoundRect(pr, 9f, 9f, pAct);
                }

                float tSize = Math.min(pillH * 0.42f, 21f);
                Paint pT = textPaint(tSize, true, Color.WHITE);
                Paint pH = textPaint(Math.min(pillH * 0.38f, 19f), true, Color.parseColor("#F2FFFFFF"));
                float tx = pr.left + 7f;
                float availW = pr.width() - 14f;
                c.drawText(fitText(l.title, pT, availW), tx, pr.top + pillH * 0.46f, pT);
                c.drawText(fitText(l.start, pH, availW), tx, pr.top + pillH * 0.86f, pH);
            }
        }
    }

    private static void drawLessonRow(Canvas c, RectF r, ScheduleModel.Lesson l,
                                      boolean active, boolean past) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(past ? applyAlpha(l.colorInt, 115) : l.colorInt);
        c.drawRoundRect(r, l.isBreak ? 10f : 14f, l.isBreak ? 10f : 14f, p);

        if (active) {
            Paint pAct = new Paint(Paint.ANTI_ALIAS_FLAG);
            pAct.setStyle(Paint.Style.STROKE);
            pAct.setStrokeWidth(3f);
            pAct.setColor(Color.WHITE);
            c.drawRoundRect(r, l.isBreak ? 10f : 14f, l.isBreak ? 10f : 14f, pAct);
        }

        float h = r.height();
        float titleSz = l.isBreak ? Math.min(h * 0.48f, 22f) : Math.min(h * 0.40f, 28f);
        // Horário maior, em negrito e bem legível!
        float timeSz = l.isBreak ? Math.min(h * 0.50f, 24f) : Math.min(h * 0.44f, 32f);

        Paint pTitle = textPaint(titleSz, !l.isBreak, l.isBreak ? Color.parseColor("#CBD5E1") : Color.WHITE);
        Paint pTime = textPaint(timeSz, true, Color.WHITE);
        pTime.setTextAlign(Paint.Align.RIGHT);

        float padX = 14f;
        String leftText = l.displayTitle();
        String rightText = l.isBreak ? (l.start + "–" + l.end) : l.start;

        float rightW = pTime.measureText(rightText) + 12f;
        float availLeft = r.width() - padX * 2f - rightW;

        c.drawText(fitText(leftText, pTitle, availLeft), r.left + padX, r.centerY() + titleSz * 0.34f, pTitle);
        c.drawText(rightText, r.right - padX, r.centerY() + timeSz * 0.34f, pTime);
    }

    private static void drawInnerCard(Canvas c, RectF r, int color, boolean glow) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        c.drawRoundRect(r, 20f, 20f, p);
        if (glow) {
            Paint pb = new Paint(Paint.ANTI_ALIAS_FLAG);
            pb.setStyle(Paint.Style.STROKE);
            pb.setStrokeWidth(2.5f);
            pb.setColor(Color.parseColor("#99FFFFFF"));
            c.drawRoundRect(r, 20f, 20f, pb);
        }
    }

    private static Paint textPaint(float size, boolean bold, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(bold ? Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                : Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        return p;
    }

    private static String fitText(String text, Paint paint, float maxW) {
        if (text == null) return "";
        if (maxW <= 10f) return "";
        if (paint.measureText(text) <= maxW) return text;
        String ell = "…";
        int len = text.length();
        while (len > 1 && paint.measureText(text.substring(0, len) + ell) > maxW) {
            len--;
        }
        return text.substring(0, len) + ell;
    }

    private static int applyAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
