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
 * 支持"下滑关闭"的容器：手指向下拖动超过 touchSlop 后接管事件，
 * 把位移回调给外部做跟手位移；松手时回调位移与速度，由外部决定是否关闭页面。
 *
 * 注意：只有当页面里的滚动控件都已经滑到顶部时才会接管，
 * 否则仍然交给 ScrollView 正常滚动，不会和列表滚动抢手势。
 */
public class SwipeDismissLayout extends FrameLayout {

    public interface Listener {
        /** dyTotal：相对按下点的总位移，正值 = 向下。 */
        void onDrag(float dyTotal);

        /** 松手：velocityY 正值 = 向下快速滑动（px/s）。 */
        void onReleased(float dyTotal, float velocityY);
    }

    private Listener listener;
    private float downX, downY;
    private boolean decided;
    private final int slop;
    private VelocityTracker vt;

    public SwipeDismissLayout(Context context) {
        this(context, null);
    }

    public SwipeDismissLayout(Context context, AttributeSet attrs) {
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
                    if (dy > slop && Math.abs(dy) > Math.abs(dx) * 1.4f && isAtTop(this)) {
                        decided = true;
                        if (vt == null) vt = VelocityTracker.obtain();
                        else vt.clear();
                        vt.addMovement(ev);
                        return true;
                    }
                    decided = true;   // 交给子控件（滚动、点击）自己处理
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

    /** 所有可见的滚动控件都已在顶部，才允许下拉关闭。 */
    private boolean isAtTop(ViewGroup vg) {
        for (int i = 0; i < vg.getChildCount(); i++) {
            View c = vg.getChildAt(i);
            if (c.getVisibility() != VISIBLE) continue;
            if (c instanceof ScrollView) {
                if (((ScrollView) c).canScrollVertically(-1)) return false;
            } else if (c instanceof ViewGroup && !isAtTop((ViewGroup) c)) {
                return false;
            }
        }
        return true;
    }
}
