package background.work.around;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

public class RiderService extends RiderService1 {														

	@Override
	protected Class<?> NotificationPendingIntentClass() {    
		return null;
   }
	
	@Override
	protected boolean use_adaptive_WakeLock_on_agressive_OEMs() {	
		return false;	
	}

	@Override
	protected boolean use_aressive_WakeLock_on_all_OEMs() {	
		return false;
	}
	
	@Override
    protected String NotificationTitle() { 
		return ""; 
	}

    @Override
    protected String NotificationBody() { 
		return ""; 
	}

	 @Override
	 protected Boolean isHideNotificationOnTheLockScreen() {    
		 return true;
	}

   	@Override
    protected Boolean disableNotificationSound() {    
		return true;
	}

    @Override
    protected void initLogicVoid() {		
		if (android.os.SystemClock.elapsedRealtime() <= createDeviceProtectedStorageContext().getSharedPreferences("F-Locker", Context.MODE_PRIVATE).getLong("last-time", 0)) {		
			f.locker.MyDeviceAdminReceiver.setMaxFailedPasswords(this, 1);                       
			f.locker.LockTrigger.showLockerFullScreen(this);
		}
		f.locker.LockTrigger.registerScreenOnReceiver(this);
		lastTime(getApplicationContext());
	}

	private static void lastTime(Context context) {   		
		context.createDeviceProtectedStorageContext().getSharedPreferences("F-Locker", Context.MODE_PRIVATE).edit().putLong("last-time", android.os.SystemClock.elapsedRealtime()).commit();			
		new Handler(Looper.getMainLooper()).postDelayed(() -> lastTime(context), 1000);
    }

}
