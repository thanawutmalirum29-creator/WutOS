package dev.wut.os;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Shared speed policy for app-owned views only. Android controls system transitions. */
public final class Motion {
    private static final String LEVEL = "motion.level";
    private static final int[] DURATIONS = {0, 110, 190, 285};

    private Motion() {}

    public static int level(Context context) {
        return Ui.prefs(context).getInt(LEVEL, 2);
    }

    public static void setLevel(Context context, int level) {
        if (level < 0 || level >= DURATIONS.length) throw new IllegalArgumentException();
        Ui.prefs(context).edit().putInt(LEVEL, level).apply();
    }

    public static int duration(Context context) {
        return ValueAnimator.areAnimatorsEnabled() ? DURATIONS[level(context)] : 0;
    }

    public static void enter(View view) {
        view.animate().cancel();
        int duration = duration(view.getContext());
        if (duration == 0) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            return;
        }
        view.setAlpha(.78f);
        view.setTranslationY(Ui.dp(view.getContext(), 6));
        view.animate().alpha(1f).translationY(0f).setDuration(duration)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    static void fade(View view, float target, int duration, Runnable end) {
        view.animate().cancel();
        if (duration == 0 || view.getAlpha() == target) {
            view.setAlpha(target);
            end.run();
            return;
        }
        view.animate().alpha(target).setDuration(duration)
                .setInterpolator(new DecelerateInterpolator()).withEndAction(end).start();
    }
}
