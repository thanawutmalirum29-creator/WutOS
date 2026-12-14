package dev.wut.os;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Native theme tokens, controls and window insets shared with the System build. */
final class Ui {
    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    static final int MINT = 0xff81f2ce;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("wut", Context.MODE_PRIVATE);
    }

    static int dp(Context c, int value) {
        return Math.round(c.getResources().getDisplayMetrics().density * value);
    }

    static boolean dark(Context c) {
        int mode = prefs(c).getInt("theme", 0);
        return mode == 0 ? (c.getResources().getConfiguration().uiMode
            & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES : mode > 1;
    }

    static int bg(Context c) {
        if (prefs(c).getInt("theme", 0) == 3) return Color.BLACK;
        return dark(c) ? 0xff101420 : 0xfff2f5f8;
    }

    static int surface(Context c) { return dark(c) ? 0xff202735 : Color.WHITE; }
    static int ink(Context c) { return dark(c) ? 0xfff5f8ff : 0xff151c2f; }
    static int muted(Context c) { return dark(c) ? 0xffb9c6d4 : 0xff526071; }
    static int accent(Context c) {
        if (Build.VERSION.SDK_INT >= 31 && prefs(c).getBoolean("dynamic", false))
            return c.getColor(dark(c) ? android.R.color.system_accent1_200 : android.R.color.system_accent1_700);
        return dark(c) ? MINT : 0xff006555;
    }

    static GradientDrawable round(Context c, int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    static Drawable ripple(Context c, int color, int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x337c91ae),
                round(c, color, radius), round(c, Color.WHITE, radius));
    }

    static TextView text(Context c, CharSequence label, int sp, int color) {
        TextView v = new TextView(c);
        v.setText(label);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setIncludeFontPadding(true);
        return v;
    }

    static TextView button(Context c, CharSequence label, View.OnClickListener action) {
        TextView b = text(c, label, 16, accent(c));
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 52));
        b.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        b.setOnClickListener(action);
        b.setFocusable(true);
        b.setBackground(ripple(c, surface(c), 18));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.setMargins(0, dp(c, 4), 0, dp(c, 4));
        b.setLayoutParams(p);
        return b;
    }

    static ImageButton icon(Context c, int image, int label, int tint, int fill, View.OnClickListener action) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(image);
        b.setColorFilter(tint);
        b.setContentDescription(c.getString(label));
        b.setBackground(ripple(c, fill, 28));
        b.setPadding(0, 0, 0, 0);
        b.setMinimumHeight(dp(c, 48));
        b.setMinimumWidth(dp(c, 48));
        b.setOnClickListener(action);
        return b;
    }

    static LinearLayout column(Context c) {
        LinearLayout v = new LinearLayout(c);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    static LinearLayout page(Activity a, CharSequence title) {
        LinearLayout root = column(a);
        root.setBackgroundColor(bg(a));
        int gap = dp(a, 16);
        LinearLayout bar = new LinearLayout(a);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(gap / 2, gap / 2, gap, gap / 2);
        bar.addView(icon(a, R.drawable.ic_back, R.string.back, ink(a), 0, v -> a.finish()));
        TextView h = text(a, title, 23, ink(a));
        h.setPadding(gap / 2, 0, 0, 0);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        bar.addView(h, new LinearLayout.LayoutParams(0, WRAP, 1));
        if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
        bar.addView(icon(a, R.drawable.ic_home, R.string.nav_home, ink(a), 0, v -> Navigation.home(a)));
        if (!a.getClass().getName().equals("dev.wut.os.RecentsActivity")) {
            bar.addView(icon(a, R.drawable.ic_recents, R.string.recents_title, ink(a), 0,
                    v -> Navigation.recents(a)));
        }
        root.addView(bar, MATCH, WRAP);
        ScrollView scroll = new ScrollView(a);
        LinearLayout content = column(a);
        int side = Math.max(gap, dp(a, (a.getResources().getConfiguration().screenWidthDp - 640) / 2));
        content.setPadding(side, 0, side, 2 * gap);
        scroll.addView(content, MATCH, WRAP);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH, 0, 1));
        attach(a, root);
        return content;
    }

    static void attach(Activity a, View content) { attach(a, content, false); }

    static void attach(Activity a, View content, boolean overArt) {
        Window w = a.getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            int l = content.getPaddingLeft(), t = content.getPaddingTop();
            int r = content.getPaddingRight(), b = content.getPaddingBottom();
            content.setOnApplyWindowInsetsListener((v, wi) -> {
                android.graphics.Insets in = wi.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(l + in.left, t + in.top, r + in.right, b + in.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        a.setContentView(content);
        bars(a, overArt);
    }

    @SuppressWarnings("deprecation")
    static void bars(Activity a, boolean overArt) {
        Window w = a.getWindow();
        boolean light = !overArt && !dark(a);
        if (Build.VERSION.SDK_INT >= 30 && w.getInsetsController() != null) {
            int flags = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            w.getInsetsController().setSystemBarsAppearance(light ? flags : 0, flags);
        } else {
            w.getDecorView().setSystemUiVisibility(light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        }
        if (Build.VERSION.SDK_INT < 35) {
            int color = Build.VERSION.SDK_INT >= 30 ? Color.TRANSPARENT : overArt ? 0xff101627 : bg(a);
            w.setStatusBarColor(color);
            w.setNavigationBarColor(color);
        }
    }

    static Drawable wallpaper(Context c) { return wallpaper(c, prefs(c).getInt("wallpaper", 0)); }
    static Drawable wallpaper(Context c, int style) { return new Tide(style); }
}
