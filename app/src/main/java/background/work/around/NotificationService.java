package background.work.around;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.net.Uri;
import android.os.IBinder;
import android.service.notification.ConditionProviderService;

public class NotificationService extends ConditionProviderService {	

	@Override 
	public void onCreate() {
    super.onCreate();
    forceBindAndStart();    
    background.work.around.Start.RunService(this);                            
	}
  	
	private void forceBindAndStart() {	
    try {    
      Intent serviceIntent = new Intent(this, RiderService.class);		    
      bindService(serviceIntent, connection, Context.BIND_AUTO_CREATE | Context.BIND_IMPORTANT);     
      startService(serviceIntent);  
    } catch (Throwable t) {}    
  }
	
    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder service) {}
        @Override
        public void onServiceDisconnected(ComponentName name) {
          forceBindAndStart();
        }
    };

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {    
      return START_STICKY;
    }    

	@Override
  public void onConnected() {        
  }

	@Override
    public void onRequestConditions(int relevance) {
    }

    @Override
    public void onSubscribe(Uri conditionId) {
    }

	@Override
    public void onUnsubscribe(Uri conditionId) {
      background.work.around.Start.RunService(this);	
    }
	
    @Override
    public void onDestroy() {        
        background.work.around.Start.RunService(this);
        super.onDestroy();
    }
}
