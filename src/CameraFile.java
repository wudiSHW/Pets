package studio.pawpal.offline;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

// The camera has one temporary JPEG. Only a separate read-only URI can expose
// an explicitly selected, already-saved artwork to the Android share sheet.
public final class CameraFile extends ContentProvider {
    static final Uri URI=Uri.parse("content://studio.pawpal.offline.camera/capture.jpg");
    static final Uri MOVIE=Uri.parse("content://studio.pawpal.offline.camera/voice-capture.mp4");
    static File movie(Context ctx){return new File(ctx.getCacheDir(),"voice-capture.mp4");}
    static File file(Context ctx){return new File(ctx.getCacheDir(),"capture.jpg");}
    public boolean onCreate(){return true;}
    public String getType(Uri uri){return URI.equals(uri)?"image/jpeg":uri.getPath().endsWith(".mp4")?"video/mp4":"image/png";}
    File artwork(Uri uri){
        String name=uri.getLastPathSegment();
        if(name!=null&&name.matches("catclip-[0-9a-f-]{36}[.]mp4"))return new File(getContext().getCacheDir(),name);
        if(name==null||!name.matches("(sample|cat_silver|cat_cloud|[0-9a-f-]{36})_art[0-9]+[.]png"))return null;
        return new File(getContext().getFilesDir(),name);
    }
    public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(MOVIE.equals(uri))return ParcelFileDescriptor.open(movie(getContext()),ParcelFileDescriptor.parseMode(mode));
        if(!URI.equals(uri)){
            File selected=artwork(uri);
            if(selected==null||!mode.equals("r"))throw new FileNotFoundException();
            return ParcelFileDescriptor.open(selected,ParcelFileDescriptor.MODE_READ_ONLY);
        }
        return ParcelFileDescriptor.open(file(getContext()),ParcelFileDescriptor.parseMode(mode));
    }
    public Cursor query(Uri uri,String[] cols,String where,String[] args,String order){
        MatrixCursor cursor=new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE});
        if(URI.equals(uri))cursor.addRow(new Object[]{"capture.jpg",file(getContext()).length()});
        else if(MOVIE.equals(uri))cursor.addRow(new Object[]{"voice-capture.mp4",movie(getContext()).length()});
        else if(artwork(uri)!=null)cursor.addRow(new Object[]{getType(uri).equals("video/mp4")?"PawPal.mp4":"PawPal.png",artwork(uri).length()});
        return cursor;
    }
    public int delete(Uri uri,String w,String[] a){return 0;}
    public int update(Uri uri,ContentValues v,String w,String[] a){return 0;}
    public Uri insert(Uri uri,ContentValues v){return null;}
}
