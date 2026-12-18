package studio.pawpal.offline;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.os.*;
import java.util.*;
import java.util.function.IntConsumer;

/** Advertise a new random service UUID for each accepted visit. No profile data. */
final class Nearby {
    final Handler handler=new Handler(Looper.getMainLooper());
    BluetoothLeScanner scanner;
    BluetoothLeAdvertiser advertiser;
    final IntConsumer result;
    final Proximity filter=new Proximity();
    boolean stopped;
    Nearby(IntConsumer cb){result=cb;}
    final AdvertiseCallback beacon=new AdvertiseCallback(){
        public void onStartFailure(int code){report(-1);}
    };
    final ScanCallback scan=new ScanCallback(){
        public void onScanFailed(int code){report(-1);}
        public void onScanResult(int type,ScanResult r){
            handler.post(()->{
                if(stopped)return;
                int level=filter.sample(r.getRssi(),SystemClock.elapsedRealtime());
                if(level>=0)report(level);
            });
        }
    };
    void report(int n){if(!stopped)result.accept(n);}
    void start(BluetoothAdapter a,UUID id,boolean host){
        ParcelUuid uuid=new ParcelUuid(id);
        try{
            if(host){
                advertiser=a.getBluetoothLeAdvertiser();
                advertiser.startAdvertising(new AdvertiseSettings.Builder().setConnectable(false)
                    .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                    .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM).build(),
                    new AdvertiseData.Builder().addServiceUuid(uuid).build(),beacon);
            }else{
                scanner=a.getBluetoothLeScanner();
                scanner.startScan(Collections.singletonList(new ScanFilter.Builder().setServiceUuid(uuid).build()),
                    new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),scan);
            }
        }catch(RuntimeException e){report(-1);}
    }
    void stop(){
        stopped=true;
        try{
            if(scanner!=null)scanner.stopScan(scan);
            if(advertiser!=null)advertiser.stopAdvertising(beacon);
        }catch(RuntimeException ignored){}
    }
}
