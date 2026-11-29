package com.zero.themelab;
import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.widget.*;
import android.view.View;
import android.view.Gravity;
import com.zero.theme.engine.*;

public final class LabActivity extends Activity {
    private final ThemeSpec[] presets=ThemeSpec.presets();
    private KeyboardPreview preview;
    private Spinner themes;
    private SeekBar opacity,radius,gap,gleam,height;
    private TextView details;
    private Switch arabic,numbers;
    private boolean updating;
    private SharedPreferences prefs;
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);prefs=getSharedPreferences("visual_v1",MODE_PRIVATE);
        ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(16),dp(16),dp(24));root.setBackgroundColor(0xff10151e);scroll.addView(root);setContentView(scroll);
        TextView title=new TextView(this);title.setText("ZERO / THEME LAB");title.setTextSize(24);title.setTextColor(Color.WHITE);root.addView(title);
        TextView note=new TextView(this);note.setText("Independent visual sandbox • No IME or network");note.setTextColor(0xffabb8ca);root.addView(note);
        preview=new KeyboardPreview(this);root.addView(preview,new LinearLayout.LayoutParams(-1,dp(240)));
        themes=new Spinner(this);String[] names=new String[presets.length];for(int i=0;i<names.length;i++)names[i]=presets[i].id;
        ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names);themes.setAdapter(a);root.addView(themes);
        details=new TextView(this);details.setTextColor(0xffdbe7f5);root.addView(details);
        opacity=slider(root,"Key opacity",100);radius=slider(root,"Corner radius",24);gap=slider(root,"Key gap",12);gleam=slider(root,"Glass gleam",100);height=slider(root,"Keyboard height",160);
        LinearLayout toggles=new LinearLayout(this);toggles.setGravity(Gravity.CENTER_VERTICAL);root.addView(toggles);
        arabic=new Switch(this);arabic.setText("Arabic");toggles.addView(arabic,new LinearLayout.LayoutParams(0,-2,1));numbers=new Switch(this);numbers.setText("Number row");toggles.addView(numbers,new LinearLayout.LayoutParams(0,-2,1));
        Button reset=new Button(this);reset.setText("Reset to preset");root.addView(reset);
        updating=true;int idx=Math.max(0,Math.min(presets.length-1,prefs.getInt("preset",0)));themes.setSelection(idx);
        ThemeSpec t=presets[idx];opacity.setProgress(prefs.getInt("opacity",Math.round(t.opacity*100)));radius.setProgress(prefs.getInt("radius",Math.round(t.radius)));gap.setProgress(prefs.getInt("gap",Math.round(t.gap)));gleam.setProgress(prefs.getInt("gleam",Math.round(t.gleam*100)));height.setProgress(prefs.getInt("height",60));arabic.setChecked(prefs.getBoolean("arabic",false));numbers.setChecked(prefs.getBoolean("numbers",true));updating=false;
        themes.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){boolean first=true;public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(first){first=false;if(pos==idx)return;}applyPreset();}public void onNothingSelected(AdapterView<?> p){}});
        arabic.setOnCheckedChangeListener((v,on)->refresh());numbers.setOnCheckedChangeListener((v,on)->refresh());reset.setOnClickListener(v->applyPreset());refresh();
    }
    private SeekBar slider(LinearLayout root,String label,int max){TextView t=new TextView(this);t.setText(label);t.setTextColor(0xffdbe7f5);root.addView(t);SeekBar s=new SeekBar(this);s.setMax(max);s.setContentDescription(label);root.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar bar,int progress,boolean user){if(user&&!updating)refresh();}public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){}});return s;}
    private void applyPreset(){if(updating)return;ThemeSpec t=presets[Math.max(0,themes.getSelectedItemPosition())];updating=true;opacity.setProgress(Math.round(t.opacity*100));radius.setProgress(Math.round(t.radius));gap.setProgress(Math.round(t.gap));gleam.setProgress(Math.round(t.gleam*100));updating=false;refresh();}
    private void refresh(){if(updating||numbers==null)return;int i=Math.max(0,themes.getSelectedItemPosition());ThemeSpec t=presets[i].customize(opacity.getProgress()/100f,radius.getProgress(),gap.getProgress(),gleam.getProgress()/100f);preview.setTheme(t);preview.setArabic(arabic.isChecked());preview.setNumbers(numbers.isChecked());
        int h=180+height.getProgress();android.view.ViewGroup.LayoutParams lp=preview.getLayoutParams();if(lp.height!=dp(h)){lp.height=dp(h);preview.setLayoutParams(lp);}
        details.setText(t.id+"  •  "+opacity.getProgress()+"%  /  R"+radius.getProgress()+"  /  G"+gap.getProgress()+"  /  H"+h+"dp");
        prefs.edit().putInt("preset",i).putInt("opacity",opacity.getProgress()).putInt("radius",radius.getProgress()).putInt("gap",gap.getProgress()).putInt("gleam",gleam.getProgress()).putInt("height",height.getProgress()).putBoolean("arabic",arabic.isChecked()).putBoolean("numbers",numbers.isChecked()).apply();
    }
}
