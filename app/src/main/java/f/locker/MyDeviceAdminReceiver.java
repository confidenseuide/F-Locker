package f.locker;

import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

public class MyDeviceAdminReceiver extends DeviceAdminReceiver {

    public static void setMaxFailedPasswords(Context context, int maxAttempts) {
        try {        
            DevicePolicyManager dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName admin = new ComponentName(context, MyDeviceAdminReceiver.class);        
            dpm.setMaximumFailedPasswordsForWipe(admin, maxAttempts);     
        } catch (Throwable t) {}
    }
    public static void Lock(Context context) {
        try {        
            DevicePolicyManager dpm = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
            dpm.lockNow();     
        } catch (Throwable t) {}
    }
}
