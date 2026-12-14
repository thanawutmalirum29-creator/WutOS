package dev.wut.os;

import static dev.wut.os.LockSettingsActivity.Choice;
import static dev.wut.os.LockSettingsActivity.Toggle;

import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** One foreground view hierarchy, even through rapid sleep / wake reversals. */
final class LockPreview extends FrameLayout {
    private final LockActivity host;
    private final View wallpaper;
    private final LinearLayout face, actions, resting;
    private final TextView title, clock, date, status, sample, notice, restNotice;
    private final Button authenticate;
    private final ImageView sampleIcon;
    private final GestureDetector taps;
    private final Rect hit = new Rect();
    private final java.text.DateFormat clockFormat, dateFormat;
    private final int size, color;
    private static final int SOFT_WHITE = 0xffe7ecf0;
    private static final int SURFACE = 0xb0222330;
    private static final int MINT = 0xffbcf7e2;

    LockPreview(LockActivity activity) {
        super(activity);
        host = activity;
        setBackgroundColor(Color.BLACK);
        wallpaper = new View(host);
        int choice = Choice.WALLPAPER.value(host);
        wallpaper.setBackground(choice == 0 ? Ui.wallpaper(host) : Ui.wallpaper(host, choice - 1));
        wallpaper.setAlpha(0f);
        addView(wallpaper);

        ScrollView scroll = new ScrollView(host);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        // The brightest wallpaper crest can sit under the date on a wide display.
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x45000000, 0x7d000000, 0x25000000}));
        addView(scroll);
        LinearLayout column = Ui.column(host);
        column.setClipToPadding(false);
        int width = getResources().getConfiguration().screenWidthDp;
        int side = dp(Math.max(20, (width - 540) / 2));
        column.setPadding(side, dp(12), side, dp(16));
        scroll.addView(column, new FrameLayout.LayoutParams(-1, -2));

        LinearLayout bar = row();
        title = Ui.text(host, "", 15, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        bar.addView(title, weight());
        bar.addView(action(R.string.lock_close, v -> host.finish(), false));
        column.addView(bar);

        face = Ui.column(host);
        face.setGravity(Gravity.CENTER_VERTICAL);
        face.setPadding(0, dp(24), 0, dp(24));
        face.setAlpha(0f);
        column.addView(face, new LinearLayout.LayoutParams(-1, -2, 1f));
        int align = new int[]{Gravity.CENTER_HORIZONTAL, Gravity.START, Gravity.END}
                [Choice.POSITION.value(host)];
        color = new int[]{Color.WHITE, MINT, 0xffffd5a9, 0xffe0ceff}[Choice.COLOR.value(host)];
        size = new int[]{84, 58, 118}[Choice.SIZE.value(host)];
        clock = Ui.text(host, "", size, color);
        clock.setMaxLines(1);
        clock.setGravity(align);
        clock.setTypeface(new Typeface[]{Typeface.create("sans-serif-light", Typeface.NORMAL),
                Typeface.SERIF, Typeface.MONOSPACE}[Choice.FACE.value(host)]);
        clock.setIncludeFontPadding(false);
        face.addView(clock);
        date = Ui.text(host, "", 19, SOFT_WHITE);
        date.setGravity(align);
        date.setPadding(0, dp(8), 0, 0);
        face.addView(date);
        status = Ui.text(host, "", 15, SOFT_WHITE);
        status.setGravity(align);
        status.setPadding(0, dp(7), 0, 0);
        face.addView(status);

        sample = Ui.text(host, host.getString(R.string.lock_notification), 15, Color.WHITE);
        sample.setBackground(Ui.round(host, SURFACE, 22));
        sample.setPadding(dp(18), dp(12), dp(18), dp(12));
        LinearLayout.LayoutParams sampleParams = new LinearLayout.LayoutParams(-1, -2);
        sampleParams.topMargin = dp(24);
        face.addView(sample, sampleParams);
        sampleIcon = new ImageView(host);
        sampleIcon.setImageResource(R.drawable.lock_sample_icon);
        sampleIcon.setContentDescription(host.getString(R.string.lock_sample_detail));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(22), dp(22));
        iconParams.gravity = align;
        iconParams.topMargin = dp(12);
        face.addView(sampleIcon, iconParams);

        FrameLayout footer = new FrameLayout(host);
        column.addView(footer);
        actions = Ui.column(host);
        footer.addView(actions, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout shortcuts = row();
        shortcuts.addView(action(R.string.lock_camera, v -> host.camera(), false), weight());
        gap(shortcuts);
        shortcuts.addView(action(R.string.lock_dial, v -> host.dial(), false), weight());
        actions.addView(shortcuts);

        notice = Ui.text(host, "", 13, SOFT_WHITE);
        notice.setGravity(Gravity.CENTER);
        notice.setPadding(0, dp(14), 0, dp(14));
        actions.addView(notice);
        actions.addView(action(R.string.lock_exit, v -> host.previewExit(), true));
        authenticate = action(R.string.lock_auth, v -> host.authenticate(), false);
        actions.addView(authenticate, spaced());
        LinearLayout tools = row();
        tools.addView(action(R.string.lock_sleep, v -> host.sleep(), false), weight());
        gap(tools);
        Button aod = action(R.string.lock_aod, v -> host.ambient(), false);
        aod.setContentDescription(host.getString(R.string.lock_aod_detail));
        tools.addView(aod, weight());
        actions.addView(tools, spaced());
        resting = Ui.column(host);
        restNotice = Ui.text(host, "", 13, SOFT_WHITE);
        restNotice.setGravity(Gravity.CENTER);
        restNotice.setPadding(0, dp(14), 0, dp(14));
        resting.addView(restNotice);
        resting.addView(action(R.string.lock_wake, v -> host.wake(), false));
        footer.addView(resting, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        Locale locale = getResources().getConfiguration().getLocales().get(0);
        int format = Choice.FORMAT.value(host);
        clockFormat = format == 0 ? null
                : new SimpleDateFormat(format == 1 ? "HH:mm" : "h:mm a", locale);
        dateFormat = new SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEE d MMMM"),
                locale);
        taps = new GestureDetector(host, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onDoubleTap(MotionEvent e) {
                host.doubleTap();
                return true;
            }
        });
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        // Keep touch handling on real buttons and scrolling entirely native.
        face.getDrawingRect(hit);
        offsetDescendantRectToMyCoords(face, hit);
        if (hit.contains((int) event.getX(), (int) event.getY())) taps.onTouchEvent(event);
        return super.dispatchTouchEvent(event);
    }

    void scene(boolean sleeping, boolean ambient, boolean secure) {
        title.setText(ambient ? R.string.lock_aod_title
                : sleeping ? R.string.lock_sleep_title : R.string.lock_title);
        notice.setText(secure ? R.string.lock_auth_unlocked : R.string.lock_auth_unavailable);
        restNotice.setText(ambient ? R.string.lock_aod_detail : R.string.lock_sleep_detail);
        boolean normal = !sleeping && !ambient;
        authenticate.setVisibility(secure ? VISIBLE : GONE);
        // Retain the clock position while fading, including when sleep reverses mid-frame.
        actions.setVisibility(normal ? VISIBLE : ambient ? GONE : INVISIBLE);
        resting.setVisibility(normal ? GONE : VISIBLE);
        boolean example = Toggle.SAMPLE.enabled(host);
        sample.setVisibility(!ambient && example ? VISIBLE : GONE);
        sampleIcon.setVisibility(ambient && example ? VISIBLE : GONE);
        clock.setTextColor(ambient ? 0xffb7c4ce : color);
        clock.setAutoSizeTextTypeUniformWithConfiguration(24, ambient ? 46 : size, 2,
                TypedValue.COMPLEX_UNIT_SP);
        face.setImportantForAccessibility(sleeping ? IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                : IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    void tick(LockStatus device, boolean ambient) {
        Date now = new Date();
        java.text.DateFormat time = clockFormat == null ? DateFormat.getTimeFormat(host) : clockFormat;
        TimeZone zone = TimeZone.getDefault();
        time.setTimeZone(zone);
        dateFormat.setTimeZone(zone);
        clock.setText(time.format(now));
        date.setText(dateFormat.format(now));
        status.setText(device.summary(ambient));
        long minute = now.getTime() / 60000L;
        face.setTranslationX(ambient ? dp((int) (minute % 9) - 4) : 0);
        face.setTranslationY(ambient ? dp((int) (minute / 9 % 9) - 4) : 0);
    }

    void transition(boolean dark, boolean ambient, int duration, Runnable finished) {
        Motion.fade(wallpaper, dark || ambient ? 0f : .82f, duration, () -> {});
        Motion.fade(face, dark ? 0f : 1f, duration, finished);
    }

    void charging() { Motion.enter(status); }

    void cancelMotion() {
        wallpaper.animate().cancel();
        face.animate().cancel();
        status.animate().cancel();
        status.setAlpha(1f);
        status.setTranslationY(0f);
    }

    private Button action(int label, OnClickListener listener, boolean primary) {
        Button button = new Button(host);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTextColor(primary ? 0xff092d27 : Color.WHITE);
        button.setBackground(Ui.ripple(host, primary ? MINT : SURFACE, 27));
        button.setMinHeight(dp(50));
        button.setPadding(dp(16), dp(8), dp(16), dp(8));
        button.setOnClickListener(listener);
        return button;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, -2, 1f);
    }

    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        return params;
    }

    private void gap(LinearLayout row) {
        row.addView(new View(host), dp(8), 1);
    }

    private int dp(int value) { return Ui.dp(host, value); }
}
