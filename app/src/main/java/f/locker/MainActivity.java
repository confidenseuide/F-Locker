package f.locker;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.view.Window;
import android.content.pm.PackageManager;
import android.app.KeyguardManager;
import android.view.WindowManager;
import android.os.Looper;
import android.text.Html;
import android.content.res.ColorStateList;
import android.widget.Switch;
import android.app.NotificationManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class MainActivity extends Activity {

    private EditText etMainPassword;
    private LinearLayout duressCardsContainer;

    private volatile boolean AllHave = false;

    private static final String UI_PREFS = "ui_prefs";
    private static final String KEY_WELCOME_SHOWN = "welcome_shown";

    private boolean uiReady = false;
    private AlertDialog welcomeDialog;

    private boolean isDndAccessGranted() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.isNotificationPolicyAccessGranted();
    }

    private void waitForDND(boolean yes) {
        if (!isDestroyed() && !AllHave) {
            if (isDndAccessGranted() == yes) {
                Intent back = new Intent(this, MainActivity.class);
                back.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(back);
            } else {
                new Handler(Looper.getMainLooper()).postDelayed(() -> waitForDND(yes), 1300);
            }
        }
    }

    private boolean isComponentEnabled() {
        ComponentName componentName = new ComponentName(this, MainActivity.class);
        PackageManager pm = getPackageManager();
        boolean enabled = pm.getComponentEnabledSetting(componentName) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        if (!enabled) {
            pm.setComponentEnabledSetting(componentName, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        } else {
            getPreferences(Context.MODE_PRIVATE).edit().putBoolean("have", true).commit();
        }
        return enabled;
    }

    private void waitForFullScreen() {
        if (!isDestroyed() && !hasWindowFocus()) {
            NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (notificationManager.canUseFullScreenIntent()) {
                Intent back = new Intent(this, MainActivity.class);
                back.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(back);
            } else {
                new Handler(Looper.getMainLooper()).postDelayed(this::waitForFullScreen, 1000);
            }
        }
    }

    private boolean notSupported = false;     
    private boolean needPassword = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        notSupported = !((android.os.UserManager) getSystemService(Context.USER_SERVICE)).isSystemUser();
        KeyguardManager keyguardManager = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);    
        needPassword = !keyguardManager.isDeviceSecure();
        if (android.os.Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> {});
        if (getSharedPreferences(UI_PREFS, MODE_PRIVATE).getBoolean(KEY_WELCOME_SHOWN, false)) {
            if (!keyguardManager.isDeviceSecure()) {
                showWelcomeDialog();
                return;
            }         
            setupUi();
            uiReady = true;
            if (getPreferences(MODE_PRIVATE).getBoolean("have", false)) {
                RESULT = false;
                Intent intent = keyguardManager.createConfirmDeviceCredentialIntent(null, null);
                startActivityForResult(intent, 1337);
            } else {
                RESULT = true;
                onUiReady();
            }
        } else {
            showWelcomeDialog();
        }
    }

    @Override
    public void onBackPressed() {
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (AllHave) {
            getPreferences(Context.MODE_PRIVATE).edit().putBoolean("have", true).commit();
            finishAndRemoveTask();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        background.work.around.Start.RunService(this);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN);
        if (uiReady) onUiReady();
    }

    @Override
    protected void onDestroy() {
        if (welcomeDialog != null && welcomeDialog.isShowing()) {
            welcomeDialog.dismiss();
            welcomeDialog = null;
        }
        if (addDuressDialog != null && addDuressDialog.isShowing()) {
            addDuressDialog.dismiss();
            addDuressDialog = null;
        }
        super.onDestroy();
    }

    private void showWelcomeDialog() {
        welcomeDialog = new AlertDialog.Builder(this)
                .setTitle(Html.fromHtml("<font color='#FF0000'>" + getString(R.string.main_activity_welcome_title) + "</font>", Html.FROM_HTML_MODE_LEGACY))
                .setMessage(notSupported ? getString(R.string.main_activity_unsupported) : (needPassword ? getString(R.string.main_activity_system_pass) : getString(R.string.main_activity_welcome_text)))
                .setCancelable(false)
                .setPositiveButton(getString(R.string.main_activity_ok), (dialog, which) -> {
                    if (notSupported) {
                        finish();
                        return;
                    }
                    if (needPassword) {
                        Intent intent = new Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD);
                        intent.putExtra(DevicePolicyManager.EXTRA_PASSWORD_COMPLEXITY, DevicePolicyManager.PASSWORD_COMPLEXITY_HIGH);
                        startActivity(intent);
                        finish();
                        return;
                    }                    
                    uiReady = true;
                    getSharedPreferences(UI_PREFS, MODE_PRIVATE).edit().putBoolean(KEY_WELCOME_SHOWN, true).apply();
                    KeyguardManager keyguardManager = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                    if (isComponentEnabled() && keyguardManager.isDeviceSecure()) {
                        RESULT = false;
                        Intent intent = keyguardManager.createConfirmDeviceCredentialIntent(null, null);
                        startActivityForResult(intent, 1337);
                    } else {
                        setupUi();
                        onUiReady();
                    }
                })
                .create();
        Window window = welcomeDialog.getWindow();
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.gravity = Gravity.CENTER;
            lp.x = 0;
            lp.y = 0;
            window.setAttributes(lp);
        }
        welcomeDialog.show();
    }

    private void onUiReady() {
        checkAndRequestPermissions();
        if (AllHave) refreshDuressCards();
    }

    private void checkAndRequestPermissions() {
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName adminComponent = new ComponentName(this, MyDeviceAdminReceiver.class);

        if (!dpm.isAdminActive(adminComponent)) {
            Intent intent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent);
            startActivity(intent);
            return;
        }

        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (!notificationManager.canUseFullScreenIntent()) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
                waitForFullScreen();
                return;
            }
        }
        if (RESULT || !getPreferences(MODE_PRIVATE).getBoolean("have", false)) AllHave = true;
        setupUi();
    }

    private void setupUi() {
        if (!AllHave) return;

        ScrollView scrollView = new ScrollView(this);

        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 48, 48, 48);

        View topSpacer = new View(this);
        topSpacer.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 64));
        root.addView(topSpacer);

        LinearLayout mainPassRow = new LinearLayout(this);
        mainPassRow.setOrientation(LinearLayout.HORIZONTAL);
        mainPassRow.setGravity(Gravity.CENTER_VERTICAL);

        etMainPassword = new EditText(this);
        etMainPassword.setHint(SecurityPrefs.hasMainPassword(this) ? getString(R.string.main_activity_update_password) : getString(R.string.main_activity_set_password));
        etMainPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etMainPassword.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        
        ImageButton btnEditMainPass = new ImageButton(this);
        btnEditMainPass.setImageResource(android.R.drawable.ic_menu_edit);
        btnEditMainPass.setOnClickListener(v -> {
            char[] pass = SecurityPrefs.readChars(etMainPassword);
            try {
                if (!SecurityPrefs.isBlank(pass)) {
                    SecurityPrefs.setMainPassword(this, pass);
                    etMainPassword.setHint(getString(R.string.main_activity_update_password));
                    Toast.makeText(this, getString(R.string.main_activity_password_saved), Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, getString(R.string.main_activity_enter_password), Toast.LENGTH_SHORT).show();
                }
            } finally {
                SecurityPrefs.wipe(pass);
                SecurityPrefs.clearField(etMainPassword);
            }
        });

        etMainPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (event != null && event.getAction() != android.view.KeyEvent.ACTION_DOWN) return true;
            btnEditMainPass.performClick();
            return true;
        });

        mainPassRow.addView(etMainPassword);
        mainPassRow.addView(btnEditMainPass);
        root.addView(mainPassRow);

        LinearLayout duressHeaderRow = new LinearLayout(this);
        duressHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        duressHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        duressHeaderRow.setPadding(0, 48, 0, 17);

        TextView tvDuressTitle = new TextView(this);
        tvDuressTitle.setText(getString(R.string.main_activity_add_duress_title));
        tvDuressTitle.setTextSize(16f);
        tvDuressTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button btnAddDuress = new Button(this);
        btnAddDuress.setText("+");
        btnAddDuress.setTextSize(18f);
        btnAddDuress.setOnClickListener(v -> showAddDuressDialog());

        duressHeaderRow.addView(tvDuressTitle);
        duressHeaderRow.addView(btnAddDuress);
        root.addView(duressHeaderRow);

        duressCardsContainer = new LinearLayout(this);
        duressCardsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(duressCardsContainer);

        LinearLayout bottomPanel = new LinearLayout(this);
        bottomPanel.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bottomPanel.setPadding(50, 20, 50, 90);

        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(Color.parseColor("#1E1E1E"));
        panelBg.setCornerRadii(new float[]{24, 24, 24, 24, 0, 0, 0, 0});
        panelBg.setStroke(2, Color.parseColor("#3A3A3A"));
        bottomPanel.setBackground(panelBg);
        bottomPanel.setElevation(8f);
        bottomPanel.setPadding(48, 16, 48, 80);

        DNDswitch = new Switch(this);
        DNDswitch.setText(Html.fromHtml("<font color='#FF0000'>" + getString(R.string.main_activity_dnd_switch) + "</font>", Html.FROM_HTML_MODE_LEGACY));
        DNDswitch.setChecked(isDndAccessGranted());
        DNDswitch.setThumbTintList(ColorStateList.valueOf(Color.RED));

        DNDswitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            AllHave = false;
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
            waitForDND(isChecked);
        });

        bottomPanel.addView(DNDswitch);
        scrollView.addView(root);
        screen.addView(scrollView, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        screen.addView(bottomPanel, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(screen);
    }

    private Switch DNDswitch;

    private AlertDialog addDuressDialog;

    private void showAddDuressDialog() {
        EditText input = new EditText(this);
        input.setHint(getString(R.string.main_activity_add_duress_hint));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        addDuressDialog = new AlertDialog.Builder(this)
                .setTitle(Html.fromHtml("<font color='#FF0000'>" + getString(R.string.main_activity_add_duress_dialog_title) + "</font>", Html.FROM_HTML_MODE_LEGACY))
                .setView(input)
                .setPositiveButton(getString(R.string.main_activity_save), (dialog, which) -> {
                    char[] pass = SecurityPrefs.readChars(input);
                    try {
                        if (!SecurityPrefs.isBlank(pass)) {
                            SecurityPrefs.addDuressPassword(this, pass);
                            refreshDuressCards();
                            Toast.makeText(this, getString(R.string.main_activity_duress_added), Toast.LENGTH_SHORT).show();
                        }
                    } finally {
                        SecurityPrefs.wipe(pass);
                    }
                })
                .setNegativeButton(getString(R.string.main_activity_cancel), null)
                .setOnDismissListener(d -> SecurityPrefs.clearField(input))
                .create();

        Window window = addDuressDialog.getWindow();
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.gravity = Gravity.CENTER;
            lp.x = 0;
            lp.y = 0;
            window.setAttributes(lp);
        }
        addDuressDialog.show();
    }

    private volatile boolean RESULT = false;

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1337) {
            if (resultCode == RESULT_OK) {
                RESULT = true;
            } else {
                finish();
            }
        }
    }

    private void refreshDuressCards() {
        duressCardsContainer.removeAllViews();
        List<String> hashes = SecurityPrefs.getDuressHashes(this);

        for (int i = 0; i < hashes.size(); i++) {
            String hash = hashes.get(i);
            String[] parts = hash.split(":");
            String hashPart = parts[parts.length - 1];
            String shortHash = hashPart.length() >= 12 ? hashPart.substring(0, 12) + "..." : hashPart;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(32, 24, 24, 24);

            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(Color.parseColor("#1E1E1E"));
            cardBg.setCornerRadius(20f);
            cardBg.setStroke(2, Color.parseColor("#3A3A3A"));
            card.setBackground(cardBg);

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            cardParams.setMargins(0, 0, 0, 20);
            card.setLayoutParams(cardParams);

            TextView tvHashInfo = new TextView(this);
            tvHashInfo.setText(getString(R.string.main_activity_hash_prefix) + shortHash);
            tvHashInfo.setTextColor(Color.WHITE);
            tvHashInfo.setTextSize(14f);
            tvHashInfo.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Button btnRemove = new Button(this);
            btnRemove.setText("-");
            btnRemove.setTextSize(18f);
            btnRemove.setOnClickListener(v -> {
                SecurityPrefs.removeDuressHash(this, hash);
                refreshDuressCards();
                Toast.makeText(this, getString(R.string.main_activity_duress_removed), Toast.LENGTH_SHORT).show();
            });

            card.addView(tvHashInfo);
            card.addView(btnRemove);
            duressCardsContainer.addView(card);
        }
    }
}
