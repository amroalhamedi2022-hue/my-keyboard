// SPDX-License-Identifier: GPL-3.0-only
package com.zerokeyboard.ime.glide;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.provider.UserDictionary;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.inputmethod.InputConnection;
import helium314.keyboard.keyboard.MainKeyboardView;
import helium314.keyboard.keyboard.Keyboard;
import helium314.keyboard.keyboard.KeyboardId;
import helium314.keyboard.keyboard.Key;
import java.util.*;
import java.util.concurrent.*;

public final class MatureGlide implements AutoCloseable {
 public interface Host {
  boolean allowed();
  SharedPreferences settings();
  InputConnection target();
  void commit(InputConnection target,String word);
 }
 private final Host host;
 private final Context storage;
 private final DictionaryResourceStore dictionaries;
 private final GestureGate gate=new GestureGate();
 private final GeometricRanker ranker=new GeometricRanker();
 private final Handler main=new Handler(Looper.getMainLooper());
 private final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(1),new ThreadPoolExecutor.DiscardOldestPolicy());
 private final List<GeometricRanker.Point> trace=new ArrayList<>();
 private Keyboard keyboard;
 private float unit;
 private int initialElement;
 private volatile long generation;
 private boolean consuming,closed,showCurrentTrail;
 private MainKeyboardView trailView;
 private Trail trail;
 private static final class Trail extends Drawable {
  private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path path=new Path();
  Trail(float density){
   paint.setColor(0xD94285F4);paint.setStyle(Paint.Style.STROKE);
   paint.setStrokeWidth(4f*density);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
  }
  void update(List<GeometricRanker.Point> points,float unit,int left,int top){
   path.reset();
   boolean first=true;
   for(GeometricRanker.Point p:points){
    float x=(float)(p.x*unit)+left,y=(float)(p.y*unit)+top;
    if(first){path.moveTo(x,y);first=false;}else path.lineTo(x,y);
   }
   invalidateSelf();
  }
  @Override public void draw(Canvas canvas){canvas.drawPath(path,paint);}
  @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
  @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
  @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
 }
 private void clearTrail(){
  if(trailView!=null&&trail!=null)trailView.getOverlay().remove(trail);
  trailView=null;trail=null;
 }
 private void showTrail(MainKeyboardView view){
  if(trail==null){
   trail=new Trail(view.getResources().getDisplayMetrics().density);
   trailView=view;trail.setBounds(0,0,view.getWidth(),view.getHeight());view.getOverlay().add(trail);
  }
  trail.update(trace,unit,view.getPaddingLeft(),view.getPaddingTop());
 }
 public MatureGlide(Context context,Host host){
  this.host=host;
  storage=context.getApplicationContext();
  dictionaries=new DictionaryResourceStore(storage);
 }
 public void invalidate(){generation++;worker.getQueue().clear();}
 private void reset(){clearTrail();gate.reset();trace.clear();keyboard=null;}
 public void cancel(){invalidate();reset();consuming=false;}
 public void close(){closed=true;cancel();worker.shutdownNow();}
 private boolean sameAlphabetGeometry(Keyboard current){
  if(current==keyboard)return true;
  if(current==null||keyboard==null||!current.mId.isAlphabetKeyboard()
          ||!current.mId.mSubtype.equals(keyboard.mId.mSubtype)
          ||current.mId.mMode!=keyboard.mId.mMode
          ||current.mId.mIsSplitLayout!=keyboard.mId.mIsSplitLayout
          ||current.mId.mOneHandedModeEnabled!=keyboard.mId.mOneHandedModeEnabled
          ||current.mOccupiedWidth!=keyboard.mOccupiedWidth
          ||current.mOccupiedHeight!=keyboard.mOccupiedHeight)return false;
  for(Key key:keyboard.getSortedKeys()){
   if(!Character.isLetter(key.getCode()))continue;
   boolean matching=false;
   for(Key candidate:current.getSortedKeys()){
    if(Character.toLowerCase(key.getCode())==Character.toLowerCase(candidate.getCode())
            &&key.getHitBox().equals(candidate.getHitBox())){matching=true;break;}
   }
   if(!matching)return false;
  }
  keyboard=current;
  return true;
 }
 private int keyAt(MainKeyboardView view,float x,float y){
  int localX=(int)(x-view.getPaddingLeft()),localY=(int)(y-view.getPaddingTop());
  for(Key key:keyboard.getSortedKeys())if(key.getHitBox().contains(localX,localY))return key.getCode();
  return 0;
 }
 private void sample(MainKeyboardView view,float x,float y){
  GeometricRanker.Point p=new GeometricRanker.Point((x-view.getPaddingLeft())/unit,(y-view.getPaddingTop())/unit);
  if(trace.size()>=512){
   for(int i=1;i<trace.size()/2;i++)trace.set(i,trace.get(i*2));
   trace.subList(trace.size()/2,trace.size()).clear();
  }
  trace.add(p);
 }
 public boolean onTouch(MainKeyboardView view,MotionEvent event,boolean popup){
  int action=event.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN){
   cancel();
   if(closed||popup||!host.allowed()||!host.settings().getBoolean("mature_glide_enabled",false))return false;
   Keyboard current=view.getKeyboard();if(current==null||!current.mId.isAlphabetKeyboard())return false;
   String language=current.mId.getLocale().getLanguage();if(!language.equals("ar")&&!language.equals("en"))return false;
   if(!host.settings().getBoolean(language.equals("ar")?"glide_ar":"glide_en",true))return false;
   showCurrentTrail=host.settings().getBoolean("mature_glide_trail",true);
   initialElement=current.mId.mElementId;
   keyboard=current;unit=Math.max(1,current.mOccupiedWidth/10f);
   gate.begin(keyAt(view,event.getX(),event.getY()),event.getX(),event.getY(),event.getEventTime());
   if(gate.tracking())sample(view,event.getX(),event.getY());else reset();
   return false;
  }
  if(!gate.tracking()&&!consuming)return false;
  if(popup||action==MotionEvent.ACTION_CANCEL||event.getPointerCount()!=1||!sameAlphabetGeometry(view.getKeyboard())||!host.allowed()){
   boolean claimed=consuming;reset();invalidate();
   if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP)consuming=false;
   return claimed;
  }
  if(action==MotionEvent.ACTION_MOVE){
   // Admit every historical point in batched motion events.
   for(int i=0;i<event.getHistorySize();i++){
    float x=event.getHistoricalX(i),y=event.getHistoricalY(i);
    if(!consuming&&gate.move(keyAt(view,x,y),x,y,event.getHistoricalEventTime(i),unit)){
     consuming=true;view.cancelAllOngoingEvents();
    }
    sample(view,x,y);
   }
   if(!consuming&&gate.move(keyAt(view,event.getX(),event.getY()),event.getX(),event.getY(),event.getEventTime(),unit)){
    consuming=true;view.cancelAllOngoingEvents();
   }
   sample(view,event.getX(),event.getY());
   if(consuming&&showCurrentTrail)showTrail(view);
   return consuming;
  }
  if(action==MotionEvent.ACTION_UP){
   boolean claimed=consuming;
   if(claimed&&keyboard!=null&&Character.isLetter(keyAt(view,event.getX(),event.getY()))){
    sample(view,event.getX(),event.getY());submit();
   }
   reset();consuming=false;return claimed;
  }
  return consuming;
 }
 // The personal dictionary contains explicitly saved/imported entries. Keep
 // provider access on the worker and ignore unsupported phrases and shortcuts.
 private Collection<String> savedWords(boolean arabic,long token){
  Set<String> words=new LinkedHashSet<>();
  String language=arabic?"ar":"en";
  try(Cursor cursor=storage.getContentResolver().query(UserDictionary.Words.CONTENT_URI,
          new String[]{UserDictionary.Words.WORD,UserDictionary.Words.LOCALE},
          null,null,UserDictionary.Words.FREQUENCY+" DESC")){
   for(int scanned=0;cursor!=null&&scanned<4096&&words.size()<PersonalLexicon.MAX_WORDS
           &&token==generation&&cursor.moveToNext();scanned++){
    String locale=cursor.getString(1);
    if(locale!=null&&!locale.isEmpty()
            &&!language.equals(Locale.forLanguageTag(locale.replace('_','-')).getLanguage()))continue;
    String word=cursor.getString(0);
    if(word==null||word.length()>32)continue;
    try{
     List<String> parsed=PersonalLexicon.parse(word,arabic);
     if(parsed.size()==1&&word.codePoints().allMatch(Character::isLetter))words.add(parsed.get(0));
    }catch(IllegalArgumentException ignored){}
   }
  }catch(RuntimeException ignored){}
  return words;
 }
 private void submit(){
  if(keyboard==null||closed)return;
  InputConnection target=host.target();if(target==null)return;
  long token=++generation;boolean arabic=keyboard.mId.getLocale().getLanguage().equals("ar");
  int element=initialElement;
  Map<Integer,GeometricRanker.Point> centers=new HashMap<>();
  for(Key key:keyboard.getSortedKeys()){
   int code=key.getCode();if(code>0&&Character.isLetter(code))centers.put(Character.toLowerCase(code),new GeometricRanker.Point((key.getX()+key.getWidth()/2f)/unit,(key.getY()+key.getHeight()/2f)/unit));
  }
  List<GeometricRanker.Point> points=new ArrayList<>(trace);
  SharedPreferences prefs=host.settings();String personalText=prefs.getBoolean("personal_enabled",false)?prefs.getString(arabic?"personal_ar":"personal_en",""):"";
  boolean useSavedWords=prefs.getBoolean("mature_glide_personal_dictionary",false);
  boolean imported=prefs.getBoolean("imported_dictionary",true),space=prefs.getBoolean("glide_space",true);
  worker.execute(()->{
   if(token!=generation)return;
   try{
    List<String> personal;try{personal=PersonalLexicon.parse(personalText,arabic);}catch(IllegalArgumentException e){personal=Collections.emptyList();}
    if(useSavedWords)personal=PersonalLexicon.merge(personal,savedWords(arabic,token));
    List<String> words=FrequencyLexicon.merge(SeedLexicon.words(arabic),personal,dictionaries.words(arabic,imported));
    List<GeometricRanker.Candidate> candidates=ranker.rank(points,centers,words,3,()->token!=generation);
    if(candidates.isEmpty()||candidates.get(0).score>2.0)return;
    String word=candidates.get(0).word;
    if(!arabic){
     if(element==KeyboardId.ELEMENT_ALPHABET_SHIFT_LOCKED
             ||element==KeyboardId.ELEMENT_ALPHABET_SHIFT_LOCK_SHIFTED)word=word.toUpperCase(Locale.ROOT);
     else if(element==KeyboardId.ELEMENT_ALPHABET_AUTOMATIC_SHIFTED
             ||element==KeyboardId.ELEMENT_ALPHABET_MANUAL_SHIFTED)
      word=Character.toUpperCase(word.charAt(0))+word.substring(1);
    }
    String result=word+(space?" ":"");
    main.post(()->{if(!closed&&token==generation&&host.allowed()&&target==host.target())host.commit(target,result);});
   }catch(RuntimeException ignored){}
  });
 }
}
