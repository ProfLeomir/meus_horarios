package br.com.leomir.horarios;

import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class ScheduleModel {

    public static class Lesson {
        public final String id;
        public final int day; // 1=Seg .. 5=Sex
        public final String shift; // "manha" or "tarde"
        public final String start; // "HH:mm"
        public final String end;   // "HH:mm"
        public final String title;
        public final String subtitle;
        public final int periods;
        public final String colorHex;
        public final int colorInt;
        public final int startMinutes;
        public final int endMinutes;
        public final String school; // "amado" or "belarmino"
        public final boolean isBreak;

        public Lesson(String id, int day, String shift, String start, String end,
                      String title, String subtitle, int periods, String colorHex,
                      String school, boolean isBreak) {
            this.id = id;
            this.day = day;
            this.shift = shift;
            this.start = start;
            this.end = end;
            this.title = title;
            this.subtitle = subtitle == null ? "" : subtitle;
            this.periods = periods;
            this.colorHex = (colorHex == null || colorHex.isEmpty()) ? "#2563EB" : colorHex;
            this.colorInt = parseColorSafe(this.colorHex);
            this.startMinutes = toMinutes(start);
            this.endMinutes = toMinutes(end);
            this.school = school == null ? "" : school;
            this.isBreak = isBreak;
        }

        public String displayTitle() {
            if (subtitle != null && !subtitle.isEmpty()) {
                return title + " • " + subtitle;
            }
            return title;
        }

        public String timeRange() {
            return start + " – " + end;
        }
    }

    public static class ScheduleData {
        public final String title;
        public final String updatedAt;
        public final String syncUrl;
        public final int alertMinutesBefore;
        public final List<Lesson> classes;

        public ScheduleData(String title, String updatedAt, String syncUrl,
                            int alertMinutesBefore, List<Lesson> classes) {
            this.title = title;
            this.updatedAt = updatedAt;
            this.syncUrl = syncUrl;
            this.alertMinutesBefore = alertMinutesBefore;
            this.classes = classes;
        }

        public List<Lesson> getByDay(int day) {
            List<Lesson> out = new ArrayList<>();
            for (Lesson l : classes) {
                if (l.day == day) out.add(l);
            }
            Collections.sort(out, Comparator.comparingInt(a -> a.startMinutes));
            return out;
        }

        public List<Lesson> getByDayAndShift(int day, String shift) {
            List<Lesson> out = new ArrayList<>();
            for (Lesson l : classes) {
                if (l.day == day && shift.equalsIgnoreCase(l.shift)) out.add(l);
            }
            Collections.sort(out, Comparator.comparingInt(a -> a.startMinutes));
            return out;
        }

        public Lesson getCurrent(int day, int nowMin) {
            for (Lesson l : getByDay(day)) {
                if (nowMin >= l.startMinutes && nowMin < l.endMinutes) {
                    return l;
                }
            }
            return null;
        }

        public Lesson getNext(int day, int nowMin) {
            for (Lesson l : getByDay(day)) {
                if (l.startMinutes > nowMin) {
                    return l;
                }
            }
            return null;
        }
    }

    public static ScheduleData parse(String jsonStr) throws Exception {
        JSONObject root = new JSONObject(jsonStr);
        String title = root.optString("title", "Horários • Prof. Leomir");
        String updatedAt = root.optString("updatedAt", "");
        String syncUrl = root.optString("syncUrl", "https://leomir.com.br/horarios/horarios.json");
        int alertMin = root.optInt("alertMinutesBefore", 5);
        JSONArray arr = root.getJSONArray("classes");
        List<Lesson> list = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            list.add(new Lesson(
                    o.optString("id", "c-" + i),
                    o.optInt("day", 1),
                    o.optString("shift", "manha"),
                    o.optString("start", "08:00"),
                    o.optString("end", "08:50"),
                    o.optString("title", "Aula"),
                    o.optString("subtitle", ""),
                    o.optInt("periods", 1),
                    o.optString("color", "#2563EB"),
                    o.optString("school", ""),
                    o.optBoolean("isBreak", false)
            ));
        }
        return new ScheduleData(title, updatedAt, syncUrl, alertMin, list);
    }

    public static int toMinutes(String hhmm) {
        try {
            String[] p = hhmm.trim().split(":");
            return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
        } catch (Exception e) {
            return 0;
        }
    }

    public static int parseColorSafe(String hex) {
        try {
            return Color.parseColor(hex);
        } catch (Exception e) {
            return Color.parseColor("#2563EB");
        }
    }

    /** Returns 1=Seg .. 5=Sex, 6=Sab, 7=Dom */
    public static int todayIsoDay() {
        int dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        switch (dow) {
            case Calendar.MONDAY: return 1;
            case Calendar.TUESDAY: return 2;
            case Calendar.WEDNESDAY: return 3;
            case Calendar.THURSDAY: return 4;
            case Calendar.FRIDAY: return 5;
            case Calendar.SATURDAY: return 6;
            default: return 7;
        }
    }

    public static int nowMinutes() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    public static String dayName(int day) {
        switch (day) {
            case 1: return "Segunda";
            case 2: return "Terça";
            case 3: return "Quarta";
            case 4: return "Quinta";
            case 5: return "Sexta";
            case 6: return "Sábado";
            default: return "Domingo";
        }
    }

    public static String dayShort(int day) {
        switch (day) {
            case 1: return "SEG";
            case 2: return "TER";
            case 3: return "QUA";
            case 4: return "QUI";
            case 5: return "SEX";
            case 6: return "SÁB";
            default: return "DOM";
        }
    }
}
