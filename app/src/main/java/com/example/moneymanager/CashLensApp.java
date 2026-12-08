package com.example.moneymanager;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class CashLensApp extends Application implements Application.ActivityLifecycleCallbacks {

    private int startedActivities;
    private boolean changingConfigurations;

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
    }

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {}

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        if (++startedActivities == 1 && !changingConfigurations) {
            AppLockHelper.lockSession();
        }
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {}

    @Override
    public void onActivityPaused(@NonNull Activity activity) {}

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
        changingConfigurations = activity.isChangingConfigurations();
        if (--startedActivities <= 0) {
            startedActivities = 0;
            if (!changingConfigurations) {
                AppLockHelper.lockSession();
            }
        }
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {}
}
