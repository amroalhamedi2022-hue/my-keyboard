package com.zero.theme.engine;
import android.graphics.*;
/** Cache shaders at geometry/theme changes, never create shaders during frame drawing. */
final class MaterialRenderer {
    static int alpha(int c,float a){return (c&0xffffff)|(Math.round(255*Math.max(0,Math.min(1,a)))<<24);}
    static Shader surface(ThemeSpec t,RectF r,boolean action){
        int base=action?t.accent:t.key;float opacity=action?1:t.opacity;
        float light=t.gleam;
        int hi=ThemeSpec.mix(base,0xffffffff,.18f*light),lo=ThemeSpec.mix(base,0xff000000,.22f*light);
        switch(t.material){
            case METAL:return new LinearGradient(0,r.top,0,r.bottom,new int[]{alpha(hi,opacity),alpha(lo,opacity),alpha(base,opacity),alpha(hi,opacity),alpha(lo,opacity)},new float[]{0,.24f,.48f,.73f,1},Shader.TileMode.CLAMP);
            case GLASS:return new LinearGradient(0,r.top,0,r.bottom,new int[]{alpha(hi,Math.min(1,opacity+.18f*light)),alpha(base,opacity),alpha(lo,opacity*.7f)},new float[]{0,.23f,1},Shader.TileMode.CLAMP);
            case CERAMIC:return new LinearGradient(0,r.top,0,r.bottom,alpha(hi,opacity),alpha(ThemeSpec.mix(base,0xff000000,.06f*light),opacity),Shader.TileMode.CLAMP);
            case NEON:return new LinearGradient(0,r.top,0,r.bottom,alpha(hi,opacity),alpha(lo,opacity),Shader.TileMode.CLAMP);
            default:return new LinearGradient(0,r.top,0,r.bottom,alpha(base,opacity),alpha(base,opacity),Shader.TileMode.CLAMP);
        }
    }
}
