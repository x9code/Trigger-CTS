package dev.circle.trigger;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;
import static android.view.ViewGroup.LayoutParams.*;

public final class MainActivity extends SettingsPage {
    private boolean updating;
    private TextView count,last;
    private Chronometer serviceStatus;
    private Setting volumeRow,tileRow;
    private Switch volume,keepActive;
    private Button setup,addTile;
    private ImageView tileCheck;
    private Gesture back,shake;
    private final Runnable showStatus = this::refresh;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p,k) -> refresh();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        header();
        searchCard();

        LinearLayout shortcuts = section("Shortcuts");
        count = text("",13,muted,false);
        shortcuts.addView(count);
        tileRow = setting("Quick Settings",getString(R.string.tile_name) + " tile",R.drawable.grid,tint,accent);
        addTile = button("Add tile",accent,tint);
        addTile.setOnClickListener(v -> addTile());
        tileRow.addView(addTile);
        tileCheck = icon(R.drawable.check,green,4);
        tileRow.addView(tileCheck,dp(32),dp(32));
        tileRow.labels.setOnClickListener(v -> tileHelp());

        volumeRow = setting("Volume Down","Press twice quickly",R.drawable.volume,
                tone(0xffe6f1ff,0xff203758),tone(0xff205bbd,0xff9ec9ff));
        volume = shortcut(volumeRow,"down");
        setup = button("Set up",accent,tint);
        setup.setContentDescription("Set up Volume Down");
        setup.setOnClickListener(v -> accessHelp());
        volumeRow.addView(setup);
        volumeRow.labels.setOnClickListener(v -> accessHelp());

        back = new Gesture("Back tap","Tap the back twice","back","tapThreshold",R.drawable.tap,
                tone(0xffdbf6ef,0xff193f3b),green,Motion.TAP_LOW,Motion.TAP_MEDIUM,Motion.TAP_HIGH);
        shake = new Gesture("Shake","Move side to side","shake","shakeThreshold",R.drawable.shake,
                tone(0xffffede0,0xff482f2a),tone(0xffab4717,0xffffb481),
                Motion.SHAKE_LOW,Motion.SHAKE_MEDIUM,Motion.SHAKE_HIGH);

        LinearLayout background = section("Background");
        serviceStatus = new Chronometer(this);
        serviceStatus.setTextSize(13);
        serviceStatus.setIncludeFontPadding(false);
        background.addView(serviceStatus);
        Setting active = setting("Keep active","Run even with shortcuts off",R.drawable.power,
                tone(0xffe0f6ed,0xff193f3b),green);
        keepActive = shortcut(active,ShortcutService.KEEP_ACTIVE);
        active.labels.setOnClickListener(v -> keepActive.performClick());
        setting("Background settings",BackgroundSettings.isXiaomi() ?
                "Battery, autostart and alerts" : "Battery and notifications",
                R.drawable.sliders,tint,accent).link(v -> startActivity(new Intent(this,BackgroundActivity.class)));

        last = note("");
        last.setGravity(Gravity.CENTER);
        last.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    }

    private void header() {
        LinearLayout bar = row(page,0);
        bar.addView(icon(R.drawable.icon,0,0),dp(36),dp(36));
        TextView title = text("Trigger CTS",22,ink,true);
        title.setPadding(dp(11),0,dp(6),0);
        title.setAccessibilityHeading(true);
        boolean compact = getResources().getConfiguration().screenWidthDp
                / getResources().getConfiguration().fontScale < 315;
        if (compact) bar.addView(title,flex());
        else bar.addView(title);
        if (!compact && "preview".equals(BuildConfig.BUILD_TYPE)) {
            TextView badge = text("Preview",12,accent,true);
            badge.setPadding(dp(9),dp(4),dp(9),dp(4));
            badge.setBackground(shape(tint,10));
            bar.addView(badge);
        }
        if (!compact) bar.addView(new Space(this),flex());
        bar.addView(iconButton(R.drawable.info,"Help and privacy",v -> help()),dp(48),dp(48));
    }

    private void searchCard() {
        FrameLayout hero = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff302271,0xff533bc6,0xff775af2});
        bg.setCornerRadius(dp(24));
        hero.setBackground(bg);
        hero.setClipToOutline(true);
        page.addView(hero,params(14));
        int width = getResources().getConfiguration().screenWidthDp;
        boolean art = getResources().getConfiguration().fontScale <= 1.15f || width >= 490;
        int illustration = width < 360 ? 108 : width < 390 ? 122 : 142;
        if (art) {
            ImageView phone = icon(R.drawable.search_art,0,0);
            phone.setScaleType(ImageView.ScaleType.CENTER_CROP);
            hero.addView(phone,new FrameLayout.LayoutParams(dp(illustration),MATCH_PARENT,Gravity.END));
        }
        LinearLayout content = column();
        content.setPadding(dp(19),dp(17),dp(art ? illustration-4 : 18),dp(17));
        hero.addView(content,new FrameLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT,Gravity.CENTER_VERTICAL));
        content.addView(text("Circle to Search",width<360 ? 20 : 22,Color.WHITE,true));
        Button test = button("Try search",0xff302272,Color.WHITE);
        Drawable lens = getDrawable(R.drawable.magnify).mutate();
        lens.setTint(0xff443194);
        lens.setBounds(0,0,dp(18),dp(18));
        test.setCompoundDrawablesRelative(lens,null,null,null);
        test.setCompoundDrawablePadding(dp(8));
        test.setOnClickListener(v -> {
            String error = Shortcuts.fire(this,"Test button");
            if (error != null) Toast.makeText(this,error,Toast.LENGTH_LONG).show();
        });
        LinearLayout.LayoutParams size = params(13);
        size.width = WRAP_CONTENT;
        content.addView(test,size);
    }

    private Switch shortcut(Setting item,String key) {
        Switch toggle = toggle(item);
        toggle.setOnCheckedChangeListener((v,checked) -> {
            if (updating) return;
            prefs.edit().putBoolean(key,checked).apply();
            if ("down".equals(key) && VolumeService.connected != null) VolumeService.connected.configure();
            ShortcutService.sync(this);
        });
        return toggle;
    }

    private void linkLabel(Setting row,String label,boolean link) {
        row.detail.setText(label);
        row.detail.setTextColor(link ? accent : muted);
        Drawable caret = null;
        if (link) {
            caret = getDrawable(R.drawable.down).mutate();
            caret.setTint(accent);
            caret.setBounds(0,0,dp(16),dp(16));
        }
        row.detail.setCompoundDrawablePadding(dp(3));
        row.detail.setCompoundDrawablesRelative(null,null,caret,null);
    }

    private final class Gesture {
        final String title,hint,key,threshold;
        final int[] values;
        final String[] levels = {"Low","Medium","High"};
        final Switch toggle;
        final Setting item;
        final boolean supported;

        Gesture(String title,String hint,String key,String threshold,int icon,int bg,int fg,int... values) {
            this.title = title;
            this.hint = hint;
            this.key = key;
            this.threshold = threshold;
            this.values = values;
            item = setting(title,hint,icon,bg,fg);
            toggle = shortcut(item,key);
            supported = getPackageManager().hasSystemFeature(PackageManager.FEATURE_SENSOR_ACCELEROMETER);
            toggle.setEnabled(supported);
            if (supported) item.labels.setOnClickListener(v -> {
                if (toggle.isChecked()) sensitivity();
                else toggle.performClick();
            });
        }

        int selected() {
            int value = prefs.getInt(threshold,values[0]);
            for (int i=0;i<values.length;i++) if (values[i]==value) return i;
            return 0;
        }

        void update() {
            boolean on = supported && prefs.getBoolean(key,false);
            toggle.setChecked(on);
            linkLabel(item,on ? levels[selected()]+" sensitivity" : supported ? hint : "No motion sensor",on);
            item.labels.setContentDescription(on ? title+", change sensitivity, "+levels[selected()]
                    : title+", "+item.detail.getText());
        }

        void sensitivity() {
            LinearLayout intro = column();
            intro.setPadding(dp(24),dp(22),dp(24),dp(8));
            intro.addView(text(title+" sensitivity",20,ink,true));
            intro.addView(text(("back".equals(key) ? "Tap twice about a quarter second apart."
                    : "Shake side to side with two quick changes of direction.")
                    +" Raise sensitivity if the gesture is missed.",14,muted,false),params(8));
            dialog().setCustomTitle(intro)
                    .setSingleChoiceItems(levels,selected(),(d,i) -> {
                        prefs.edit().putInt(threshold,values[i]).apply();
                        ShortcutService.sync(MainActivity.this);
                        d.dismiss();
                    }).setNegativeButton("Cancel",null).show();
        }
    }

    private void refresh() {
        updating = true;
        keepActive.setChecked(ShortcutService.keepActive(prefs));
        if (ShortcutService.running) {
            serviceStatus.setBase(ShortcutService.startedAt);
            serviceStatus.setFormat(getString(R.string.service_running));
            serviceStatus.start();
        } else {
            serviceStatus.stop();
            serviceStatus.setText(R.string.service_stopped);
        }
        serviceStatus.setTextColor(ShortcutService.running ? green : muted);
        boolean connected = VolumeService.connected != null;
        boolean saved = prefs.getBoolean("down",false);
        volume.setVisibility(connected ? View.VISIBLE : View.GONE);
        setup.setVisibility(connected ? View.GONE : View.VISIBLE);
        volume.setChecked(connected && saved);
        linkLabel(volumeRow,connected ? "Manage access" : VolumeService.enabled(this)
                ? "Access disconnected" : saved ? "Accessibility is off" : "Press twice quickly",connected);
        back.update();
        shake.update();
        boolean added = prefs.getBoolean(SearchTile.ADDED,false);
        addTile.setVisibility(added ? View.GONE : View.VISIBLE);
        tileCheck.setVisibility(added ? View.VISIBLE : View.GONE);
        tileRow.detail.setText(added ? "Tile added" : getString(R.string.tile_name)+" tile");
        tileRow.detail.setTextColor(added ? green : muted);
        int active = (volume.isChecked()?1:0) + (back.toggle.isChecked()?1:0) +
                (shake.toggle.isChecked()?1:0) + (added?1:0);
        count.setText(active==0 ? "None enabled" : active+" enabled");
        long time = prefs.getLong("time",0);
        last.setText(time==0 ? "Use shortcuts while your phone is unlocked." :
                "Last request · "+DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(time))
                +"\n"+prefs.getString("last",""));
        updating = false;
    }

    @Override protected void onResume() {
        super.onResume();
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

    private void help() {
        dialog().setTitle("Help & privacy")
                .setMessage("Try search opens Google’s Circle to Search. If another assistant appears, check your default assistant and try the usual long press first.\n\n"
                        +"Enable a gesture, then tap its sensitivity to adjust it. With Accessibility connected, repeat a shortcut to close search.\n\n"
                        +"For payment apps, go to Volume Down → Manage access to turn off Accessibility.\n\n"
                        +"Your settings and last request stay on this device. The app has no network permission. Google handles the search.\n\n"
                        +getString(R.string.app_name)+" · "+BuildConfig.VERSION_NAME)
                .setPositiveButton("Done",null).show();
    }

    private void tileHelp() {
        String name = getString(R.string.tile_name);
        dialog().setTitle("Quick Settings")
                .setMessage("Swipe down from the top of the screen and tap "+name+" to search. If the tile is missing, edit Quick Settings and drag "+name+" into the active tiles.")
                .setPositiveButton("Got it",null).show();
    }

    private void addTile() {
        if (Build.VERSION.SDK_INT < 33) { tileHelp(); return; }
        try {
            getSystemService(StatusBarManager.class).requestAddTileService(
                    new ComponentName(this,SearchTile.class),getString(R.string.tile_name),
                    Icon.createWithResource(this,R.drawable.search),getMainExecutor(),result -> {
                        if (result==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                                result==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED)
                            prefs.edit().putBoolean(SearchTile.ADDED,true).apply();
                        else if (result!=StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED
                                && !isFinishing() && !isDestroyed()) tileHelp();
                    });
        } catch (RuntimeException unavailable) { tileHelp(); }
    }

    private void accessHelp() {
        if (VolumeService.connected != null) {
            dialog().setTitle("Volume Down")
                    .setMessage("Press twice within 350 ms to search. A single press lowers the volume after that delay.\n\nAccessibility stays on when you turn off this shortcut. Some payment apps require you to turn off access too. This pauses Volume Down and repeat-to-close until you enable access again.")
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton("Turn off access for payments",(d,i) -> {
                        VolumeService service = VolumeService.connected;
                        if (service == null) { refresh(); return; }
                        try {
                            service.disableSelf();
                            setup.postDelayed(checkAccess,1200);
                        } catch (RuntimeException unavailable) { settings(); }
                    }).show();
            return;
        }
        dialog().setTitle("Set up Volume Down")
                .setMessage("1. Open Accessibility and select “"+getString(R.string.access_name)+"”. It may be under Downloaded apps.\n\n2. Allow access, then return here and turn on Volume Down.\n\nThis service detects double presses and checks which window is open to dismiss search. It cannot read screen text and does not save keystrokes.")
                .setPositiveButton("Open settings",(d,i) -> settings())
                .setNegativeButton("Cancel",null).show();
    }

    private final Runnable checkAccess = () -> {
        refresh();
        if (VolumeService.enabled(this)) settings();
        else Toast.makeText(this,"Accessibility is off",Toast.LENGTH_SHORT).show();
    };

    private void settings() {
        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this,"Find "+getString(R.string.access_name)+" in Accessibility settings.",Toast.LENGTH_LONG).show();
        }
    }
}
