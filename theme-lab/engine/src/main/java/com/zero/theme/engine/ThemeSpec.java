package com.zero.theme.engine;
import java.util.Objects;
/** Immutable, versioned visual tokens. Independent of Android, IME and persistence. */
public final class ThemeSpec {
    public static final int SCHEMA_VERSION=2;
    public enum Material { GLASS, MATTE, METAL, OLED, CERAMIC, NEON }
    public final String id;
    public final Material material;
    public final int top,bottom,key,text,accent,edge;
    public final float opacity,radius,gap,gleam,depth,ambient,trailWidth,fontScale;
    public final int trailMs;
    public ThemeSpec(String id,int top,int bottom,int key,int text,int accent,int edge,float opacity,float radius,float gap,float gleam){
        this(id,Material.GLASS,top,bottom,key,text,accent,edge,opacity,radius,gap,gleam,.35f,.45f,4,350,1);
    }
    public ThemeSpec(String id,Material m,int top,int bottom,int key,int text,int accent,int edge,float opacity,float radius,float gap,float gleam,float depth,float ambient,float trailWidth,int trailMs,float fontScale){
        this.id=Objects.requireNonNull(id).trim();if(this.id.isEmpty()||this.id.length()>64)throw new IllegalArgumentException("Invalid name");
        this.material=Objects.requireNonNull(m);this.top=opaque(top);this.bottom=opaque(bottom);this.key=opaque(key);this.text=opaque(text);this.accent=opaque(accent);this.edge=opaque(edge);
        this.opacity=clamp(opacity,0,1);this.radius=clamp(radius,0,24);this.gap=clamp(gap,0,12);this.gleam=clamp(gleam,0,1);this.depth=clamp(depth,0,1);this.ambient=clamp(ambient,0,1);this.trailWidth=clamp(trailWidth,1,10);this.trailMs=Math.max(0,Math.min(1200,trailMs));this.fontScale=clamp(fontScale,.7f,1.3f);
    }
    public static int opaque(int c){return c|0xff000000;}
    private static float clamp(float v,float min,float max){return Float.isFinite(v)?Math.max(min,Math.min(max,v)):min;}
    public ThemeSpec customize(float o,float r,float g,float l){return customize(material,o,r,g,l,depth,ambient,trailWidth,trailMs,fontScale);}
    public ThemeSpec customize(Material m,float o,float r,float g,float l,float d,float amb,float tw,int tm,float fs){return new ThemeSpec(id,m,top,bottom,key,text,accent,edge,o,r,g,l,d,amb,tw,tm,fs);}
    public ThemeSpec colors(String name,int t,int b,int k,int ink,int ac,int ed){return new ThemeSpec(name,material,t,b,k,ink,ac,ed,opacity,radius,gap,gleam,depth,ambient,trailWidth,trailMs,fontScale);}
    public static int mix(int a,int b,float t){t=clamp(t,0,1);int out=0xff000000;for(int s=0;s<=16;s+=8){out|=Math.round(((a>>s)&255)*(1-t)+((b>>s)&255)*t)<<s;}return out;}
    private static double lin(int c){double x=c/255.;return x<=.04045?x/12.92:Math.pow((x+.055)/1.055,2.4);}
    public static double luminance(int c){return .2126*lin((c>>16)&255)+.7152*lin((c>>8)&255)+.0722*lin(c&255);}
    public static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    public static int readableInk(int preferred,int surface){if(contrast(preferred,surface)>=4.5)return preferred;return contrast(0xff000000,surface)>contrast(0xffffffff,surface)?0xff000000:0xffffffff;}
    private static ThemeSpec p(String id,Material m,int t,int b,int k,int ink,int ac,int ed,float o,float r,float g,float l,float d,float amb){return new ThemeSpec(id,m,t,b,k,ink,ac,ed,o,r,g,l,d,amb,4,350,1);}
    public static ThemeSpec[] presets(){return new ThemeSpec[]{
        p("Crystal",Material.GLASS,0xff142438,0xff426b92,0xffd4f0ff,0xffffffff,0xff81d8ff,0xffe3f9ff,.25f,12,4,.85f,.65f,.65f),
        p("Obsidian",Material.OLED,0xff000000,0xff000000,0xff181a20,0xfff7f7fa,0xffb4c0d4,0xff727783,1,8,4,.12f,.15f,0),
        p("Aurora",Material.GLASS,0xff17132f,0xff225b5b,0xffc2a5eb,0xfffaf3ff,0xff9ff2dc,0xffdfcaff,.22f,12,4,.75f,.6f,.8f),
        p("Porcelain",Material.CERAMIC,0xffe8e0d5,0xfff5f1e9,0xffffffff,0xff272526,0xff77594a,0xffd3c5b8,.95f,9,4,.35f,.45f,.1f),
        p("Titanium",Material.METAL,0xff252b33,0xff65707c,0xff505962,0xfff8fafc,0xffb0d3ef,0xffb7c4d2,.95f,6,3,.65f,.65f,.25f),
        p("Midnight",Material.GLASS,0xff101526,0xff1b2041,0xff7876a8,0xfff6f4ff,0xffc0a9ff,0xffa6a3db,.27f,15,5,.5f,.55f,.4f),
        p("Glacier",Material.GLASS,0xffbad5e7,0xffeff9ff,0xffffffff,0xff14293d,0xff246d99,0xffffffff,.55f,13,4,.9f,.55f,.4f),
        p("Emerald",Material.GLASS,0xff082a27,0xff11665a,0xff88d5b8,0xffffffff,0xffa4ffd3,0xffb1fbe6,.24f,11,4,.8f,.6f,.75f),
        p("Rose Quartz",Material.CERAMIC,0xffeacbd6,0xfffae9e9,0xfffff6f7,0xff512d43,0xff9a456c,0xffffffff,.87f,14,4,.65f,.4f,.3f),
        p("Carbon",Material.MATTE,0xff191a1e,0xff24252a,0xff31343a,0xfff6f6fa,0xfffcba72,0xff484c56,1,5,3,.05f,.4f,0),
        p("Cyber",Material.NEON,0xff090914,0xff191334,0xff2c2353,0xfff8f6ff,0xff57f5e5,0xff9c76ff,.7f,9,5,.8f,.5f,.8f),
        p("Champagne",Material.METAL,0xff524236,0xff9b8060,0xffb9a284,0xff1d1712,0xffffe2a8,0xffead0a9,.95f,8,4,.75f,.6f,.25f),
        p("Paper",Material.MATTE,0xffe8ebef,0xfff6f7f9,0xffffffff,0xff1a2634,0xff315cad,0xffc9d1dc,1,5,3,0,.15f,0),
        p("Sapphire",Material.NEON,0xff081025,0xff172d61,0xff435eaf,0xfff4f8ff,0xff76baff,0xffa1caff,.4f,10,4,.75f,.55f,.75f)
    };}
}
