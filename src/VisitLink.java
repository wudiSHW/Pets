package studio.pawpal.offline;

import android.bluetooth.*;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** One secure paired RFCOMM channel. Only the socket worker owns reads. */
final class VisitLink {
    interface Events {
        void ready(String device,String code);
        void receive(String command,byte[] data);
        void lost();
    }
    static final UUID SERVICE=UUID.fromString("4bbedd25-f0d0-459a-97db-7e45e97deb4c");
    static final int LIMIT=96*1024;
    final BluetoothAdapter adapter;
    final Events events;
    final Handler main=new Handler(Looper.getMainLooper());
    final ExecutorService writer=Executors.newSingleThreadExecutor();
    volatile BluetoothServerSocket server;
    volatile BluetoothSocket socket;
    volatile boolean closed;
    final Semaphore slots=new Semaphore(16);
    VisitLink(BluetoothAdapter a,Events e){adapter=a;events=e;}
    void start(BluetoothDevice peer){
        new Thread(()->{
            try{
                if(peer==null){
                    server=adapter.listenUsingRfcommWithServiceRecord("PawPal",SERVICE);
                    if(closed)return;
                    socket=server.accept(90000);
                    server.close();
                }else{
                    socket=peer.createRfcommSocketToServiceRecord(SERVICE);
                    if(closed)return;
                    socket.connect();
                }
                if(closed)return;
                BluetoothDevice device=socket.getRemoteDevice();
                if(device.getBondState()!=BluetoothDevice.BOND_BONDED)throw new IOException();
                String name=device.getName();
                DataInputStream in=new DataInputStream(socket.getInputStream());
                DataOutputStream out=new DataOutputStream(socket.getOutputStream());
                long key=new java.security.SecureRandom().nextLong();
                out.writeUTF("paw/14");out.writeLong(key);out.flush();
                if(!"paw/14".equals(in.readUTF()))throw new IOException();
                long shared=key^in.readLong();
                String code=String.format(Locale.ROOT,"%06d",(shared&Long.MAX_VALUE)%1000000);
                main.post(()->{if(!closed)events.ready(name,code);});
                while(!closed){
                    String msg=in.readUTF();
                    int size=in.readInt();
                    if(msg.length()>512||size<0||size>LIMIT||size>0&&!msg.startsWith("pet|"))throw new IOException();
                    byte[] data=new byte[size];in.readFully(data);
                    slots.acquire();
                    main.post(()->{try{if(!closed)events.receive(msg,data);}finally{slots.release();}});
                }
            }catch(Exception end){fail();}
            finally{release();}
        },"visit-read").start();
    }
    void send(String text,byte[] bytes){
        if(closed)return;
        writer.execute(()->{
            try{
                DataOutputStream out=new DataOutputStream(socket.getOutputStream());
                out.writeUTF(text);out.writeInt(bytes==null?0:bytes.length);
                if(bytes!=null)out.write(bytes);
                out.flush();
            }catch(Exception ex){fail();}
        });
    }
    void fail(){main.post(()->{if(!closed)events.lost();});}
    void release(){
        try{if(server!=null)server.close();}catch(IOException ignored){}
        try{if(socket!=null)socket.close();}catch(IOException ignored){}
    }
    void close(){closed=true;release();writer.shutdownNow();}
}
