package com.zero.themelab;
import android.inputmethodservice.InputMethodService;
import android.content.*;
import android.view.*;
import android.view.inputmethod.*;
import android.text.InputType;
import android.widget.FrameLayout;
import com.zero.theme.engine.*;

/** Tiny test IME: only commits explicit key taps; never stores or sends typed text. */
public final class LabImeService extends InputMethodService {
    private SharedPreferences prefs;
    private KeyboardPreview keyboard;
    private FrameLayout root;
    private boolean arabic=false;
    private ThemeSpec active;
    private final SharedPreferences.OnSharedPreferenceChangeListener changes=(p,key)->{if(keyboard!=null)applyVisual();};
    @Override public void onCreate(){super.onCreate();prefs=getSharedPreferences("visual_v2",MODE_PRIVATE);arabic=prefs.getBoolean("arabic",false);prefs.registerOnSharedPreferenceChangeListener(changes);}
    @Override public View onCreateInputView(){
        root=new FrameLayout(this);keyboard=new KeyboardPreview(this);keyboard.setKeyListener(this::onKey);root.addView(keyboard,new FrameLayout.LayoutParams(-1,height()));applyVisual();return root;
    }
    private int height(){int dp=Math.max(160,Math.min(320,160+prefs.getInt("height",70)));int px=Math.round(dp*getResources().getDisplayMetrics().density);return Math.min(px,Math.round(getResources().getDisplayMetrics().heightPixels*.45f));}
    private void applyVisual(){
        if(keyboard==null)return;
        try{active=ThemeCodec.decode(prefs.getString("theme",""));}catch(Exception ex){active=ThemeSpec.presets()[0];}
        keyboard.setTheme(active);keyboard.setArabic(arabic);keyboard.setNumbers(prefs.getBoolean("numbers",true));keyboard.setLayoutMode(Math.max(0,Math.min(2,prefs.getInt("layout",0))));
        if(keyboard.getLayoutParams().height!=height()){keyboard.getLayoutParams().height=height();keyboard.requestLayout();}
    }
    @Override public void onStartInputView(EditorInfo info,boolean restarting){super.onStartInputView(info,restarting);if(keyboard!=null){applyVisual();int cls=info.inputType&InputType.TYPE_MASK_CLASS;keyboard.setPage(cls==InputType.TYPE_CLASS_NUMBER||cls==InputType.TYPE_CLASS_PHONE?1:0);keyboard.setShifted(!arabic&&(info.inputType&InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)!=0);}}
    @Override public boolean onEvaluateFullscreenMode(){return false;}
    private void onKey(String key){
        if(key.equals("SETTINGS")){Intent i=new Intent(this,LabActivity.class);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);return;}
        if(key.equals("NEXT_THEME")){ThemeSpec[] p=ThemeSpec.presets();int at=-1;for(int n=0;n<p.length;n++)if(p[n].id.equals(active.id)){at=n;break;}try{prefs.edit().putString("theme",ThemeCodec.encode(p[(at+1)%p.length])).apply();}catch(Exception ignored){}return;}
        if(key.equals("🌐")){arabic=!arabic;keyboard.setArabic(arabic);keyboard.setPage(0);keyboard.setShifted(false);return;}
        if(key.equals("⇧")){keyboard.setShifted(!keyboard.isShifted());return;}
        if(key.equals("?123")||key.equals("ABC")){keyboard.setPage(keyboard.getPage()==1?0:1);return;}
        if(key.equals("☺")){keyboard.setPage(keyboard.getPage()==2?0:2);return;}
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        if(key.equals("⌫")){if(!ic.deleteSurroundingTextInCodePoints(1,0))ic.deleteSurroundingText(1,0);return;}
        if(key.equals("↵")){EditorInfo info=getCurrentInputEditorInfo();int action=info==null?EditorInfo.IME_ACTION_NONE:info.imeOptions&EditorInfo.IME_MASK_ACTION;if(action!=EditorInfo.IME_ACTION_NONE&&action!=EditorInfo.IME_ACTION_UNSPECIFIED&&(info.imeOptions&EditorInfo.IME_FLAG_NO_ENTER_ACTION)==0&&ic.performEditorAction(action))return;ic.commitText("\n",1);return;}
        ic.commitText(key.equals("العربية")||key.equals("English")?" ":key,1);
        if(keyboard.isShifted()&&!arabic)keyboard.setShifted(false);
    }
    @Override public void onDestroy(){prefs.unregisterOnSharedPreferenceChangeListener(changes);super.onDestroy();}
}
