package com.anemia.smartglow;

import android.app.Notification;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.Map;

public class SmartGlowNotificationService extends NotificationListenerService {
    private boolean registered = false;

    private final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                SmartGlowController.updateBattery(ctx, intent);
            } else if (Intent.ACTION_SCREEN_ON.equals(action) || Intent.ACTION_USER_PRESENT.equals(action)) {
                if (Prefs.isScreenOffOnly(ctx)) {
                    SmartGlowController.setActiveNotification(ctx, null);
                } else {
                    SmartGlowController.evaluate(ctx, false);
                }
            } else if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                scanActive();
                SmartGlowController.evaluate(ctx, false);
            } else if (Intent.ACTION_POWER_CONNECTED.equals(action) || Intent.ACTION_POWER_DISCONNECTED.equals(action)) {
                SmartGlowController.refreshBatteryFromSticky(ctx);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_POWER_CONNECTED);
        f.addAction(Intent.ACTION_POWER_DISCONNECTED);
        registerReceiver(stateReceiver, f);
        registered = true;
        SmartGlowController.refreshBatteryFromSticky(this);
    }

    @Override
    public void onDestroy() {
        if (registered) {
            try { unregisterReceiver(stateReceiver); } catch (Exception ignored) {}
            registered = false;
        }
        super.onDestroy();
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        scanActive();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || isIgnored(sbn)) return;
        Map<String, Prefs.AppRule> rules = Prefs.getAppRules(this);
        if (rules.containsKey(sbn.getPackageName()) || Prefs.isNotifDefaultEnabled(this)) {
            SmartGlowController.setActiveNotification(this, sbn.getPackageName());
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        scanActive();
    }

    private boolean isIgnored(StatusBarNotification sbn) {
        if (sbn.isOngoing()) return true;
        if (getPackageName().equals(sbn.getPackageName())) return true;
        Notification n = sbn.getNotification();
        return n != null && (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0;
    }

    private void scanActive() {
        try {
            StatusBarNotification[] list = getActiveNotifications();
            if (list == null) {
                SmartGlowController.setActiveNotification(this, null);
                return;
            }
            Map<String, Prefs.AppRule> rules = Prefs.getAppRules(this);
            boolean defOn = Prefs.isNotifDefaultEnabled(this);
            String bestPkg = null;
            long bestTime = -1;
            for (StatusBarNotification sbn : list) {
                if (isIgnored(sbn)) continue;
                String pkg = sbn.getPackageName();
                if (rules.containsKey(pkg) || defOn) {
                    if (sbn.getPostTime() >= bestTime) {
                        bestTime = sbn.getPostTime();
                        bestPkg = pkg;
                    }
                }
            }
            SmartGlowController.setActiveNotification(this, bestPkg);
        } catch (Exception ignored) {}
    }
}
