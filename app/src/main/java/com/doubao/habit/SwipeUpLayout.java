package com.doubao.habit;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * 支持"上滑"手势的容器：手指向上拖动超过 touchSlop 后接管事件，
 * 回调位移给外部做跟手位移；松手时回调最终位移与速度，由外部决定是否进入下一页。
 * 未超过 touchSlop 前不拦截，所以页面里的按钮点击、长按都照常工作。
 */
public class SwipeUpLayout extends FrameLayout {

    public interface Listener {
        /** dyTotal：相对按下点的总位移，负值 = 向上。 */
        void onDrag(float dyTotal);

        /** 松手：velocityY 负值 = 向上快速滑动（px/s）。 */
        void onReleased(float dyTotal, float velocityY);
    }

    private Listener listener;
    private float downX, downY;
    private boolean dragging;
    private final int slop;
    private VelocityTracker vt;

    public SwipeUpLayout(Context context) {
        this(context, null);
    }

    public SwipeUpLayout(Context context, AttributeSet attrs) {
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
                dragging = false;
                break;
            case MotionEvent.ACTION_MOVE: {
                float dy = ev.getY() - downY;
                float dx = ev.getX() - downX;
                if (!dragging && dy < -slop && Math.abs(dy) > Math.abs(dx) * 1.4f) {
                    dragging = true;
                    if (vt == null) vt = VelocityTracker.obtain();
                    else vt.clear();
                    vt.addMovement(ev);
                    return true;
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
                dragging = false;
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
}
