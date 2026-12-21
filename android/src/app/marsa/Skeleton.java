package app.marsa;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Rounded placeholders share a horizontal sweep, including pending thumbnail cells. */
final class Skeleton extends View {
    static final int TILE=0, GRID=1, STORY=2, FORMATS=3;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix=new Matrix();
    private final ValueAnimator motion=ValueAnimator.ofFloat(0,1);
    private final int shape,base,shine;
    private final float density;
    private LinearGradient gradient;

    Skeleton(Main a,int shape){
        super(a);this.shape=shape;density=getResources().getDisplayMetrics().density;
        base=a.dark?0xff37242e:0xffefe5e7;
        shine=a.dark?0xff50343e:0xfffaf2f1;
        motion.setRepeatCount(ValueAnimator.INFINITE);motion.setDuration(1440);
        motion.setInterpolator(new LinearInterpolator());
        motion.addUpdateListener(v->invalidate());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(ValueAnimator.areAnimatorsEnabled())motion.start();
    }
    protected void onDetachedFromWindow(){motion.cancel();super.onDetachedFromWindow();}
    protected void onSizeChanged(int w,int h,int oldW,int oldH){
        if(w>0)gradient=new LinearGradient(0,0,w*.82f,0,new int[]{base,shine,base},null,Shader.TileMode.CLAMP);
    }
    private void block(Canvas c,float x,float y,float w,float h,float radius){
        c.drawRoundRect(x,y,x+w,y+h,radius,radius,paint);
    }
    protected void onDraw(Canvas c){
        if(gradient==null)return;
        matrix.setTranslate((1-1.9f*(float)motion.getAnimatedValue())*getWidth(),0);
        gradient.setLocalMatrix(matrix);paint.setShader(gradient);
        int w=getWidth(),h=getHeight();float d=density;
        if(shape==TILE){block(c,0,0,w,h,12*d);return;}
        float bottom=h-64*d;
        if(shape==GRID){
            block(c,w*.63f,11*d,w*.37f,12*d,6*d);
            block(c,0,5*d,w*.25f,26*d,9*d);
            float size=(w-12*d)/3,cellH=(bottom-48*d)/2;
            for(int i=0;i<6;i++)block(c,(i%3)*(size+6*d),42*d+(i/3)*(cellH+6*d),size,cellH,12*d);
        }else if(shape==STORY){
            float width=bottom*.68f;
            block(c,(w-width)/2,5*d,width,bottom-5*d,15*d);
        }else{
            block(c,w*.32f,8*d,w*.68f,14*d,6*d);
            block(c,w*.63f,33*d,w*.37f,9*d,4*d);
            block(c,0,58*d,w,41*d,12*d);
            for(int k=0;k<2;k++){
                float y=116*d+k*59*d;
                block(c,w*.51f,y,w*.49f,13*d,6*d);
                block(c,w*.68f,y+21*d,w*.32f,9*d,4*d);
                block(c,0,y-3*d,38*d,38*d,13*d);
            }
        }
        block(c,0,h-49*d,w,49*d,16*d);
    }
}
