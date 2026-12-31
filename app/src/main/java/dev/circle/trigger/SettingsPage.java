package dev.circle.trigger;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import static android.view.ViewGroup.LayoutParams.*;

abstract class SettingsPage extends Activity {
    SharedPreferences prefs;
    boolean dark;
    int paper,card,ink,muted,accent,tint,divider,green;
    LinearLayout page;
    private LinearLayout panel;
    private boolean stackHeadings,hideRowIcons;
    private final Typeface medium = Typeface.create("sans-serif-medium",Typeface.NORMAL);

    int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    int tone(int day,int night) { return dark ? night : day; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = Shortcuts.prefs(this);
        Configuration config = getResources().getConfiguration();
        dark = (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        paper = tone(0xfff5f6fb,0xff11121a);
        card = tone(Color.WHITE,0xff1e202c);
        ink = tone(0xff191930,0xfff7f6ff);
        muted = tone(0xff606479,0xffb8bbcf);
        accent = tone(0xff503ad3,0xffc4bbff);
        tint = tone(0xffeeebff,0xff353052);
        divider = tone(0xffe9eaf2,0xff343642);
        green = tone(0xff087557,0xff74dfc0);
        getWindow().setStatusBarColor(paper);
        getWindow().setNavigationBarColor(paper);
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0 :
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(paper);
        scroll.setFitsSystemWindows(true);
        scroll.setId(R.id.settings_scroll);
        page = column();
        page.setBackgroundColor(paper);
        int width = config.screenWidthDp;
        float textWidth = width / config.fontScale;
        stackHeadings = textWidth < 280;
        hideRowIcons = textWidth < 205;
        int inset = dp(Math.max(width < 360 ? 12 : 18,(width-560)/2));
        page.setPadding(inset,dp(10),inset,dp(24));
        scroll.addView(page);
        setContentView(scroll);
    }

    LinearLayout column() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    LinearLayout row(LinearLayout parent,int top) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row,params(top));
        return row;
    }

    LinearLayout heading(String title) {
        LinearLayout line = row(page,20);
        line.setPadding(dp(4),0,dp(4),0);
        TextView heading = text(title,18,ink,true);
        heading.setAccessibilityHeading(true);
        if (stackHeadings) {
            line.setOrientation(LinearLayout.VERTICAL);
            line.addView(heading,params(0));
        } else line.addView(heading,flex());
        return line;
    }

    LinearLayout section(String title) {
        LinearLayout line = heading(title);
        panel = column();
        panel.setBackground(shape(card,22));
        panel.setClipToOutline(true);
        page.addView(panel,params(10));
        return line;
    }

    final class Setting extends LinearLayout {
        final LinearLayout labels;
        final TextView title,detail;
        Setting(String name,String description,int icon,int bg,int fg) {
            super(SettingsPage.this);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(14),dp(9),dp(12),dp(9));
            setMinimumHeight(dp(72));
            if (!hideRowIcons) {
                ImageView image = icon(icon,fg,9);
                image.setBackground(shape(bg,14));
                LayoutParams size = new LayoutParams(dp(40),dp(40));
                size.setMarginEnd(dp(12));
                addView(image,size);
            }
            labels = column();
            labels.setGravity(Gravity.CENTER_VERTICAL);
            labels.setMinimumHeight(dp(48));
            labels.setPadding(0,0,dp(6),0);
            addView(labels,flex());
            title = text(name,16,ink,true);
            labels.addView(title);
            detail = text(description,13,muted,false);
            detail.setLineSpacing(dp(1),1);
            labels.addView(detail,params(2));
        }

        void link(OnClickListener action) {
            setBackground(ripple(Color.TRANSPARENT,0));
            setFocusable(true);
            setOnClickListener(action);
            addView(icon(R.drawable.chevron,muted,2),dp(22),dp(22));
        }
    }

    Setting setting(String title,String desc,int icon,int bg,int fg) {
        if (panel.getChildCount()>0) {
            View rule = new View(this);
            rule.setBackgroundColor(divider);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT,dp(1));
            p.setMarginStart(dp(hideRowIcons ? 14 : 66));
            p.setMarginEnd(dp(16));
            panel.addView(rule,p);
        }
        Setting item = new Setting(title,desc,icon,bg,fg);
        panel.addView(item,params(0));
        return item;
    }

    RadioGroup actionPicker() {
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(hideRowIcons ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        group.setBackground(shape(tint,16));
        group.setPadding(dp(3),dp(3),dp(3),dp(3));
        LinearLayout.LayoutParams size = params(0);
        size.setMargins(dp(14),0,dp(14),dp(8));
        panel.addView(group,size);
        return group;
    }

    RadioButton actionOption(RadioGroup group,String gesture,String label) {
        RadioButton option = new RadioButton(this);
        option.setId(View.generateViewId());
        option.setButtonDrawable(null);
        option.setText(label);
        option.setContentDescription(gesture+" action, "+label);
        option.setTypeface(medium);
        option.setTextSize(14);
        option.setMinHeight(dp(48));
        option.setGravity(Gravity.CENTER);
        option.setPadding(dp(3),0,dp(3),0);
        int[][] states = {{android.R.attr.state_checked},{}};
        option.setTextColor(new ColorStateList(states,new int[]{tone(Color.WHITE,0xff251958),ink}));
        android.graphics.drawable.StateListDrawable backgrounds = new android.graphics.drawable.StateListDrawable();
        backgrounds.addState(states[0],ripple(tone(0xff5942e3,0xffaa9bff),13));
        backgrounds.addState(states[1],ripple(Color.TRANSPARENT,13));
        option.setBackground(backgrounds);
        group.addView(option,hideRowIcons ? new RadioGroup.LayoutParams(MATCH_PARENT,WRAP_CONTENT)
                : new RadioGroup.LayoutParams(0,WRAP_CONTENT,1));
        return option;
    }

    LinearLayout sensitivityRow(SeekBar slider,TextView value) {
        slider.setSplitTrack(false);
        slider.setProgressDrawable(getDrawable(R.drawable.sensitivity_track));
        slider.setProgressTintList(ColorStateList.valueOf(accent));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(tone(0xffe1dff4,0xff46445e)));
        GradientDrawable thumb = shape(accent,12);
        thumb.setSize(dp(20),dp(20));
        slider.setThumb(thumb);
        slider.setThumbTintList(ColorStateList.valueOf(accent));
        slider.setPadding(dp(17),dp(21),dp(17),dp(21));
        value.setGravity(Gravity.CENTER);
        value.setMinWidth(Math.round(value.getPaint().measureText("100%"))+dp(14));
        value.setPadding(dp(6),dp(4),dp(6),dp(4));
        value.setBackground(shape(tint,9));
        value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        LinearLayout controls = row(panel,stackHeadings ? 0 : -8);
        controls.setPadding(dp(16),0,dp(16),dp(4));
        TextView label = text("Sensitivity",13,muted,false);
        if (stackHeadings) {
            // At large font sizes, keep the full width available for dragging.
            controls.setOrientation(LinearLayout.VERTICAL);
            LinearLayout labels = row(controls,0);
            labels.addView(label,flex());
            labels.addView(value);
            controls.addView(slider,MATCH_PARENT,dp(48));
        } else {
            controls.addView(label);
            controls.addView(slider,new LinearLayout.LayoutParams(0,dp(48),1));
            controls.addView(value);
        }
        return controls;
    }

    Switch toggle(Setting item) {
        Switch toggle = new Switch(this);
        toggle.setContentDescription(item.title.getText());
        toggle.setMinHeight(dp(48));
        toggle.setSwitchMinWidth(dp(48));
        toggle.setShowText(false);
        int[][] states = {{android.R.attr.state_checked},{}};
        toggle.setSplitTrack(false);
        toggle.setTrackDrawable(getDrawable(R.drawable.switch_track));
        toggle.setTrackTintList(new ColorStateList(states,new int[]{tone(0xff5942e3,0xffaa9bff),tone(0xff999fb2,0xff64677c)}));
        LayerDrawable thumb = new LayerDrawable(new Drawable[]{shape(Color.WHITE,16)});
        thumb.setLayerSize(0,dp(20),dp(20));
        thumb.setLayerGravity(0,Gravity.CENTER);
        toggle.setThumbDrawable(thumb);
        toggle.setThumbTintList(new ColorStateList(states,new int[]{tone(Color.WHITE,0xff26195a),Color.WHITE}));
        item.addView(toggle,WRAP_CONTENT,WRAP_CONTENT);
        return toggle;
    }

    TextView text(String s,int size,int color,boolean strong) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (strong) t.setTypeface(medium);
        return t;
    }

    TextView note(String s) {
        TextView t = text(s,13,muted,false);
        t.setLineSpacing(dp(2),1);
        t.setPadding(dp(5),0,dp(5),0);
        page.addView(t,params(12));
        return t;
    }

    Button button(String title,int color,int bg) {
        Button b = new Button(this);
        b.setStateListAnimator(null);
        b.setAllCaps(false);
        b.setMinimumWidth(0);
        b.setMinWidth(0);
        b.setText(title);
        b.setTextSize(14);
        b.setTypeface(medium);
        b.setTextColor(color);
        b.setMinHeight(dp(48));
        b.setPadding(dp(14),dp(6),dp(14),dp(6));
        b.setBackground(ripple(bg,24));
        return b;
    }

    ImageView icon(int res,int color,int padding) {
        ImageView image = new ImageView(this);
        image.setImageResource(res);
        if (color!=0) image.setImageTintList(ColorStateList.valueOf(color));
        int n=dp(padding);
        image.setPadding(n,n,n,n);
        return image;
    }

    ImageView iconButton(int res,String label,View.OnClickListener action) {
        ImageView image = icon(res,ink,12);
        image.setContentDescription(label);
        image.setBackground(ripple(card,24));
        image.setFocusable(true);
        image.setOnClickListener(action);
        return image;
    }

    AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this,dark ? AlertDialog.THEME_DEVICE_DEFAULT_DARK
                : AlertDialog.THEME_DEVICE_DEFAULT_LIGHT);
    }

    LinearLayout.LayoutParams flex() { return new LinearLayout.LayoutParams(0,WRAP_CONTENT,1); }
    LinearLayout.LayoutParams params(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT);
        p.topMargin = dp(top);
        return p;
    }

    GradientDrawable shape(int color,int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    Drawable ripple(int color,int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x336e62ff),shape(color,radius),shape(Color.WHITE,radius));
    }
}
