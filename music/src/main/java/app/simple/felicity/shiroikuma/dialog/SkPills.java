package app.simple.felicity.shiroikuma.dialog;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;

/**
 * Fork (白い熊 音楽): the black-yellow theme's button - an outlined pill, never filled. The main
 * action of a block has a 3 dp frame and a bold label, every other action 1.25 dp and normal
 * weight; a deleting action lends its red to frame and label. Colours are the settable roles of
 * {@link SkRole}.
 */
public final class SkPills {
  private SkPills() {}

  public static final float MAIN_DP = 3f;
  public static final float REGULAR_DP = 1.25f;

  public static int dp(@NonNull Context context, float value) {
    return Math.round(value * context.getResources().getDisplayMetrics().density);
  }

  /** An outlined pill as a background for any view (a row, a hand-built button). */
  @NonNull
  public static Drawable frame(@NonNull Context context, boolean main, @ColorInt int color) {
    return frame(context, main ? MAIN_DP : REGULAR_DP, color, Color.TRANSPARENT);
  }

  @NonNull
  public static Drawable frame(
      @NonNull Context context, float strokeDp, @ColorInt int color, @ColorInt int ground) {
    float d = context.getResources().getDisplayMetrics().density;
    GradientDrawable frame = new GradientDrawable();
    frame.setColor(ground);
    frame.setCornerRadius(100 * d);
    frame.setStroke(Math.max(1, Math.round(strokeDp * d)), color);
    GradientDrawable mask = new GradientDrawable();
    mask.setCornerRadius(100 * d);
    mask.setColor(Color.WHITE);
    return new RippleDrawable(ColorStateList.valueOf(SkRoles.alpha(color, 0.3f)), frame, mask);
  }

  /** A ring: the round form of the pill, for a glyph button that is a control of its own. */
  @NonNull
  public static Drawable ring(
      @NonNull Context context, float strokeDp, @ColorInt int color, @ColorInt int ground) {
    float d = context.getResources().getDisplayMetrics().density;
    GradientDrawable ring = new GradientDrawable();
    ring.setShape(GradientDrawable.OVAL);
    ring.setColor(ground);
    ring.setStroke(Math.max(1, Math.round(strokeDp * d)), color);
    GradientDrawable mask = new GradientDrawable();
    mask.setShape(GradientDrawable.OVAL);
    mask.setColor(Color.WHITE);
    return new RippleDrawable(ColorStateList.valueOf(SkRoles.alpha(color, 0.3f)), ring, mask);
  }

  /** A framed panel with slightly rounded corners: dialogs, popups, the message bar. */
  @NonNull
  public static GradientDrawable panel(
      @NonNull Context context,
      float strokeDp,
      float radiusDp,
      @ColorInt int frame,
      @ColorInt int ground) {
    float d = context.getResources().getDisplayMetrics().density;
    GradientDrawable g = new GradientDrawable();
    g.setColor(ground);
    g.setCornerRadius(radiusDp * d);
    if (strokeDp > 0) g.setStroke(Math.max(1, Math.round(strokeDp * d)), frame);
    return g;
  }
}
