package com.doubao.habit;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ScrollView;

/**
 * 上下双向翻页容器：向上拖（内容往上走）进入下一页，向下拖回上一页。
 *
 * 手势优先级让给内容滚动：
 * - 向下拖（dy > 0）只有当页内所有滚动控件已在顶部时才接管，否则照常滚动；
 * - 向上拖（dy < 0）只有当滚动控件已到底部时才接管，否则照常滚动。
 * 位移会实时回调给外部做跟手动画，松手时回调位移与速度由外部决定翻页还是回弹。
 */
public class SwipeNavLayout extends FrameLayout {

    public interface Listener {
        /** dyTotal：相对按下点的总位移；负=向上（去下一页），正=向下（回上一页）。 */
        void onDrag(float dyTotal);

        /** 松手，velocityY 正=向下、负=向上（px/s）。 */
        void onReleased(float dyTotal, float velocityY);
    }

    private Listener listener;
    private float downX, downY;
    private boolean decided;
    private final int slop;
    private VelocityTracker vt;

    public SwipeNavLayout(Context context) {
        this(context, null);
    }

    public SwipeNavLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                decided = false;
                break;
            case MotionEvent.ACTION_MOVE: {
                if (decided) break;
                float dy = ev.getY() - downY;
                float dx = ev.getX() - downX;
                if (Math.abs(dy) > slop || Math.abs(dx) > slop) {
                    boolean vertical = Math.abs(dy) > Math.abs(dx) * 1.4f;
                    boolean take = false;
                    if (vertical && dy > slop) {
                        take = !canScroll(-1);      // 已在顶部 → 接管，向下翻回
                    } else if (vertical && dy < -slop) {
                        take = !canScroll(1);       // 已到底部 → 接管，向上翻页
                    }
                    if (take) {
                        decided = true;
                        if (vt == null) vt = VelocityTracker.obtain();
                        else vt.clear();
                        vt.addMovement(ev);
                        return true;
                    }
                    decided = true;                 // 这一串手势交给内容自己处理
                }
                break;
            }
            default:
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(ev);

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (listener != null) listener.onDrag(ev.getY() - downY);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                float vel = 0f;
                if (vt != null) {
                    vt.computeCurrentVelocity(1000);
                    vel = vt.getYVelocity();
                }
                if (listener != null) listener.onReleased(ev.getY() - downY, vel);
                decided = false;
                if (vt != null) {
                    vt.recycle();
                    vt = null;
                }
                return true;
            }
            default:
                return true;
        }
    }

    /** direction：-1 检查还能不能往上滚（顶部），1 检查还能不能往下滚（底部）。 */
    private boolean canScroll(int direction) {
        return anyScrollable(this, direction);
    }

    private boolean anyScrollable(ViewGroup vg, int direction) {
        for (int i = 0; i < vg.getChildCount(); i++) {
            View c = vg.getChildAt(i);
            if (c.getVisibility() != VISIBLE) continue;
            if (c instanceof ScrollView) {
                if (((ScrollView) c).canScrollVertically(direction)) return true;
            } else if (c instanceof ViewGroup && anyScrollable((ViewGroup) c, direction)) {
                return true;
            }
        }
        return false;
    }
}
