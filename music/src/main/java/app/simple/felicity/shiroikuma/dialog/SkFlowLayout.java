package app.simple.felicity.shiroikuma.dialog;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;

/**
 * Fork (白い熊 音楽): children laid out left to right, wrapping to the next line - the chip index of
 * the UI page. Every child is measured at its own size (chips are of variable length) and
 * separated by one fixed gap.
 */
final class SkFlowLayout extends ViewGroup {
  private final int gap;

  SkFlowLayout(@NonNull Context context, int gapPx) {
    super(context);
    gap = gapPx;
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int width = MeasureSpec.getSize(widthSpec);
    int avail = width - getPaddingLeft() - getPaddingRight();
    int x = 0, y = 0, line = 0;
    for (int i = 0; i < getChildCount(); i++) {
      View c = getChildAt(i);
      if (c.getVisibility() == GONE) continue;
      c.measure(
          // a child with a size of its own (a swatch, an icon cell) keeps it
          getChildMeasureSpec(
              MeasureSpec.makeMeasureSpec(avail, MeasureSpec.AT_MOST), 0, c.getLayoutParams().width),
          getChildMeasureSpec(
              MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
              0,
              c.getLayoutParams().height));
      if (x > 0 && x + c.getMeasuredWidth() > avail) {
        x = 0;
        y += line + gap;
        line = 0;
      }
      x += c.getMeasuredWidth() + gap;
      line = Math.max(line, c.getMeasuredHeight());
    }
    setMeasuredDimension(width, y + line + getPaddingTop() + getPaddingBottom());
  }

  @Override
  protected void onLayout(boolean changed, int l, int t, int r, int b) {
    int avail = r - l - getPaddingLeft() - getPaddingRight();
    boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
    int x = 0, y = getPaddingTop(), line = 0;
    for (int i = 0; i < getChildCount(); i++) {
      View c = getChildAt(i);
      if (c.getVisibility() == GONE) continue;
      int w = c.getMeasuredWidth(), h = c.getMeasuredHeight();
      if (x > 0 && x + w > avail) {
        x = 0;
        y += line + gap;
        line = 0;
      }
      int left = rtl ? getPaddingLeft() + avail - x - w : getPaddingLeft() + x;
      c.layout(left, y, left + w, y + h);
      x += w + gap;
      line = Math.max(line, h);
    }
  }

  /** The index of the child under this point of the layout, or -1. */
  int childAt(float px, float py) {
    for (int i = 0; i < getChildCount(); i++) {
      View c = getChildAt(i);
      if (px >= c.getLeft() - gap / 2f
          && px < c.getRight() + gap / 2f
          && py >= c.getTop() - gap / 2f
          && py < c.getBottom() + gap / 2f) {
        return i;
      }
    }
    return -1;
  }
}
