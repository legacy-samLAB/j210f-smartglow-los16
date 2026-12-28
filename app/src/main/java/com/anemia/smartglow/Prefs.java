package com.anemia.smartglow;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Prefs {
    private static final String NAME = "smartglow_prefs";

    public static class AppRule {
        public String pkg;
        public String label;
        public String color;
        public String quad;
        public int onMs;
        public int offMs;

        public AppRule(String pkg, String label, String color, String quad, int onMs, int offMs) {
            this.pkg = pkg;
            this.label = label;
            this.color = cleanHex(color, "00FFFF");
            this.quad = (quad == null || quad.isEmpty()) ? "A" : quad;
            this.onMs = onMs;
            this.offMs = offMs;
        }
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static String cleanHex(String hex, String fallback) {
        if (hex == null) return fallback;
        String s = hex.trim().replace("#", "").toUpperCase();
        if (s.matches("[0-9A-F]{6}")) return s;
        return fallback;
    }

    public static boolean isMasterEnabled(Context ctx) { return sp(ctx).getBoolean("master_enabled", true); }
    public static void setMasterEnabled(Context ctx, boolean v) { sp(ctx).edit().putBoolean("master_enabled", v).apply(); }

    public static boolean isRingLightOn(Context ctx) { return sp(ctx).getBoolean("ring_light_on", false); }
    public static void setRingLightOn(Context ctx, boolean v) { sp(ctx).edit().putBoolean("ring_light_on", v).apply(); }

    public static String getRingLightColor(Context ctx) { return cleanHex(sp(ctx).getString("ring_light_color", "FFFFFF"), "FFFFFF"); }
    public static void setRingLightColor(Context ctx, String hex) { sp(ctx).edit().putString("ring_light_color", cleanHex(hex, "FFFFFF")).apply(); }

    public static int getBrightness(Context ctx) { return Math.max(10, Math.min(100, sp(ctx).getInt("brightness", 100))); }
    public static void setBrightness(Context ctx, int pct) { sp(ctx).edit().putInt("brightness", Math.max(10, Math.min(100, pct))).apply(); }

    public static boolean isScreenOffOnly(Context ctx) { return sp(ctx).getBoolean("screen_off_only", true); }
    public static void setScreenOffOnly(Context ctx, boolean v) { sp(ctx).edit().putBoolean("screen_off_only", v).apply(); }

    public static boolean isQuietEnabled(Context ctx) { return sp(ctx).getBoolean("quiet_enabled", false); }
    public static void setQuietEnabled(Context ctx, boolean v) { sp(ctx).edit().putBoolean("quiet_enabled", v).apply(); }

    public static int getQuietStart(Context ctx) { return sp(ctx).getInt("quiet_start", 23); }
    public static void setQuietStart(Context ctx, int h) { sp(ctx).edit().putInt("quiet_start", h % 24).apply(); }

    public static int getQuietEnd(Context ctx) { return sp(ctx).getInt("quiet_end", 7); }
    public static void setQuietEnd(Context ctx, int h) { sp(ctx).edit().putInt("quiet_end", h % 24).apply(); }

    public static boolean isQuietHoursNow(Context ctx) {
        if (!isQuietEnabled(ctx)) return false;
        int start = getQuietStart(ctx);
        int end = getQuietEnd(ctx);
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (start == end) return false;
        if (start < end) return hour >= start && hour < end;
        return hour >= start || hour < end;
    }

    public static boolean isNotifDefaultEnabled(Context ctx) { return sp(ctx).getBoolean("notif_default_enabled", true); }
    public static void setNotifDefaultEnabled(Context ctx, boolean v) { sp(ctx).edit().putBoolean("notif_default_enabled", v).apply(); }

    public static String getNotifDefaultColor(Context ctx) { return cleanHex(sp(ctx).getString("notif_default_color", "00FFFF"), "00FFFF"); }
    public static void setNotifDefaultColor(Context ctx, String hex) { sp(ctx).edit().putString("notif_default_color", cleanHex(hex, "00FFFF")).apply(); }

    public static boolean isChargeEnabled(Context ctx) { return sp(ctx).getBoolean("charge_enabled", true); }
    public static void setChargeEnabled(Context ctx, boolean v) { sp(ctx).edit().putBoolean("charge_enabled", v).apply(); }

    public static boolean isChargePulse(Context ctx) { return sp(ctx).getBoolean("charge_pulse", true); }
    public static void setChargePulse(Context ctx, boolean v) { sp(ctx).edit().putBoolean("charge_pulse", v).apply(); }

    public static String getChargeColor(Context ctx) { return cleanHex(sp(ctx).getString("charge_color", "FF8800"), "FF8800"); }
    public static void setChargeColor(Context ctx, String hex) { sp(ctx).edit().putString("charge_color", cleanHex(hex, "FF8800")).apply(); }

    public static String getChargeFullColor(Context ctx) { return cleanHex(sp(ctx).getString("charge_full_color", "00FF00"), "00FF00"); }
    public static void setChargeFullColor(Context ctx, String hex) { sp(ctx).edit().putString("charge_full_color", cleanHex(hex, "00FF00")).apply(); }

    public static boolean isLowBatEnabled(Context ctx) { return sp(ctx).getBoolean("low_bat_enabled", true); }
    public static void setLowBatEnabled(Context ctx, boolean v) { sp(ctx).edit().putBoolean("low_bat_enabled", v).apply(); }

    public static int getLowBatThreshold(Context ctx) { return sp(ctx).getInt("low_bat_threshold", 15); }
    public static void setLowBatThreshold(Context ctx, int pct) { sp(ctx).edit().putInt("low_bat_threshold", Math.max(5, Math.min(50, pct))).apply(); }

    public static String getLowBatColor(Context ctx) { return cleanHex(sp(ctx).getString("low_bat_color", "FF0000"), "FF0000"); }
    public static void setLowBatColor(Context ctx, String hex) { sp(ctx).edit().putString("low_bat_color", cleanHex(hex, "FF0000")).apply(); }

    public static boolean isCallEnabled(Context ctx) { return sp(ctx).getBoolean("call_enabled", true); }
    public static void setCallEnabled(Context ctx, boolean v) { sp(ctx).edit().putBoolean("call_enabled", v).apply(); }

    public static String getCallColor(Context ctx) { return cleanHex(sp(ctx).getString("call_color", "00FF88"), "00FF88"); }
    public static void setCallColor(Context ctx, String hex) { sp(ctx).edit().putString("call_color", cleanHex(hex, "00FF88")).apply(); }

    public static String getQuadColor(Context ctx, int idx) {
        String[] defs = {"FF0000", "00FF00", "0000FF", "FFFF00"};
        return cleanHex(sp(ctx).getString("quad_" + idx, defs[idx]), defs[idx]);
    }

    public static void setQuadColor(Context ctx, int idx, String hex) {
        sp(ctx).edit().putString("quad_" + idx, cleanHex(hex, "FFFFFF")).apply();
    }

    public static Map<String, AppRule> getAppRules(Context ctx) {
        Map<String, AppRule> map = new LinkedHashMap<>();
        String raw = sp(ctx).getString("app_rules_json", "{}");
        try {
            JSONObject root = new JSONObject(raw);
            Iterator<String> it = root.keys();
            while (it.hasNext()) {
                String pkg = it.next();
                JSONObject o = root.optJSONObject(pkg);
                if (o != null) {
                    map.put(pkg, new AppRule(
                            pkg,
                            o.optString("label", pkg),
                            o.optString("color", "00FFFF"),
                            o.optString("quad", "A"),
                            o.optInt("on", 500),
                            o.optInt("off", 1000)
                    ));
                }
            }
        } catch (Exception ignored) {}
        return map;
    }

    public static void saveAppRule(Context ctx, AppRule rule) {
        Map<String, AppRule> map = getAppRules(ctx);
        map.put(rule.pkg, rule);
        writeRules(ctx, map);
    }

    public static void deleteAppRule(Context ctx, String pkg) {
        Map<String, AppRule> map = getAppRules(ctx);
        map.remove(pkg);
        writeRules(ctx, map);
    }

    private static void writeRules(Context ctx, Map<String, AppRule> map) {
        JSONObject root = new JSONObject();
        try {
            for (AppRule r : map.values()) {
                JSONObject o = new JSONObject();
                o.put("label", r.label);
                o.put("color", r.color);
                o.put("quad", r.quad);
                o.put("on", r.onMs);
                o.put("off", r.offMs);
                root.put(r.pkg, o);
            }
        } catch (Exception ignored) {}
        sp(ctx).edit().putString("app_rules_json", root.toString()).apply();
    }
}
