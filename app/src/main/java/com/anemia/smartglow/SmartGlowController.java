package com.anemia.smartglow;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.PowerManager;
import android.service.quicksettings.TileService;
import java.util.Map;

public final class SmartGlowController {
    private static boolean callRinging = false;
    private static boolean charging = false;
    private static boolean batteryFull = false;
    private static int batteryLevel = 100;
    private static String activeNotifPkg = null;
    private static String manualCmd = null;
    private static String lastSentCmd = null;

    public static synchronized void setCallRinging(Context ctx, boolean ringing) {
        callRinging = ringing;
        evaluate(ctx, false);
    }

    public static synchronized void setActiveNotification(Context ctx, String pkg) {
        activeNotifPkg = pkg;
        evaluate(ctx, false);
    }

    public static synchronized void setManualCommand(Context ctx, String cmd) {
        manualCmd = cmd;
        evaluate(ctx, true);
    }

    public static synchronized void clearManual(Context ctx) {
        manualCmd = null;
        Prefs.setRingLightOn(ctx, false);
        requestTileRefresh(ctx);
        evaluate(ctx, true);
    }

    public static synchronized void updateBattery(Context ctx, Intent intent) {
        if (intent == null) return;
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        charging = plugged != 0 || status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        if (level >= 0 && scale > 0) {
            batteryLevel = (level * 100) / scale;
        }
        batteryFull = (status == BatteryManager.BATTERY_STATUS_FULL) || (charging && batteryLevel >= 100);
        evaluate(ctx, false);
    }

    public static void refreshBatteryFromSticky(Context ctx) {
        Intent sticky = ctx.getApplicationContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) updateBattery(ctx, sticky);
    }

    public static void requestTileRefresh(Context ctx) {
        try {
            TileService.requestListeningState(ctx, new ComponentName(ctx, SmartGlowTileService.class));
            TileService.requestListeningState(ctx, new ComponentName(ctx, RingLightTileService.class));
        } catch (Exception ignored) {}
    }

    public static synchronized void evaluate(Context ctx, boolean force) {
        String desired = computeCommand(ctx);
        if (!force && desired.equals(lastSentCmd)) return;
        lastSentCmd = desired;
        BridgeClient.sendAsync(desired, null);
    }

    private static String computeCommand(Context ctx) {
        int pct = Prefs.getBrightness(ctx);

        if (callRinging && Prefs.isMasterEnabled(ctx) && Prefs.isCallEnabled(ctx)) {
            return BridgeClient.buildCmd("A", Prefs.getCallColor(ctx), 250, 250, 0, pct);
        }

        if (Prefs.isRingLightOn(ctx)) {
            return BridgeClient.buildCmd("A", Prefs.getRingLightColor(ctx), 0, 0, 0, pct);
        }

        if (manualCmd != null) {
            return manualCmd;
        }

        if (!Prefs.isMasterEnabled(ctx) || Prefs.isQuietHoursNow(ctx)) {
            return "0";
        }

        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        boolean screenOn = pm != null && pm.isInteractive();

        if (Prefs.isScreenOffOnly(ctx) && screenOn) {
            return "0";
        }

        if (activeNotifPkg != null) {
            Map<String, Prefs.AppRule> rules = Prefs.getAppRules(ctx);
            Prefs.AppRule rule = rules.get(activeNotifPkg);
            if (rule != null) {
                return BridgeClient.buildCmd(rule.quad, rule.color, rule.onMs, rule.offMs, 0, pct);
            } else if (Prefs.isNotifDefaultEnabled(ctx)) {
                return BridgeClient.buildCmd("A", Prefs.getNotifDefaultColor(ctx), 500, 1000, 0, pct);
            }
        }

        if (!charging && Prefs.isLowBatEnabled(ctx) && batteryLevel <= Prefs.getLowBatThreshold(ctx)) {
            return BridgeClient.buildCmd("A", Prefs.getLowBatColor(ctx), 400, 2000, 0, pct);
        }

        if (charging && Prefs.isChargeEnabled(ctx)) {
            if (batteryFull) {
                return BridgeClient.buildCmd("A", Prefs.getChargeFullColor(ctx), 0, 0, 0, pct);
            }
            int onMs = Prefs.isChargePulse(ctx) ? 1500 : 0;
            int offMs = Prefs.isChargePulse(ctx) ? 1500 : 0;
            return BridgeClient.buildCmd("A", Prefs.getChargeColor(ctx), onMs, offMs, 0, pct);
        }

        return "0";
    }
}
