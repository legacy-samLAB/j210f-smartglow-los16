package com.anemia.smartglow;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String[][] PRESETS = {
            {"Cyan", "00FFFF"}, {"Blue", "0066FF"}, {"Green", "00FF00"},
            {"Lime", "AAFF00"}, {"Yellow", "FFFF00"}, {"Amber", "FF8800"},
            {"Red", "FF0000"}, {"Pink", "FF00AA"}, {"Purple", "AA00FF"},
            {"White", "FFFFFF"}
    };

    private TextView statusText;
    private TextView permNotifText;
    private TextView permPhoneText;
    private LinearLayout rulesContainer;
    private String manualColor = "00FFFF";
    private int manualPatternIdx = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        refreshRulesList();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#111318"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(14);
        root.setPadding(pad, pad, pad, dp(32));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Smart Glow");
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.WHITE);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("SM-J210F AN30259A Controller");
        sub.setTextSize(13);
        sub.setTextColor(Color.parseColor("#9CA3AF"));
        sub.setPadding(0, 0, 0, dp(12));
        root.addView(sub);

        LinearLayout statusCard = makeCard(root, "System & Permissions");
        statusText = makeInfoText(statusCard, "Bridge: Checking...");
        permNotifText = makeInfoText(statusCard, "Notification Access: ...");
        permPhoneText = makeInfoText(statusCard, "Call Alert Permission: ...");

        LinearLayout statusBtns = makeRow(statusCard);
        addSmallBtn(statusBtns, "Ping Bridge", v -> refreshStatus());
        addSmallBtn(statusBtns, "Notif Access", v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        addSmallBtn(statusBtns, "Call Perm", v -> requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 101));

        LinearLayout masterCard = makeCard(root, "Master & Schedule");
        Switch swMaster = makeSwitch(masterCard, "Enable Smart Glow Alerts", Prefs.isMasterEnabled(this));
        swMaster.setOnCheckedChangeListener((b, on) -> {
            Prefs.setMasterEnabled(this, on);
            if (!on) SmartGlowController.clearManual(this);
            else SmartGlowController.evaluate(this, true);
            SmartGlowController.requestTileRefresh(this);
        });

        Switch swScreenOff = makeSwitch(masterCard, "Only Glow When Screen Is Off", Prefs.isScreenOffOnly(this));
        swScreenOff.setOnCheckedChangeListener((b, on) -> {
            Prefs.setScreenOffOnly(this, on);
            SmartGlowController.evaluate(this, true);
        });

        TextView brightLbl = makeInfoText(masterCard, "Brightness: " + Prefs.getBrightness(this) + "%");
        SeekBar brightSeek = new SeekBar(this);
        brightSeek.setMax(90);
        brightSeek.setProgress(Prefs.getBrightness(this) - 10);
        brightSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                int pct = p + 10;
                brightLbl.setText("Brightness: " + pct + "%");
                Prefs.setBrightness(MainActivity.this, pct);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) { SmartGlowController.evaluate(MainActivity.this, true); }
        });
        masterCard.addView(brightSeek);

        Switch swQuiet = makeSwitch(masterCard, "Quiet Hours (" + formatQuiet() + ")", Prefs.isQuietEnabled(this));
        swQuiet.setOnCheckedChangeListener((b, on) -> {
            Prefs.setQuietEnabled(this, on);
            SmartGlowController.evaluate(this, true);
        });
        LinearLayout quietRow = makeRow(masterCard);
        addSmallBtn(quietRow, "Set Quiet Hours", v -> showQuietDialog(swQuiet));

        LinearLayout manualCard = makeCard(root, "Ring Light & 4-Quadrant Test");
        LinearLayout mRow1 = makeRow(manualCard);
        Button btnManualColor = addColorBtn(mRow1, "Color", manualColor);
        btnManualColor.setOnClickListener(v -> showColorDialog("Manual Ring Color", manualColor, hex -> {
            manualColor = hex;
            updateColorBtn(btnManualColor, "Color", hex);
        }));

        String[] patNames = {"Solid", "Pulse", "Fast"};
        Button btnPat = addSmallBtn(mRow1, "Mode: " + patNames[manualPatternIdx], null);
        btnPat.setOnClickListener(v -> {
            manualPatternIdx = (manualPatternIdx + 1) % 3;
            btnPat.setText("Mode: " + patNames[manualPatternIdx]);
        });

        LinearLayout mRow2 = makeRow(manualCard);
        addSmallBtn(mRow2, "Test Ring", v -> {
            int on = manualPatternIdx == 0 ? 0 : (manualPatternIdx == 1 ? 600 : 200);
            int off = manualPatternIdx == 0 ? 0 : (manualPatternIdx == 1 ? 600 : 200);
            String cmd = BridgeClient.buildCmd("A", manualColor, on, off, 0, Prefs.getBrightness(this));
            SmartGlowController.setManualCommand(this, cmd);
        });
        addSmallBtn(mRow2, "Rainbow 4Q", v -> {
            String[] cols = {"FF0000", "00FF00", "0000FF", "FFFF00"};
            SmartGlowController.setManualCommand(this, BridgeClient.buildQuadCmd(cols, 0, 0, 0, Prefs.getBrightness(this)));
        });
        addSmallBtn(mRow2, "Turn Off", v -> SmartGlowController.clearManual(this));

        TextView qLbl = makeInfoText(manualCard, "Custom 4 Quadrants (Q1-Q4):");
        qLbl.setPadding(0, dp(8), 0, dp(4));
        LinearLayout qRow = makeRow(manualCard);
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button qb = addColorBtn(qRow, "Q" + (i + 1), Prefs.getQuadColor(this, i));
            qb.setOnClickListener(v -> showColorDialog("Quadrant " + (idx + 1), Prefs.getQuadColor(this, idx), hex -> {
                Prefs.setQuadColor(this, idx, hex);
                updateColorBtn(qb, "Q" + (idx + 1), hex);
            }));
        }
        LinearLayout qApplyRow = makeRow(manualCard);
        addSmallBtn(qApplyRow, "Apply 4 Quadrants", v -> {
            String[] cols = {
                    Prefs.getQuadColor(this, 0), Prefs.getQuadColor(this, 1),
                    Prefs.getQuadColor(this, 2), Prefs.getQuadColor(this, 3)
            };
            SmartGlowController.setManualCommand(this, BridgeClient.buildQuadCmd(cols, 0, 0, 0, Prefs.getBrightness(this)));
        });
        Button btnRlColor = addColorBtn(qApplyRow, "QS Ring Color", Prefs.getRingLightColor(this));
        btnRlColor.setOnClickListener(v -> showColorDialog("Ring Light Tile Color", Prefs.getRingLightColor(this), hex -> {
            Prefs.setRingLightColor(this, hex);
            updateColorBtn(btnRlColor, "QS Ring Color", hex);
            if (Prefs.isRingLightOn(this)) SmartGlowController.evaluate(this, true);
        }));

        LinearLayout notifCard = makeCard(root, "Priority Alerts (Apps)");
        Switch swDefNotif = makeSwitch(notifCard, "Glow For Unlisted Apps", Prefs.isNotifDefaultEnabled(this));
        swDefNotif.setOnCheckedChangeListener((b, on) -> Prefs.setNotifDefaultEnabled(this, on));

        LinearLayout nRow = makeRow(notifCard);
        Button btnDefCol = addColorBtn(nRow, "Default Color", Prefs.getNotifDefaultColor(this));
        btnDefCol.setOnClickListener(v -> showColorDialog("Default Notification Color", Prefs.getNotifDefaultColor(this), hex -> {
            Prefs.setNotifDefaultColor(this, hex);
            updateColorBtn(btnDefCol, "Default Color", hex);
        }));
        addSmallBtn(nRow, "+ Add App Rule", v -> showAppPickerDialog());

        rulesContainer = new LinearLayout(this);
        rulesContainer.setOrientation(LinearLayout.VERTICAL);
        notifCard.addView(rulesContainer);

        LinearLayout usageCard = makeCard(root, "Charging, Battery & Calls");
        Switch swCharge = makeSwitch(usageCard, "Charging & Full Battery Glow", Prefs.isChargeEnabled(this));
        swCharge.setOnCheckedChangeListener((b, on) -> {
            Prefs.setChargeEnabled(this, on);
            SmartGlowController.refreshBatteryFromSticky(this);
        });
        Switch swChargePulse = makeSwitch(usageCard, "Pulse While Charging", Prefs.isChargePulse(this));
        swChargePulse.setOnCheckedChangeListener((b, on) -> {
            Prefs.setChargePulse(this, on);
            SmartGlowController.evaluate(this, true);
        });
        LinearLayout cRow = makeRow(usageCard);
        Button btnChgCol = addColorBtn(cRow, "Charging", Prefs.getChargeColor(this));
        btnChgCol.setOnClickListener(v -> showColorDialog("Charging Color", Prefs.getChargeColor(this), hex -> {
            Prefs.setChargeColor(this, hex);
            updateColorBtn(btnChgCol, "Charging", hex);
            SmartGlowController.evaluate(this, true);
        }));
        Button btnFullCol = addColorBtn(cRow, "Full 100%", Prefs.getChargeFullColor(this));
        btnFullCol.setOnClickListener(v -> showColorDialog("Full Battery Color", Prefs.getChargeFullColor(this), hex -> {
            Prefs.setChargeFullColor(this, hex);
            updateColorBtn(btnFullCol, "Full 100%", hex);
            SmartGlowController.evaluate(this, true);
        }));

        Switch swLow = makeSwitch(usageCard, "Low Battery Alert (<=" + Prefs.getLowBatThreshold(this) + "%)", Prefs.isLowBatEnabled(this));
        swLow.setOnCheckedChangeListener((b, on) -> {
            Prefs.setLowBatEnabled(this, on);
            SmartGlowController.refreshBatteryFromSticky(this);
        });
        LinearLayout lRow = makeRow(usageCard);
        Button btnLowCol = addColorBtn(lRow, "Low Bat", Prefs.getLowBatColor(this));
        btnLowCol.setOnClickListener(v -> showColorDialog("Low Battery Color", Prefs.getLowBatColor(this), hex -> {
            Prefs.setLowBatColor(this, hex);
            updateColorBtn(btnLowCol, "Low Bat", hex);
        }));
        addSmallBtn(lRow, "Threshold %", v -> showThresholdDialog(swLow));

        Switch swCall = makeSwitch(usageCard, "Incoming Call Pulse", Prefs.isCallEnabled(this));
        swCall.setOnCheckedChangeListener((b, on) -> Prefs.setCallEnabled(this, on));
        LinearLayout callRow = makeRow(usageCard);
        Button btnCallCol = addColorBtn(callRow, "Call Color", Prefs.getCallColor(this));
        btnCallCol.setOnClickListener(v -> showColorDialog("Incoming Call Color", Prefs.getCallColor(this), hex -> {
            Prefs.setCallColor(this, hex);
            updateColorBtn(btnCallCol, "Call Color", hex);
        }));

        setContentView(scroll);
    }

    private void refreshStatus() {
        String listeners = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean hasNotif = listeners != null && listeners.contains(getPackageName());
        permNotifText.setText("Notification Access: " + (hasNotif ? "Granted" : "Not Granted"));
        permNotifText.setTextColor(hasNotif ? Color.parseColor("#4ADE80") : Color.parseColor("#FBBF24"));

        boolean hasPhone = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        permPhoneText.setText("Call Alert Permission: " + (hasPhone ? "Granted" : "Not Granted"));
        permPhoneText.setTextColor(hasPhone ? Color.parseColor("#4ADE80") : Color.parseColor("#FBBF24"));

        statusText.setText("Bridge: Pinging...");
        BridgeClient.sendAsync("PING", reply -> runOnUiThread(() -> {
            boolean ok = "PONG OK".equals(reply);
            statusText.setText("Bridge: " + (ok ? "Online (AN30259A ready)" : "Offline (" + reply + ")"));
            statusText.setTextColor(ok ? Color.parseColor("#4ADE80") : Color.parseColor("#F87171"));
        }));
    }

    private void refreshRulesList() {
        rulesContainer.removeAllViews();
        Map<String, Prefs.AppRule> rules = Prefs.getAppRules(this);
        if (rules.isEmpty()) {
            TextView empty = makeInfoText(rulesContainer, "No per-app rules yet.");
            empty.setPadding(0, dp(6), 0, 0);
            return;
        }
        for (Prefs.AppRule r : rules.values()) {
            LinearLayout row = makeRow(rulesContainer);
            row.setPadding(0, dp(6), 0, dp(2));
            String speed = (r.offMs == 0) ? "Solid" : (r.onMs + "/" + r.offMs + "ms");
            String quadLbl = "A".equals(r.quad) ? "All" : ("Q" + r.quad);
            Button b = addColorBtn(row, r.label + " (" + quadLbl + ", " + speed + ")", r.color);
            b.setOnClickListener(v -> showRuleEditor(r));
        }
    }

    private void showAppPickerDialog() {
        Toast.makeText(this, "Loading apps...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
            List<String[]> items = new ArrayList<>();
            for (ResolveInfo ri : resolved) {
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                if (getPackageName().equals(ai.packageName)) continue;
                String lbl = ri.loadLabel(pm).toString();
                items.add(new String[]{lbl, ai.packageName});
            }
            Collections.sort(items, (a, b) -> a[0].compareToIgnoreCase(b[0]));
            String[] names = new String[items.size()];
            for (int i = 0; i < items.size(); i++) names[i] = items.get(i)[0];
            runOnUiThread(() -> new AlertDialog.Builder(this)
                    .setTitle("Select App")
                    .setItems(names, (d, which) -> {
                        String[] chosen = items.get(which);
                        Prefs.AppRule existing = Prefs.getAppRules(this).get(chosen[1]);
                        if (existing == null) {
                            existing = new Prefs.AppRule(chosen[1], chosen[0], "00FFFF", "A", 500, 1000);
                        }
                        showRuleEditor(existing);
                    })
                    .show());
        }).start();
    }

    private void showRuleEditor(Prefs.AppRule rule) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(12), dp(18), dp(8));

        final String[] colorHolder = {rule.color};
        final String[] quadHolder = {rule.quad};
        final int[] timingHolder = {rule.onMs, rule.offMs};

        Button btnCol = addColorBtn(box, "Color: #" + colorHolder[0], colorHolder[0]);
        btnCol.setOnClickListener(v -> showColorDialog("Rule Color", colorHolder[0], hex -> {
            colorHolder[0] = hex;
            updateColorBtn(btnCol, "Color: #" + hex, hex);
        }));

        String[] quads = {"A", "1", "2", "3", "4"};
        String[] quadLabels = {"Target: Full Ring (All)", "Target: Quadrant 1", "Target: Quadrant 2", "Target: Quadrant 3", "Target: Quadrant 4"};
        int qStart = 0;
        for (int i = 0; i < quads.length; i++) if (quads[i].equals(quadHolder[0])) qStart = i;
        final int[] qIdx = {qStart};
        Button btnQuad = addSmallBtn(box, quadLabels[qIdx[0]], null);
        btnQuad.setOnClickListener(v -> {
            qIdx[0] = (qIdx[0] + 1) % quads.length;
            quadHolder[0] = quads[qIdx[0]];
            btnQuad.setText(quadLabels[qIdx[0]]);
        });

        int[][] speeds = {{500, 1000}, {250, 250}, {1200, 1200}, {0, 0}};
        String[] speedLabels = {"Speed: Normal Pulse", "Speed: Fast Blink", "Speed: Slow Breathe", "Speed: Solid"};
        int sStart = 0;
        if (rule.offMs == 0) sStart = 3;
        else if (rule.onMs <= 300) sStart = 1;
        else if (rule.onMs >= 1000) sStart = 2;
        final int[] sIdx = {sStart};
        Button btnSpeed = addSmallBtn(box, speedLabels[sIdx[0]], null);
        btnSpeed.setOnClickListener(v -> {
            sIdx[0] = (sIdx[0] + 1) % speeds.length;
            timingHolder[0] = speeds[sIdx[0]][0];
            timingHolder[1] = speeds[sIdx[0]][1];
            btnSpeed.setText(speedLabels[sIdx[0]]);
        });

        new AlertDialog.Builder(this)
                .setTitle(rule.label)
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    Prefs.saveAppRule(this, new Prefs.AppRule(rule.pkg, rule.label, colorHolder[0], quadHolder[0], timingHolder[0], timingHolder[1]));
                    refreshRulesList();
                })
                .setNeutralButton("Test", (d, w) -> {
                    String cmd = BridgeClient.buildCmd(quadHolder[0], colorHolder[0], timingHolder[0], timingHolder[1], 0, Prefs.getBrightness(this));
                    SmartGlowController.setManualCommand(this, cmd);
                })
                .setNegativeButton("Delete", (d, w) -> {
                    Prefs.deleteAppRule(this, rule.pkg);
                    refreshRulesList();
                })
                .show();
    }

    private interface HexCallback { void onHex(String hex); }

    private void showColorDialog(String title, String currentHex, HexCallback cb) {
        String[] items = new String[PRESETS.length + 1];
        for (int i = 0; i < PRESETS.length; i++) items[i] = PRESETS[i][0] + " (#" + PRESETS[i][1] + ")";
        items[PRESETS.length] = "Custom Hex...";

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(items, (d, which) -> {
                    if (which < PRESETS.length) {
                        cb.onHex(PRESETS[which][1]);
                    } else {
                        EditText input = new EditText(this);
                        input.setText(currentHex);
                        input.setHint("RRGGBB e.g. 00FFFF");
                        new AlertDialog.Builder(this)
                                .setTitle("Enter 6-Digit Hex")
                                .setView(input)
                                .setPositiveButton("OK", (d2, w2) -> cb.onHex(Prefs.cleanHex(input.getText().toString(), currentHex)))
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                })
                .show();
    }

    private void showQuietDialog(Switch swQuiet) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(12), dp(18), dp(8));
        EditText etStart = new EditText(this);
        etStart.setInputType(InputType.TYPE_CLASS_NUMBER);
        etStart.setHint("Start hour (0-23)");
        etStart.setText(String.valueOf(Prefs.getQuietStart(this)));
        EditText etEnd = new EditText(this);
        etEnd.setInputType(InputType.TYPE_CLASS_NUMBER);
        etEnd.setHint("End hour (0-23)");
        etEnd.setText(String.valueOf(Prefs.getQuietEnd(this)));
        box.addView(etStart);
        box.addView(etEnd);

        new AlertDialog.Builder(this)
                .setTitle("Quiet Hours (24h)")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        Prefs.setQuietStart(this, Integer.parseInt(etStart.getText().toString().trim()));
                        Prefs.setQuietEnd(this, Integer.parseInt(etEnd.getText().toString().trim()));
                        swQuiet.setText("Quiet Hours (" + formatQuiet() + ")");
                        SmartGlowController.evaluate(this, true);
                    } catch (Exception ignored) {}
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showThresholdDialog(Switch swLow) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(Prefs.getLowBatThreshold(this)));
        new AlertDialog.Builder(this)
                .setTitle("Low Battery Threshold (5-50%)")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    try {
                        int v = Integer.parseInt(input.getText().toString().trim());
                        Prefs.setLowBatThreshold(this, v);
                        swLow.setText("Low Battery Alert (<=" + Prefs.getLowBatThreshold(this) + "%)");
                    } catch (Exception ignored) {}
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String formatQuiet() {
        return String.format("%02d:00-%02d:00", Prefs.getQuietStart(this), Prefs.getQuietEnd(this));
    }

    private LinearLayout makeCard(LinearLayout parent, String heading) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#1B1F2A"));
        bg.setCornerRadius(dp(12));
        card.setBackground(bg);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        parent.addView(card, lp);

        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextSize(15);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setTextColor(Color.parseColor("#38BDF8"));
        h.setPadding(0, 0, 0, dp(6));
        card.addView(h);
        return card;
    }

    private TextView makeInfoText(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTextColor(Color.parseColor("#D1D5DB"));
        tv.setPadding(0, dp(2), 0, dp(2));
        parent.addView(tv);
        return tv;
    }

    private Switch makeSwitch(LinearLayout parent, String label, boolean checked) {
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setTextColor(Color.WHITE);
        sw.setChecked(checked);
        sw.setPadding(0, dp(6), 0, dp(6));
        parent.addView(sw);
        return sw;
    }

    private LinearLayout makeRow(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, 0);
        parent.addView(row, lp);
        return row;
    }

    private Button addSmallBtn(LinearLayout row, String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(Color.WHITE);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#2B3245"));
        bg.setCornerRadius(dp(8));
        b.setBackground(bg);
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        row.addView(b, lp);
        if (l != null) b.setOnClickListener(l);
        return b;
    }

    private Button addColorBtn(LinearLayout row, String label, String hex) {
        Button b = addSmallBtn(row, label, null);
        updateColorBtn(b, label, hex);
        return b;
    }

    private void updateColorBtn(Button b, String label, String hex) {
        String clean = Prefs.cleanHex(hex, "00FFFF");
        int col = Color.parseColor("#" + clean);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#252B3B"));
        bg.setStroke(dp(2), col);
        bg.setCornerRadius(dp(8));
        b.setBackground(bg);
        b.setText(label);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
