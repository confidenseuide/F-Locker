package f.locker;

import android.app.Activity;
import android.text.Html;
import android.app.KeyguardManager;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class LockerActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        allow = false;
        super.onCreate(savedInstanceState);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN);
        checkFocus(getApplicationContext());
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        setupLockerUi();
        if (android.os.Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> {});
    }

    @Override
    public void onBackPressed() {
    }

    private static volatile boolean DisAllow = false;
    private static volatile boolean allow = false;

    private void setupLockerUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(64, 64, 64, 64);

        TextView title = new TextView(this);
        title.setText(Html.fromHtml("<font color='#FF0000'>" + getString(R.string.locker_activity_title) + "</font>", Html.FROM_HTML_MODE_LEGACY));
        title.setTextSize(22f);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 32);

        EditText etPassword = new EditText(this);
        etPassword.setHint(R.string.locker_activity_password_hint);
        etPassword.setHintTextColor(Color.GRAY);
        etPassword.setTextColor(Color.WHITE);
        etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        Button btnUnlock = new Button(this);
        btnUnlock.setText(R.string.locker_activity_unlock_button);

        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (event != null && event.getAction() != android.view.KeyEvent.ACTION_DOWN) return true;
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(etPassword, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            btnUnlock.performClick();
            return true;
        });

        btnUnlock.setOnClickListener(v -> {
            char[] entered = SecurityPrefs.readChars(etPassword);
            try {
                if (entered == null || entered.length == 0) {
                    Toast.makeText(this, R.string.locker_activity_empty_password, Toast.LENGTH_SHORT).show();
                    return;
                }
                KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                if (SecurityPrefs.isDuressPasswordValid(this, entered)) {
                    MyDeviceAdminReceiver.setMaxFailedPasswords(this, 1);
                    allow = true;
                    km.requestDismissKeyguard(this, null);
                    finishAndRemoveTask();
                } else if (SecurityPrefs.isMainPasswordValid(this, entered)) {
                    MyDeviceAdminReceiver.setMaxFailedPasswords(this, 10);
                    allow = true;
                    km.requestDismissKeyguard(this, null);
                    finishAndRemoveTask();
                } else {
                    Toast.makeText(this, R.string.locker_activity_wrong_password, Toast.LENGTH_SHORT).show();
                }
            } finally {
                SecurityPrefs.wipe(entered);
                SecurityPrefs.clearField(etPassword);
            }
        });

        root.addView(title);
        root.addView(etPassword);
        root.addView(btnUnlock);
        setContentView(root);
    }

    @Override
    protected void onStop() {
        super.onStop();
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && pm.isInteractive()) {
            DisAllow = true;
            if (!allow) MyDeviceAdminReceiver.Lock(this);
        }
    }

    @Override
    protected void onStart() {
        DisAllow = false;
        super.onStart();
    }

    private static void checkFocus(Context context) {
        if (!allow && DisAllow) LockTrigger.showLockerFullScreen(context);
        new Handler(Looper.getMainLooper()).postDelayed(() -> checkFocus(context), 300);
    }
}
