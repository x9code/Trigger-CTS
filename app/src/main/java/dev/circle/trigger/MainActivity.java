package dev.circle.trigger;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;
import static android.view.ViewGroup.LayoutParams.*;

public final class MainActivity extends Activity {
    private SharedPreferences prefs;
    private boolean dark, updating;
    private int paper, card, ink, muted, accent, tint, divider;
    private LinearLayout page, group, tapControl, shakeControl;
    private TextView count, last, volumeStatus, tileStatus, setup;
    private Switch back, shake, volume, keepActive;
    private Chronometer serviceStatus;
    private TextView recoveryStatus, notificationSetup, battery;
    private final Runnable showStatus = this::refresh;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p,k) -> refresh();
    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private int tone(int day,int night) { return dark ? night : day; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = Shortcuts.prefs(this);
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        paper=tone(0xfff4f5fb,0xff101019);
        card=tone(Color.WHITE,0xff1d1e2a);
        ink=tone(0xff17182e,0xfff6f6ff);
        muted=tone(0xff60637b,0xffb6bad0);
        accent=tone(0xff503add,0xffbdb3ff);
        tint=tone(0xffefedff,0xff322c54);
        divider=tone(0xffe8e9f2,0xff333447);
        getWindow().setStatusBarColor(paper);
        getWindow().setNavigationBarColor(paper);
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0 :
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(paper);
        scroll.setFitsSystemWindows(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int width = getResources().getConfiguration().screenWidthDp;
        int inset = dp(Math.max(width < 360 ? 14 : 20,(width-560)/2));
        page.setPadding(inset,dp(10),inset,dp(30));
        scroll.addView(page);
        setContentView(scroll);

        LinearLayout header = row(page,0);
        header.addView(icon(R.drawable.icon,0,0),dp(38),dp(38));
        LinearLayout identity = new LinearLayout(this);
        identity.setOrientation(LinearLayout.VERTICAL);
        identity.setPadding(dp(11),0,0,0);
        identity.addView(text("Trigger CTS",23,ink,true));
        String version = "v" + BuildConfig.VERSION_NAME + (BuildConfig.DEBUG ? " · Local build" : "");
        identity.addView(text(version,13,muted,false));
        header.addView(identity,flex());
        ImageView info = icon(R.drawable.info,muted,12);
        info.setContentDescription("Help and privacy");
        info.setBackground(ripple(card,24));
        info.setOnClickListener(v -> help());
        header.addView(info,dp(48),dp(48));

        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(shape(0xff302774,26));
        hero.setClipToOutline(true);
        page.addView(hero,params(16));
        hero.addView(new Orbit(this),MATCH_PARENT,MATCH_PARENT);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20),dp(18),dp(16),dp(18));
        hero.addView(content, MATCH_PARENT,WRAP_CONTENT);
        TextView caption = text("CIRCLE TO SEARCH",11,0xffe1deff,true);
        caption.setLetterSpacing(.12f);
        content.addView(caption);
        count = text("",24,Color.WHITE,true);
        content.addView(count,params(3));
        TextView test = action("Test trigger",0xff292342,0xffffeb94);
        Drawable glass = getDrawable(R.drawable.magnify).mutate();
        glass.setTint(0xff292342);
        glass.setBounds(0,0,dp(19),dp(19));
        test.setCompoundDrawables(glass,null,null,null);
        test.setCompoundDrawablePadding(dp(7));
        test.setOnClickListener(v -> {
            String error = Shortcuts.fire(this,"Test button");
            if (error != null) Toast.makeText(this,error,Toast.LENGTH_LONG).show();
        });
        LinearLayout.LayoutParams small = params(14);
        small.width=WRAP_CONTENT;
        content.addView(test,small);

        page.addView(text("Shortcuts",19,ink,true),params(20));
        group = panel();
        volume = option("Volume Down","down",R.drawable.volume,tint,accent);
        volumeStatus = description("");
        setup = action("Accessibility settings",accent,tint);
        setup.setOnClickListener(v -> {
            if (VolumeService.connected == null) settings();
            else confirmDisableAccess();
        });
        group.addView(setup,params(8));
        line();
        back = option("Back tap","back",R.drawable.tap,tone(0xffdcf8ef,0xff183f3b),tone(0xff00765b,0xff77e7c7));
        description("Tap the back twice, about ¼ second apart.");
        tapControl = selector("tapThreshold",Motion.TAP_LOW,Motion.TAP_MEDIUM,Motion.TAP_HIGH);
        line();
        shake = option("Shake","shake",R.drawable.shake,tone(0xffffede2,0xff452d29),tone(0xffb64818,0xffffad80));
        description("Move side to side, reversing twice.");
        shakeControl = selector("shakeThreshold",Motion.SHAKE_LOW,Motion.SHAKE_MEDIUM,Motion.SHAKE_HIGH);
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_SENSOR_ACCELEROMETER)) {
            back.setEnabled(false);
            shake.setEnabled(false);
            description("Motion shortcuts need an accelerometer.");
        }
        group.setPadding(dp(16),dp(8),dp(16),dp(16));

        group = panel();
        LinearLayout tile = row(group,0);
        badge(tile,R.drawable.grid,tint,accent);
        tile.addView(text("Quick Settings",17,ink,true),flex());
        if (Build.VERSION.SDK_INT >= 33) {
            TextView add = action("Add tile",accent,tint);
            add.setOnClickListener(v -> addTile(tileStatus));
            tile.addView(add);
        }
        tileStatus = description("Use the Circle Search tile from any app.");
        group = panel();
        keepActive = option("Keep active",ShortcutService.KEEP_ACTIVE,R.drawable.power,tint,accent);
        serviceStatus = new Chronometer(this);
        serviceStatus.setTextSize(14);
        group.addView(serviceStatus,params(2));
        description("Start automatically after reboot and app updates, even with all shortcuts off. Unlock once after restarting your phone.");
        recoveryStatus = description("");
        if (Build.VERSION.SDK_INT >= 30) {
            String exit = BackgroundSettings.lastExitLabel(this);
            if (exit != null) description(exit);
        }
        if (BackgroundSettings.isXiaomi()) {
            description("In App settings, choose Battery saver → No restrictions. Allow Trigger CTS in Background autostart and lock it in Recents if available.");
            TextView autostart = action("Background autostart",accent,tint);
            autostart.setOnClickListener(v -> BackgroundSettings.autostart(this));
            group.addView(autostart,params(8));
        }
        notificationSetup = action("Show service notification",accent,tint);
        notificationSetup.setOnClickListener(v -> BackgroundSettings.notifications(this));
        group.addView(notificationSetup,params(8));
        battery = action("Battery optimization",accent,tint);
        battery.setOnClickListener(v -> BackgroundSettings.battery(this));
        group.addView(battery,params(8));
        TextView appSettings = action("App settings",accent,tint);
        appSettings.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package",getPackageName(),null)));
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                Toast.makeText(this,"Find Trigger CTS under Settings → Apps.",Toast.LENGTH_LONG).show();
            }
        });
        group.addView(appSettings,params(8));

        last = text("",14,muted,false);
        last.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.addView(last,params(15));
    }

    private void help() {
        new AlertDialog.Builder(this,dark ? AlertDialog.THEME_DEVICE_DEFAULT_DARK : AlertDialog.THEME_DEVICE_DEFAULT_LIGHT)
                .setTitle("Using Trigger CTS")
                .setMessage("Try Test trigger first. If Google opens the assistant instead, check that Circle to Search works with a long press and Google is your default assistant.\n\nWith the Trigger CTS Accessibility service enabled, repeat the same shortcut to close the Google search overlay. Wait about a second before repeating a motion. The service checks window identity during search and filters Volume Down when enabled. A single press waits 350 ms. No screen contents or keystrokes are saved.\n\nMotion detection uses battery while unlocked. Start on Low and increase sensitivity only if needed. Enabled shortcuts use a foreground service after you close the app. To stop the service, turn off Keep active and all three shortcuts.\n\nThe most recent request and time stay on this device. No network access is required by Trigger CTS.")
                .setPositiveButton("Got it",null).show();
    }

    private void confirmDisableAccess() {
        new AlertDialog.Builder(this,dark ? AlertDialog.THEME_DEVICE_DEFAULT_DARK : AlertDialog.THEME_DEVICE_DEFAULT_LIGHT)
                .setTitle("Turn off Trigger CTS Accessibility?")
                .setMessage("Some payment apps require this. Volume Down and repeat-to-close will pause. Your tile, motion shortcuts and Keep active settings will stay unchanged.\n\nTo restore access later, turn Trigger CTS back on in Android Accessibility settings.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Turn off",(dialog,which) -> {
                    VolumeService service = VolumeService.connected;
                    if (service == null) { refresh(); return; }
                    try {
                        service.disableSelf();
                        setup.postDelayed(checkAccess,1200);
                    } catch (RuntimeException unavailable) {
                        settings();
                    }
                }).show();
    }

    private final Runnable checkAccess = () -> {
        refresh();
        if (VolumeService.enabled(this)) {
            Toast.makeText(this,"Check Trigger CTS in Accessibility settings.",Toast.LENGTH_LONG).show();
            settings();
        }
    };

    private void settings() {
        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        catch (ActivityNotFoundException e) {
            volumeStatus.setText("Find Trigger CTS in Accessibility settings.");
        }
    }

    private Switch option(String title, String key, int resource, int bg, int fg) {
        LinearLayout strip = row(group,0);
        badge(strip,resource,bg,fg);
        Switch item = new Switch(this);
        item.setText(title);
        item.setTextSize(17);
        item.setTextColor(ink);
        item.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        item.setMinHeight(dp(48));
        item.setSwitchPadding(dp(6));
        int[][] states={{android.R.attr.state_checked},{}};
        item.setTrackDrawable(shape(0xff999999,18));
        item.setTrackTintList(new ColorStateList(states,new int[]{tone(0xffbdb6ff,0xff6955da),tone(0xffd3d5e2,0xff57596d)}));
        item.setThumbTintList(new ColorStateList(states,new int[]{tone(0xff5138dc,0xffedeaff),Color.WHITE}));
        item.setOnCheckedChangeListener((v,checked) -> {
            if (updating) return;
            prefs.edit().putBoolean(key,checked).apply();
            if ("down".equals(key)) {
                if (VolumeService.connected != null) VolumeService.connected.configure();
            }
            ShortcutService.sync(this);
            refresh();
        });
        strip.addView(item,flex());
        return item;
    }

    private LinearLayout selector(String key,int... values) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        group.addView(box,params(10));
        box.addView(text("Sensitivity",13,muted,true));
        LinearLayout bar=row(box,5);
        bar.setPadding(dp(3),dp(3),dp(3),dp(3));
        bar.setBackground(shape(paper,16));
        String[] levels={"Low","Medium","High"};
        for (int i=0;i<3;i++) {
            int value=values[i];
            TextView b=action(levels[i],muted,Color.TRANSPARENT);
            b.setPadding(0,dp(4),0,dp(4));
            b.setMinHeight(dp(42));
            b.setTag(value);
            b.setContentDescription((key.equals("tapThreshold") ? "Back tap" : "Shake") + " sensitivity, " + levels[i]);
            b.setOnClickListener(v -> {
                prefs.edit().putInt(key,value).apply();
                ShortcutService.sync(this);
            });
            bar.addView(b,flex());
        }
        return box;
    }

    private void select(LinearLayout box,boolean enabled,int value) {
        box.setVisibility(enabled ? View.VISIBLE : View.GONE);
        LinearLayout bar=(LinearLayout)box.getChildAt(1);
        for (int i=0;i<bar.getChildCount();i++) {
            TextView b=(TextView)bar.getChildAt(i);
            boolean active=(int)b.getTag()==value;
            b.setSelected(active);
            b.setBackground(ripple(active ? 0xff5944dc : Color.TRANSPARENT,13));
            b.setTextColor(active ? Color.WHITE : muted);
        }
    }

    private void refresh() {
        updating=true;
        keepActive.setChecked(ShortcutService.keepActive(prefs));
        recoveryStatus.setVisibility(keepActive.isChecked() ? View.VISIBLE : View.GONE);
        battery.setVisibility(keepActive.isChecked() && Build.VERSION.SDK_INT >= 31
                && !getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())
                ? View.VISIBLE : View.GONE);
        if (ShortcutService.running) {
            serviceStatus.setBase(ShortcutService.startedAt);
            serviceStatus.setFormat("Background service running · %s");
            serviceStatus.start();
        } else {
            serviceStatus.stop();
            serviceStatus.setText(R.string.service_stopped);
        }
        serviceStatus.setTextColor(ShortcutService.running ? tone(0xff00765b,0xff77e7c7) : muted);
        boolean connected=VolumeService.connected!=null;
        volume.setEnabled(connected);
        volume.setChecked(connected && prefs.getBoolean("down",false));
        volumeStatus.setText(connected ? "Press twice within 350 ms. Accessibility is on even if this switch is off." :
                VolumeService.enabled(this) ? "Accessibility is enabled but not connected. Check Android settings." :
                prefs.getBoolean("down",false) ?
                "Accessibility is off. Turn Trigger CTS back on in Accessibility to resume your saved Volume Down shortcut." :
                "Accessibility is off. Enable it for Volume Down and repeat-to-close.");
        setup.setText(connected ? "Turn off access for payments" : "Accessibility settings");
        back.setChecked(prefs.getBoolean("back",false));
        shake.setChecked(prefs.getBoolean("shake",false));
        select(tapControl,back.isChecked(),prefs.getInt("tapThreshold",Motion.TAP_LOW));
        select(shakeControl,shake.isChecked(),prefs.getInt("shakeThreshold",Motion.SHAKE_LOW));
        int active=(connected && volume.isChecked()?1:0)+(back.isChecked()?1:0)+(shake.isChecked()?1:0);
        count.setText(active==0 ? "Try a shortcut" : active==1 ? "1 shortcut on" : active+" shortcuts on");
        long time=prefs.getLong("time",0);
        last.setText(time==0 ? "Shortcuts work while your phone is unlocked." :
                "Last request  ·  "+DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(time))
                +"\n"+prefs.getString("last",""));
        updating=false;
    }

    @Override protected void onResume() {
        super.onResume();
        notificationSetup.setVisibility(getSystemService(NotificationManager.class).areNotificationsEnabled()
                ? View.GONE : View.VISIBLE);
        recoveryStatus.setText(BackgroundSettings.recoveryLabel(this));
        prefs.registerOnSharedPreferenceChangeListener(listener);
        ShortcutService.statusListener = showStatus;
        VolumeService.statusListener = showStatus;
        ShortcutService.sync(this);
        refresh();
        last.postDelayed(showStatus,700);
    }

    @Override protected void onPause() {
        serviceStatus.stop();
        if (ShortcutService.statusListener == showStatus) ShortcutService.statusListener = null;
        if (VolumeService.statusListener == showStatus) VolumeService.statusListener = null;
        setup.removeCallbacks(checkAccess);
        last.removeCallbacks(showStatus);
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
        super.onPause();
    }

    @android.annotation.TargetApi(33)
    private void addTile(TextView status) {
        try {
            getSystemService(StatusBarManager.class).requestAddTileService(
                new ComponentName(this, SearchTile.class), "Circle Search",
                Icon.createWithResource(this, R.drawable.search), getMainExecutor(), result -> {
                    if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                        result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED)
                        status.setText("Circle Search is in Quick Settings. Open another app and tap the tile to try it.");
                    else status.setText("Tile not added. Edit Quick Settings to add Circle Search manually.");
                });
        } catch (RuntimeException unavailable) {
            status.setText("Edit Quick Settings to add Circle Search manually.");
        }
    }

    private LinearLayout panel() {
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16),dp(12),dp(16),dp(16));
        box.setBackground(shape(card,24));
        page.addView(box,params(12));
        return box;
    }

    private LinearLayout row(LinearLayout parent,int top) {
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row,params(top));
        return row;
    }

    private void line() {
        View v=new View(this);
        v.setBackgroundColor(divider);
        LinearLayout.LayoutParams p=params(15);
        p.height=dp(1);
        p.bottomMargin=dp(9);
        group.addView(v,p);
    }

    private ImageView icon(int resource,int color,int inset) {
        ImageView v=new ImageView(this);
        v.setImageResource(resource);
        if (color!=0) v.setColorFilter(color);
        int n=dp(inset);
        v.setPadding(n,n,n,n);
        return v;
    }

    private void badge(LinearLayout row,int resource,int bg,int fg) {
        ImageView image=icon(resource,fg,8);
        image.setBackground(shape(bg,13));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(36),dp(36));
        p.setMarginEnd(dp(12));
        row.addView(image,p);
    }

    private TextView description(String s) {
        TextView v=text(s,14,muted,false);
        group.addView(v,params(2));
        return v;
    }

    private TextView text(String s,int size,int color,boolean strong) {
        TextView t=new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(size);
        if (strong) t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return t;
    }

    private TextView action(String s,int fg,int bg) {
        Button b=new Button(this);
        b.setStateListAnimator(null);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setText(s);
        b.setTextSize(14);
        b.setTextColor(fg);
        b.setMinHeight(dp(48));
        b.setPadding(dp(14),dp(6),dp(14),dp(6));
        b.setBackground(ripple(bg,24));
        return b;
    }

    private LinearLayout.LayoutParams flex() {
        return new LinearLayout.LayoutParams(0,WRAP_CONTENT,1);
    }

    private LinearLayout.LayoutParams params(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT);
        p.topMargin=dp(top);
        return p;
    }

    private GradientDrawable shape(int color,int radius) {
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private Drawable ripple(int color,int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x336e62ff),shape(color,radius),shape(Color.WHITE,radius));
    }

    private final class Orbit extends View {
        private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Drawable mark=getDrawable(R.drawable.mark);
        Orbit(Context c) { super(c); }

        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
            if (w>0) pen.setShader(new LinearGradient(0,0,w,h,0xff312574,0xff6345e9,Shader.TileMode.CLAMP));
        }

        @Override protected void onDraw(Canvas c) {
            c.drawPaint(pen);
            if (getWidth()<dp(310) || getResources().getConfiguration().fontScale>1.15f) return;
            int x=getWidth()-dp(65), y=getHeight()/2;
            Paint rings=new Paint(Paint.ANTI_ALIAS_FLAG);
            rings.setStyle(Paint.Style.STROKE);
            rings.setStrokeWidth(dp(1));
            for (int n=0;n<5;n++) {
                rings.setColor(Color.argb(72-n*12,227,225,255));
                c.drawCircle(x,y,dp(44+15*n),rings);
            }
            int r=dp(66);
            mark.setBounds(x-r,y-r,x+r,y+r);
            mark.draw(c);
        }
    }
}
