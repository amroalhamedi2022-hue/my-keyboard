package com.zerokeyboard.ime.voice;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;
public final class NativeWhisper {
 private static final AtomicLong IDS=new AtomicLong();
 private static volatile boolean loaded;
 private static final class Library {
  static final boolean READY=load();
  private static boolean load(){
   try{System.loadLibrary("zero_whisper");loaded=true;return true;}
   catch(LinkageError ignored){return false;}
  }
 }
 private NativeWhisper(){}
 /** Only worker threads should request initialization. Session IDs alone are cheap. */
 public static boolean available(){return Library.READY;}
 public static long newSession(){return IDS.incrementAndGet();}
 public static void cancel(long id){if(loaded)abort(id);}
 public static void release(long id){if(loaded)releaseSession(id);}
 public static void prepare(String model,long id){
  if(!available()||!prepareModel(model,id))throw new IllegalStateException("offline model preparation failed");
 }
 public static String transcribe(String model,float[] pcm,int count,long id,VoiceOptions options){
  if(!available())throw new IllegalStateException("voice library unavailable");
  byte[] bytes=decode(model,pcm,count,options.threads,id,options.language);
  if(bytes==null)throw new IllegalStateException("offline inference failed");
  return new String(bytes,StandardCharsets.UTF_8).trim();
 }
 private static native boolean prepareModel(String path,long id);
 private static native byte[] decode(String path,float[] pcm,int count,int threads,long id,int language);
 private static native void abort(long id);
 private static native void releaseSession(long id);
}
