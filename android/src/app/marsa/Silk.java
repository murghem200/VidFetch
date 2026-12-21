package app.marsa;
import android.graphics.*;
import android.graphics.drawable.Drawable;
final class Silk extends Drawable{
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wave=new Path();
    public void draw(Canvas c){
        Rect b=getBounds();if(b.width()<=0)return;
        c.save();c.translate(b.left,b.top);c.scale(b.width()/320f,b.height()/180f);
        wave.reset();wave.addRoundRect(0,0,320,180,23,23,Path.Direction.CW);c.clipPath(wave);
        p.setShader(new LinearGradient(0,170,265,-18,new int[]{0xff3d0b22,0xff731134,0xff982444,0xff5c1029},null,Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);c.drawRect(0,0,320,180,p);
        p.setShader(new RadialGradient(52,-7,182,0xffbd405c,0x00832241,Shader.TileMode.CLAMP));c.drawRect(0,0,320,180,p);
        p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.72f);
        for(int i=0;i<47;i++){
            float t=i/46f;
            wave.reset();wave.moveTo(-6,9+t*110);wave.cubicTo(63,84+t*27,100,-61+t*144,228-t*28,-17);
            p.setColor(Color.argb((int)(13+72*Math.pow(1-t,3)),255,203,159));c.drawPath(wave,p);
        }
        c.restore();
    }
    public void setAlpha(int n){}
    public void setColorFilter(ColorFilter f){}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
