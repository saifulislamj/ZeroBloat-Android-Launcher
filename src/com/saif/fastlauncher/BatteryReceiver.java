package com.saif.fastlauncher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.BatteryManager;

class BatteryReceiver extends BroadcastReceiver {
    private final MainActivity ctx;
    BatteryReceiver(MainActivity c) { this.ctx = c; }

    @Override
    public void onReceive(Context c, Intent intent) {
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean charging = (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL);
        if (level >= 0 && scale > 0) {
            int pct = (level * 100) / scale;
            ctx.updateBattery(pct, charging);
        }
    }
}
