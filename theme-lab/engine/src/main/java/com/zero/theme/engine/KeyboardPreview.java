package com.zero.theme.engine;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;

/** Visual prototype only. Production adapter must supply actual key geometry and states. */
public final class KeyboardPreview extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path trail = new Path();
    private final ArrayList<RectF> keys = new ArrayList<>();
    private final ArrayList<String> labels = new ArrayList<>();
    private ThemeSpec theme=ThemeSpec.presets()[0];
    private boolean arabic=false, numbers=true, touching=false, moved=false;
    private int pressed=-1;
    private float downX,downY;
    private long released=0;
    private LinearGradient background;
    private Shader[] surfaces = new Shader[0];
    private float scale=1;
    public KeyboardPreview(Context context){super(context);setLayerType(View.LAYER_TYPE_NONE,null);setContentDescription("Interactive visual keyboard preview");}
    public void setTheme(ThemeSpec t){theme=t; rebuild();invalidate();}
    public void setArabic(boolean value){arabic=value; rebuild();invalidate();}
    public void setNumbers(boolean value){numbers=value; rebuild();invalidate();}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){rebuild();}
    private void row(String[] words,float y,float height,float left,float width){
        float unit=width/words.length, gap=theme.gap*scale;
        for(int i=0;i<words.length;i++){
            keys.add(new RectF(left+i*unit+gap/2,y+gap/2,left+(i+1)*unit-gap/2,y+height-gap/2));
            labels.add(words[i]);
        }
    }
    private void rebuild(){
        if(getWidth()==0||getHeight()==0)return;
        keys.clear();labels.clear();pressed=-1;trail.reset();released=0;touching=false;
        float w=getWidth(), h=getHeight();scale=Math.min(getResources().getDisplayMetrics().density,h/210f);
        float inset=8*scale, toolbar=35*scale, row=(h-toolbar-inset)/(numbers?5:4);
        background=new LinearGradient(0,0,w,h,theme.top,theme.bottom,Shader.TileMode.CLAMP);
        float y=toolbar;
        if(numbers){row("1 2 3 4 5 6 7 8 9 0".split(" "),y,row,inset,w-2*inset);y+=row;}
        String[][] lines=arabic?new String[][]{"ض ص ث ق ف غ ع ه خ ح ج".split(" "),"ش س ي ب ل ا ت ن م ك ط".split(" "),"⇧ ئ ء ؤ ر لا ى ة و ز ظ ⌫".split(" ")}:new String[][]{"Q W E R T Y U I O P".split(" "),"A S D F G H J K L".split(" "),"⇧ Z X C V B N M ⌫".split(" ")};
        for(int i=0;i<lines.length;i++){float pad=(!arabic&&i==1)?w*.044f:0;row(lines[i],y,row,inset+pad,w-2*(inset+pad));y+=row;}
        float[] weights={1.15f,.8f,.8f,4.5f,.8f,1.25f};String[] bottom={"?123","☺","🌐",arabic?"العربية":"English",",","↵"};
        float x=inset,unit=(w-2*inset)/9.3f,gap=theme.gap*scale;
        for(int i=0;i<weights.length;i++){float end=x+unit*weights[i];keys.add(new RectF(x+gap/2,y+gap/2,end-gap/2,y+row-gap/2));labels.add(bottom[i]);x=end;}
        surfaces=new Shader[keys.size()];
        for(int i=0;i<keys.size();i++){RectF r=keys.get(i);int c=labels.get(i).equals("↵")?theme.accent:theme.key;float alpha=labels.get(i).equals("↵")?1:theme.opacity;
            surfaces[i]=new LinearGradient(0,r.top,0,r.bottom,withAlpha(c,Math.min(1,alpha+theme.gleam*.12f)),withAlpha(c,alpha*(1-theme.gleam*.25f)),Shader.TileMode.CLAMP);}
    }
    private static int withAlpha(int c,float a){return (c&0xffffff)|(Math.round(255*Math.max(0,Math.min(1,a)))<<24);}
    private void color(int c){p.setShader(null);p.setColor(c);p.setStyle(Paint.Style.FILL);}
    private void text(Canvas c,String s,float x,float y,float size,int color){color(color);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(background==null)return;
        p.setShader(background);p.setAlpha(255);c.drawRect(0,0,getWidth(),getHeight(),p);p.setShader(null);
        float toolbar=35*scale,w=getWidth(),round=theme.radius*scale;
        color(withAlpha(theme.key,theme.opacity*.55f));c.drawRoundRect(8*scale,4*scale,w-8*scale,toolbar-3*scale,round,round,p);
        text(c,"⊞",24*scale,toolbar/2,16*scale,theme.text);
        text(c,arabic?"مرحبا":"Hello",w*.29f,toolbar/2,13*scale,theme.text);
        text(c,arabic?"كيف":"Zero",w*.5f,toolbar/2,13*scale,theme.text);
        text(c,arabic?"الحال":"Keyboard",w*.71f,toolbar/2,13*scale,theme.text);
        text(c,"♩",w-24*scale,toolbar/2,17*scale,theme.text);
        for(int i=0;i<keys.size();i++){
            RectF r=keys.get(i);float corner=Math.min(round,Math.min(r.width(),r.height())/2);
            p.setStyle(Paint.Style.FILL);p.setAlpha(255);p.setShader(surfaces[i]);c.drawRoundRect(r,corner,corner,p);p.setShader(null);
            color(withAlpha(theme.edge,.14f+theme.gleam*.48f));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,scale*.7f));c.drawRoundRect(r,corner,corner,p);p.setStyle(Paint.Style.FILL);
            if(i==pressed&&touching&&!moved){color(withAlpha(theme.accent,.5f));c.drawRoundRect(r,corner,corner,p);}
            String s=labels.get(i);int ink=s.equals("↵")?(Color.luminance(theme.accent)>.45?Color.BLACK:Color.WHITE):theme.text;
            text(c,s,r.centerX(),r.centerY(),Math.min(19*scale,r.width()/(s.length()>3?3.5f:1.25f)),ink);
        }
        float fade=touching?1:Math.max(0,1-(android.os.SystemClock.uptimeMillis()-released)/350f);
        if((touching||released>0)&&moved&&fade>0){color(withAlpha(theme.accent,.85f*fade));p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeWidth(4*scale);c.drawPath(trail,p);p.setStyle(Paint.Style.FILL);if(!touching)postInvalidateOnAnimation();}
        if(touching&&!moved&&pressed>=0){RectF r=keys.get(pressed);float pw=Math.max(r.width(),38*scale),cx=Math.max(pw/2,Math.min(w-pw/2,r.centerX())),py=Math.max(0,r.top-35*scale);
            color(theme.bottom);c.drawRoundRect(cx-pw/2,py,cx+pw/2,py+34*scale,10*scale,10*scale,p);text(c,labels.get(pressed),cx,py+17*scale,18*scale,theme.text);}
    }
    @Override public boolean onTouchEvent(MotionEvent e){float x=e.getX(),y=e.getY();
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN: touching=true;moved=false;released=0;downX=x;downY=y;trail.reset();trail.moveTo(x,y);pressed=-1;for(int i=0;i<keys.size();i++)if(keys.get(i).contains(x,y)){pressed=i;break;}getParent().requestDisallowInterceptTouchEvent(true);invalidate();return true;
            case MotionEvent.ACTION_MOVE: if(!touching)return false;if(Math.hypot(x-downX,y-downY)>8*scale)moved=true;if(moved)trail.lineTo(x,y);invalidate();return true;
            case MotionEvent.ACTION_UP: touching=false;released=android.os.SystemClock.uptimeMillis();pressed=-1;getParent().requestDisallowInterceptTouchEvent(false);if(!moved)performClick();invalidate();return true;
            case MotionEvent.ACTION_CANCEL:touching=false;pressed=-1;released=0;trail.reset();getParent().requestDisallowInterceptTouchEvent(false);invalidate();return true;
            default:return true;
        }
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
