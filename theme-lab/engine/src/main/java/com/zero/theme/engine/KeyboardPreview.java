package com.zero.theme.engine;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;

/** Shared visual surface for lab preview and lightweight IME; no dictionary or recognizer. */
public final class KeyboardPreview extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path trail = new Path();
    private final ArrayList<RectF> keys = new ArrayList<>();
    private final ArrayList<String> labels = new ArrayList<>();
    private ThemeSpec theme=ThemeSpec.presets()[0];
    private boolean arabic=false, numbers=true, touching=false, moved=false;
    private int layout=0, toolbarMode=0, page=0;
    private boolean shifted=false, live=false;
    public interface KeyListener { void onKey(String key); }
    private KeyListener listener;
    public void setKeyListener(KeyListener value){listener=value;live=value!=null;invalidate();}
    public void setShifted(boolean value){if(shifted!=value){shifted=value;rebuild();invalidate();}}
    public void setPage(int value){if(page!=value){page=value;rebuild();invalidate();}}
    public boolean isShifted(){return shifted;}
    public int getPage(){return page;}
    private float leftBound,rightBound,lastX,lastY;
    private Shader ambient;
    private int[] inks=new int[0];
    private final Typeface typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private int pressed=-1;
    private float downX,downY;
    private long released=0;
    private LinearGradient background;
    private Shader[] surfaces = new Shader[0];
    private float scale=1;
    public KeyboardPreview(Context context){super(context);setLayerType(View.LAYER_TYPE_NONE,null);setContentDescription("Interactive visual keyboard preview");}
    public void setTheme(ThemeSpec t){theme=t; rebuild();invalidate();}
    public void setArabic(boolean value){if(arabic!=value){arabic=value;rebuild();invalidate();}}
    public void setNumbers(boolean value){if(numbers!=value){numbers=value;rebuild();invalidate();}}
    public void setLayoutMode(int value){if(layout!=value){layout=value;rebuild();invalidate();}}
    public void setToolbarMode(int value){toolbarMode=value;invalidate();}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){rebuild();}
    private void row(String[] words,float y,float height,float left,float width){
        float centerGap=layout==1?width*.13f:0;
        float unit=(width-centerGap)/words.length, gap=Math.min(theme.gap*scale,unit*.45f);
        for(int i=0;i<words.length;i++){
            float offset=i>=((words.length+1)/2)?centerGap:0;
            keys.add(new RectF(left+i*unit+offset+gap/2,y+gap/2,left+(i+1)*unit+offset-gap/2,y+height-gap/2));
            labels.add(words[i]);
        }
    }
    private void rebuild(){
        if(getWidth()==0||getHeight()==0)return;
        keys.clear();labels.clear();pressed=-1;trail.reset();released=0;touching=false;
        float w=getWidth(), h=getHeight();scale=Math.min(getResources().getDisplayMetrics().density,h/210f);
        leftBound=layout==2?w*.15f:0;rightBound=layout==2?w*.85f:w;
        float inset=8*scale+leftBound, toolbar=35*scale, row=(h-toolbar-8*scale)/(numbers?5:4);
        background=new LinearGradient(0,0,w,h,theme.top,theme.bottom,Shader.TileMode.CLAMP);
        ambient=new RadialGradient(w*.75f,h*.08f,Math.max(w,h)*.8f,withAlpha(theme.accent,.35f*theme.ambient),withAlpha(theme.accent,0),Shader.TileMode.CLAMP);
        float y=toolbar;
        if(numbers){row("1 2 3 4 5 6 7 8 9 0".split(" "),y,row,inset,w-2*inset);y+=row;}
        String[][] lines;
        if(page==1)lines=new String[][]{"! @ # $ % ^ & * ( )".split(" "),"- _ + = / : ; \" ' ?".split(" "),"[ ] { } < > . ، ؛ ⌫".split(" ")};
        else if(page==2)lines=new String[][]{"😀 😁 😂 🤣 😊 😍 😎 🤔 😢 😭".split(" "),"👍 👎 🙏 👏 ❤️ 💙 🔥 ✨ 🎉 ✅".split(" "),"🙂 🙃 😉 😅 😴 💯 🌹 ⭐ ⌫".split(" ")};
        else if(arabic)lines=shifted?new String[][]{"َ ً ُ ٌ ِ ٍ ْ ّ أ إ آ".split(" "),"ش س ي ب ل ا ت ن م ك ط".split(" "),"⇧ ئ ء ؤ ر لا ى ة و ز ظ ⌫".split(" ")}:new String[][]{"ض ص ث ق ف غ ع ه خ ح ج د".split(" "),"ش س ي ب ل ا ت ن م ك ط ذ".split(" "),"⇧ ئ ء ؤ ر لا ى ة و ز ظ ⌫".split(" ")};
        else lines=shifted?new String[][]{"Q W E R T Y U I O P".split(" "),"A S D F G H J K L".split(" "),"⇧ Z X C V B N M ⌫".split(" ")}:new String[][]{"q w e r t y u i o p".split(" "),"a s d f g h j k l".split(" "),"⇧ z x c v b n m ⌫".split(" ")};
        for(int i=0;i<lines.length;i++){float pad=(!arabic&&i==1)?w*.044f:0;row(lines[i],y,row,inset+pad,w-2*(inset+pad));y+=row;}
        String language=arabic?"العربية":"English";
        float[] weights=layout==1?new float[]{1.15f,.8f,.8f,1.9f,1.9f,.8f,1.25f}:new float[]{1.15f,.8f,.8f,4.5f,.8f,1.25f};
        String[] bottom=layout==1?new String[]{page==1?"ABC":"?123","☺","🌐",language,language,arabic?"،":".","↵"}:new String[]{page==1?"ABC":"?123","☺","🌐",language,arabic?"،":".","↵"};
        float centerGap=layout==1?(w-2*inset)*.13f:0,total=0;for(float weight:weights)total+=weight;
        float x=inset,unit=(w-2*inset-centerGap)/total,gap=Math.min(theme.gap*scale,unit*.35f);
        for(int i=0;i<weights.length;i++){if(layout==1&&i==4)x+=centerGap;float end=x+unit*weights[i];keys.add(new RectF(x+gap/2,y+gap/2,end-gap/2,y+row-gap/2));labels.add(bottom[i]);x=end;}
        surfaces=new Shader[keys.size()];inks=new int[keys.size()];
        for(int i=0;i<keys.size();i++){RectF r=keys.get(i);boolean action=labels.get(i).equals("↵");surfaces[i]=MaterialRenderer.surface(theme,r,action);int bg=ThemeSpec.mix(theme.top,theme.bottom,r.centerY()/h);int surface=action?theme.accent:ThemeSpec.mix(bg,theme.key,theme.opacity);inks[i]=ThemeSpec.readableInk(theme.text,surface);}
    }
    private static int withAlpha(int c,float a){return (c&0xffffff)|(Math.round(255*Math.max(0,Math.min(1,a)))<<24);}
    private void color(int c){p.setShader(null);p.setColor(c);p.setStyle(Paint.Style.FILL);}
    private void text(Canvas c,String s,float x,float y,float size,int color){color(color);p.setTypeface(typeface);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(background==null)return;
        color(0xff10151e);c.drawRect(0,0,getWidth(),getHeight(),p);p.setShader(background);p.setAlpha(255);c.drawRoundRect(leftBound,0,rightBound,getHeight(),12*scale,12*scale,p);p.setShader(ambient);c.drawRoundRect(leftBound,0,rightBound,getHeight(),12*scale,12*scale,p);p.setShader(null);
        float toolbar=35*scale,w=getWidth(),round=theme.radius*scale;
        color(withAlpha(theme.key,theme.opacity*.55f));c.drawRoundRect(leftBound+8*scale,4*scale,rightBound-8*scale,toolbar-3*scale,round,round,p);
        int toolbarInk=ThemeSpec.readableInk(theme.text,ThemeSpec.mix(theme.top,theme.key,theme.opacity*.55f));
        text(c,"⊞",leftBound+24*scale,toolbar/2,16*scale,toolbarInk);
        if(live){text(c,theme.id,w*.5f,toolbar/2,14*scale,toolbarInk);text(c,"›",rightBound-24*scale,toolbar/2,24*scale,toolbarInk);}
        else if(toolbarMode==0){text(c,arabic?"مرحبا":"Hello",w*.34f,toolbar/2,13*scale,toolbarInk);text(c,arabic?"كيف":"Zero",w*.5f,toolbar/2,13*scale,toolbarInk);text(c,arabic?"الحال":"Keyboard",w*.66f,toolbar/2,13*scale,toolbarInk);}
        else if(toolbarMode==1){text(c,"☺     ▤     ✎     ⚙",w*.5f,toolbar/2,17*scale,toolbarInk);}
        else {float center=w*.5f;for(int i=-8;i<=8;i++){float bar=(4+((i*i+7)%13))*scale;color(withAlpha(theme.accent,.9f));c.drawRoundRect(center+i*5*scale,toolbar/2-bar/2,center+i*5*scale+2*scale,toolbar/2+bar/2,scale,scale,p);}}
        if(!live){color(toolbarInk);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f*scale);float mx=rightBound-24*scale;c.drawRoundRect(mx-3*scale,8*scale,mx+3*scale,20*scale,3*scale,3*scale,p);c.drawArc(mx-6*scale,12*scale,mx+6*scale,25*scale,0,180,false,p);c.drawLine(mx,25*scale,mx,28*scale,p);p.setStyle(Paint.Style.FILL);}
        for(int i=0;i<keys.size();i++){
            RectF r=keys.get(i);float corner=Math.min(round,Math.min(r.width(),r.height())/2);
            if(theme.depth>0){color(withAlpha(0xff000000,.28f*theme.depth));c.drawRoundRect(r.left,r.top+2*scale*theme.depth,r.right,r.bottom+2*scale*theme.depth,corner,corner,p);}
            p.setStyle(Paint.Style.FILL);p.setAlpha(255);p.setShader(surfaces[i]);c.drawRoundRect(r,corner,corner,p);p.setShader(null);
            color(withAlpha(theme.edge,(theme.material==ThemeSpec.Material.NEON?.55f:.10f)+theme.gleam*.38f));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,scale*.7f));c.drawRoundRect(r,corner,corner,p);p.setStyle(Paint.Style.FILL);
            if(i==pressed&&touching&&!moved){color(withAlpha(theme.accent,.5f));c.drawRoundRect(r,corner,corner,p);}
            String s=labels.get(i);text(c,s,r.centerX(),r.centerY(),Math.min(19*scale*theme.fontScale,r.width()/(s.length()>3?3.5f:1.25f)),inks[i]);
        }
        float fade=touching?1:(theme.trailMs==0?0:Math.max(0,1-(android.os.SystemClock.uptimeMillis()-released)/(float)theme.trailMs));
        if((touching||released>0)&&moved&&fade>0){color(withAlpha(theme.accent,.85f*fade));p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeWidth((theme.trailWidth+5)*scale);p.setColor(withAlpha(theme.accent,.16f*fade));c.drawPath(trail,p);p.setStrokeWidth(theme.trailWidth*scale);p.setColor(withAlpha(theme.accent,.95f*fade));c.drawPath(trail,p);p.setStyle(Paint.Style.FILL);if(!touching)postInvalidateOnAnimation();}
        if(touching&&!moved&&pressed>=0){RectF r=keys.get(pressed);float pw=Math.max(r.width(),38*scale),cx=Math.max(pw/2,Math.min(w-pw/2,r.centerX())),py=Math.max(0,r.top-35*scale);
            color(theme.bottom);c.drawRoundRect(cx-pw/2,py,cx+pw/2,py+34*scale,10*scale,10*scale,p);text(c,labels.get(pressed),cx,py+17*scale,18*scale,theme.text);}
    }
    @Override public boolean onTouchEvent(MotionEvent e){float x=e.getX(),y=e.getY();
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN: touching=true;moved=false;released=0;downX=x;downY=y;lastX=x;lastY=y;trail.reset();trail.moveTo(x,y);pressed=-1;for(int i=0;i<keys.size();i++)if(keys.get(i).contains(x,y)){pressed=i;break;}getParent().requestDisallowInterceptTouchEvent(true);invalidate();return true;
            case MotionEvent.ACTION_MOVE: if(!touching)return false;if(Math.hypot(x-downX,y-downY)>8*scale)moved=true;if(moved){trail.quadTo(lastX,lastY,(lastX+x)/2,(lastY+y)/2);lastX=x;lastY=y;}invalidate();return true;
            case MotionEvent.ACTION_UP: if(moved)trail.lineTo(x,y);touching=false;released=android.os.SystemClock.uptimeMillis();String chosen=pressed>=0&&keys.get(pressed).contains(x,y)?labels.get(pressed):null;pressed=-1;getParent().requestDisallowInterceptTouchEvent(false);if(!moved){performClick();if(listener!=null){if(chosen!=null)listener.onKey(chosen);else if(y<35*scale&&x>=leftBound&&x<=rightBound){if(x<leftBound+60*scale)listener.onKey("SETTINGS");else if(x>rightBound-60*scale)listener.onKey("NEXT_THEME");}}}invalidate();return true;
            case MotionEvent.ACTION_CANCEL:touching=false;pressed=-1;released=0;trail.reset();getParent().requestDisallowInterceptTouchEvent(false);invalidate();return true;
            default:return true;
        }
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
