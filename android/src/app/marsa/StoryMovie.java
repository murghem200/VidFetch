package app.marsa;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import java.io.*;
import java.net.HttpURLConnection;
import static app.marsa.Lang.t;

/** Use only a separate, playable soundtrack provided for the exact story. */
final class StoryMovie {
    static void render(Context context, Transfers.Job job, File image, File out) throws Exception {
        if(!Instagram.file(job.storyAudio)||!Instagram.file(job.url))throw new IOException(t(R.string.story_no_sound));
        BitmapFactory.Options dimensions=new BitmapFactory.Options();
        dimensions.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(image.toString(),dimensions);
        if(dimensions.outHeight<=0||dimensions.outWidth<=0||(long)dimensions.outHeight*dimensions.outWidth>34000000)
            throw new IOException(t(R.string.image_unreadable_reopen_the_post_to));
        File audio=new File(image.getParentFile(),"sound.part");
        try{
            HttpURLConnection connection=Engine.open(job.storyAudio,job,0,"");
            try(InputStream input=connection.getInputStream();OutputStream target=new FileOutputStream(audio)){
                byte[] buf=new byte[32768];int size=0;
                for(int n;(n=input.read(buf))!=-1;){
                    job.check();
                    if((size+=n)>20000000)throw new IOException(t(R.string.story_no_sound));
                    target.write(buf,0,n);
                }
            }finally{connection.disconnect();job.http=null;}
            MediaMetadataRetriever probe=new MediaMetadataRetriever();
            long length;
            try{
                probe.setDataSource(audio.toString());
                length=Long.parseLong(probe.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
                if(length<=0||length>180000)throw new IOException(t(R.string.story_no_sound));
            }finally{probe.release();}
            job.duration=length/1000d;
            job.check();
            Engine.exec(context,job,image.getParentFile(),true,360,
                "-protocol_whitelist","file,pipe","-loop","1","-framerate","12","-i",image.toString(),
                "-protocol_whitelist","file,pipe","-i",audio.toString(),
                "-map","0:v:0","-map","1:a:0","-t",Double.toString(job.duration),
                "-vf","scale=trunc(iw/2)*2:trunc(ih/2)*2","-c:v","libx264","-preset","veryfast",
                "-tune","stillimage","-pix_fmt","yuv420p","-c:a","aac","-b:a","160k",
                "-movflags","+faststart","-shortest",out.toString());
        }finally{audio.delete();}
    }
}
