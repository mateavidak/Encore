package com.example.evently.ui;

import android.animation.ObjectAnimator;
import android.view.View;
import android.view.animation.LinearInterpolator;

public final class VinylAnimator {
    private VinylAnimator() {}

    public static ObjectAnimator start(View vinyl) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(vinyl, View.ROTATION, 0f, 360f);
        animator.setDuration(6000);
        animator.setInterpolator(new LinearInterpolator());
        animator.setRepeatCount(ObjectAnimator.INFINITE);
        animator.start();
        return animator;
    }
}
