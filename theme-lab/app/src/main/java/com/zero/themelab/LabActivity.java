package com.zero.themelab;
import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;
import android.view.*;
import com.zero.theme.engine.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class LabActivity extends Activity {
    private static final int OPEN=21,SAVE=22;
    private final ThemeSpec[] presets=ThemeSpec.presets();
    private KeyboardPreview preview;
    private ThemeSpec current=presets[0];
    private TextView detail;
    private LinearLayout controls;
    private SeekBar[] sliders=new SeekBar[9];
    private Spinner materials,layout,toolbar;
    private Switch arabic,numbers;
    private SharedPreferences prefs;
    private boolean updating;
    private String pendingExport;
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    private void heading(String s){TextView t=label(s,16,0xff8ed9ff);t.setPadding(0,dp(18),0,dp(5));controls.addView(t);}
    private GradientDrawable panel(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(12));return d;}
    private void button(LinearLayout root,String s,View.OnClickListener listener){Button b=new Button(this);b.setAllCaps(false);b.setText(s);root.addView(b,new LinearLayout.LayoutParams(-1,-2));b.setOnClickListener(listener);}
    private Spinner spinner(String[] names){Spinner sp=new Spinner(this);ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names);sp.setAdapter(ad);return sp;}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);prefs=getSharedPreferences("visual_v2",MODE_PRIVATE);
        try{current=ThemeCodec.decode(prefs.getString("theme",""));}catch(Exception ignored){}
        LinearLayout root=column();root.setPadding(dp(16),dp(12),dp(16),dp(12));root.setBackgroundColor(0xff10151e);setContentView(root);
        getWindow().setStatusBarColor(0xff10151e);getWindow().setNavigationBarColor(0xff10151e);
        root.addView(label("ZERO  /  VISUAL LAB",25,Color.WHITE));root.addView(label("Live keyboard studio · Offline · v0.3",13,0xffa9b7ca));
        LinearLayout body=new LinearLayout(this);boolean wide=getResources().getConfiguration().screenWidthDp>=840;body.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout stage=column();stage.setPadding(0,dp(12),wide?dp(12):0,dp(8));body.addView(stage,wide?new LinearLayout.LayoutParams(0,-1,1.35f):new LinearLayout.LayoutParams(-1,-2));
        preview=new KeyboardPreview(this);stage.addView(preview,new LinearLayout.LayoutParams(-1,dp(230)));detail=label("",12,0xffc1cddd);stage.addView(detail);
        LinearLayout setup=new LinearLayout(this);stage.addView(setup);Button enable=new Button(this);enable.setText("1 · Enable");setup.addView(enable,new LinearLayout.LayoutParams(0,-2,1));enable.setOnClickListener(v->startActivity(new Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)));Button pick=new Button(this);pick.setText("2 · Select");setup.addView(pick,new LinearLayout.LayoutParams(0,-2,1));pick.setOnClickListener(v->((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        EditText test=new EditText(this);test.setHint("3 · Type here / جرّب الكتابة هنا");test.setSingleLine(true);test.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);test.setSaveEnabled(false);test.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);stage.addView(test);stage.setFocusableInTouchMode(true);stage.requestFocus();
        ScrollView sc=new ScrollView(this);body.addView(sc,wide?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));controls=column();controls.setPadding(dp(8),0,dp(8),dp(24));sc.addView(controls);
        heading("01  /  Collection");
        LinearLayout collection=new LinearLayout(this);collection.setOrientation(LinearLayout.HORIZONTAL);HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);hs.addView(collection);controls.addView(hs);
        for(ThemeSpec t:presets){TextView sw=label(t.id,13,ThemeSpec.readableInk(t.text,t.bottom));sw.setGravity(Gravity.CENTER);sw.setPadding(dp(12),dp(12),dp(12),dp(12));sw.setBackground(panel(t.bottom));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(54));lp.setMargins(0,0,dp(8),0);collection.addView(sw,lp);sw.setOnClickListener(v->{current=t;sync();refresh();});}
        heading("02  /  Material and light");
        String[] names=java.util.Arrays.stream(ThemeSpec.Material.values()).map(Enum::name).toArray(String[]::new);materials=spinner(names);controls.addView(materials);
        sliders[0]=slider("Key opacity",100);sliders[1]=slider("Corner radius",24);sliders[2]=slider("Key spacing",12);sliders[3]=slider("Surface reflection",100);sliders[4]=slider("Depth",100);sliders[5]=slider("Ambient light",100);
        button(controls,"Edit palette · six colors",v->palette());
        heading("03  /  Typography and motion");
        sliders[6]=slider("Trail width",9);sliders[7]=slider("Trail fade (× 10 ms)",120);sliders[8]=slider("Text scale (70–130%)",60);
        heading("04  /  Layout and toolbar");
        layout=spinner(new String[]{"Full width","Split","Floating (fixed center)"});controls.addView(layout);
        toolbar=spinner(new String[]{"Suggestions","Tools","Voice waveform (static)"});controls.addView(toolbar);
        arabic=new Switch(this);arabic.setText("Arabic visual layout");controls.addView(arabic);numbers=new Switch(this);numbers.setText("Number row");controls.addView(numbers);
        SeekBar height=slider("Preview height (160–320 dp)",160);
        height.setProgress(Math.max(0,Math.min(160,prefs.getInt("height",70))));
        height.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int n,boolean user){resize(n);if(user)prefs.edit().putInt("height",n).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        heading("05  /  Theme files");
        button(controls,"Export .zero-theme.json",v->exportTheme());button(controls,"Import theme file",v->openTheme());
        button(controls,"Reset collection",v->{current=presets[0];sync();refresh();});
        updating=true;arabic.setChecked(prefs.getBoolean("arabic",false));numbers.setChecked(prefs.getBoolean("numbers",true));layout.setSelection(Math.max(0,Math.min(2,prefs.getInt("layout",0))));toolbar.setSelection(Math.max(0,Math.min(2,prefs.getInt("toolbar",0))));updating=false;
        sync();resize(height.getProgress());materials.setOnItemSelectedListener(selection());layout.setOnItemSelectedListener(selection());toolbar.setOnItemSelectedListener(selection());arabic.setOnCheckedChangeListener((v,on)->refresh());numbers.setOnCheckedChangeListener((v,on)->refresh());refresh();
    }
    private AdapterView.OnItemSelectedListener selection(){return new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int n,long id){refresh();}public void onNothingSelected(AdapterView<?> p){}};}
    private void resize(int n){ViewGroup.LayoutParams lp=preview.getLayoutParams();lp.height=dp(160+n);preview.setLayoutParams(lp);}
    private SeekBar slider(String name,int max){TextView t=label(name,13,0xffdbe7f5);controls.addView(t);SeekBar s=new SeekBar(this);s.setMax(max);s.setContentDescription(name);controls.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){if(user)refresh();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});return s;}
    private void sync(){updating=true;materials.setSelection(current.material.ordinal());int[] values={Math.round(current.opacity*100),Math.round(current.radius),Math.round(current.gap),Math.round(current.gleam*100),Math.round(current.depth*100),Math.round(current.ambient*100),Math.round(current.trailWidth)-1,current.trailMs/10,Math.round(current.fontScale*100)-70};for(int i=0;i<values.length;i++)sliders[i].setProgress(values[i]);updating=false;}
    private int n(int i){return sliders[i].getProgress();}
    private void refresh(){if(updating||toolbar==null||numbers==null||sliders[8]==null)return;
        int m=Math.max(0,materials.getSelectedItemPosition());current=current.customize(ThemeSpec.Material.values()[m],n(0)/100f,n(1),n(2),n(3)/100f,n(4)/100f,n(5)/100f,n(6)+1,n(7)*10,(n(8)+70)/100f);
        preview.setTheme(current);preview.setArabic(arabic.isChecked());preview.setNumbers(numbers.isChecked());preview.setLayoutMode(layout.getSelectedItemPosition());preview.setToolbarMode(toolbar.getSelectedItemPosition());
        float hz=getWindowManager().getDefaultDisplay().getRefreshRate();detail.setText(current.id+" · "+current.material+" · "+n(0)+"% opacity · display "+Math.round(hz)+" Hz (not measured FPS)");
        try{prefs.edit().putString("theme",ThemeCodec.encode(current)).putBoolean("arabic",arabic.isChecked()).putBoolean("numbers",numbers.isChecked()).putInt("layout",layout.getSelectedItemPosition()).putInt("toolbar",toolbar.getSelectedItemPosition()).apply();}catch(Exception ignored){}
    }
    private void palette(){LinearLayout c=column();c.setPadding(dp(20),0,dp(20),0);ScrollView scroll=new ScrollView(this);scroll.addView(c);String[] names={"Name","Background top","Background bottom","Key","Text","Accent","Edge"};String[] values={current.id,ThemeCodec.hex(current.top),ThemeCodec.hex(current.bottom),ThemeCodec.hex(current.key),ThemeCodec.hex(current.text),ThemeCodec.hex(current.accent),ThemeCodec.hex(current.edge)};EditText[] inputs=new EditText[7];for(int i=0;i<7;i++){c.addView(label(names[i],13,Color.WHITE));inputs[i]=new EditText(this);inputs[i].setSingleLine(true);inputs[i].setText(values[i]);c.addView(inputs[i]);}
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Custom palette").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Apply",null).create();d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{int[] col=new int[6];for(int i=0;i<6;i++)col[i]=ThemeCodec.color(inputs[i+1].getText().toString().trim());current=current.colors(inputs[0].getText().toString(),col[0],col[1],col[2],col[3],col[4],col[5]);refresh();d.dismiss();}catch(Exception e){toast(e.getMessage());}}));d.show();}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void openTheme(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,OPEN);}
    private void exportTheme(){try{pendingExport=ThemeCodec.encode(current);Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"zero-theme.json");startActivityForResult(i,SAVE);}catch(Exception e){toast("Export failed: "+e.getMessage());}}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;try{
        if(req==SAVE){String payload=pendingExport==null?ThemeCodec.encode(current):pendingExport;try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){if(out==null)throw new IOException("Cannot open file");out.write(payload.getBytes(StandardCharsets.UTF_8));}pendingExport=null;toast("Theme exported");}
        else if(req==OPEN){ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(InputStream in=getContentResolver().openInputStream(data.getData())){if(in==null)throw new IOException("Cannot open file");byte[] b=new byte[4096];int count;while((count=in.read(b))!=-1){if(bytes.size()+count>32768)throw new IOException("Theme file exceeds 32 KB");bytes.write(b,0,count);}}ThemeSpec imported=ThemeCodec.decode(bytes.toString("UTF-8"));current=imported;sync();refresh();toast("Theme imported");}
        }catch(Exception e){toast("Theme file rejected: "+e.getMessage());}}
}
