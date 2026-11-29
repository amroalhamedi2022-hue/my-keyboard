package com.zero.theme.engine;

/** Versioned, immutable visual tokens; no IME, I/O, model or Context dependency. */
public final class ThemeSpec {
    public static final int SCHEMA_VERSION = 1;
    public final String id;
    public final int top, bottom, key, text, accent, edge;
    public final float opacity, radius, gap, gleam;
    public ThemeSpec(String id, int top, int bottom, int key, int text, int accent,
                     int edge, float opacity, float radius, float gap, float gleam) {
        this.id=id; this.top=top; this.bottom=bottom; this.key=key; this.text=text;
        this.accent=accent; this.edge=edge; this.opacity=clamp(opacity,0,1);
        this.radius=clamp(radius,0,24); this.gap=clamp(gap,0,12); this.gleam=clamp(gleam,0,1);
    }
    private static float clamp(float v,float min,float max){return Float.isFinite(v)?Math.max(min,Math.min(max,v)):min;}
    public ThemeSpec customize(float opacity,float radius,float gap,float gleam) {
        return new ThemeSpec(id,top,bottom,key,text,accent,edge,opacity,radius,gap,gleam);
    }
    public static ThemeSpec[] presets() {
        return new ThemeSpec[] {
            new ThemeSpec("Crystal",0xff16263c,0xff527d9b,0xffd4f0ff,0xffffffff,0xff81d8ff,0xffe3f9ff,.26f,12,4,.8f),
            new ThemeSpec("Obsidian",0xff000000,0xff101114,0xff22242a,0xfff7f7fa,0xffb4c0d4,0xff727783,1,8,4,.12f),
            new ThemeSpec("Aurora",0xff17132f,0xff225b5b,0xffc2a5eb,0xfffaf3ff,0xff9ff2dc,0xffdfcaff,.22f,12,4,.75f),
            new ThemeSpec("Porcelain",0xffe8e0d5,0xfff5f1e9,0xffffffff,0xff272526,0xff77594a,0xffd3c5b8,.95f,9,4,.15f),
            new ThemeSpec("Titanium",0xff252b33,0xff65707c,0xff505962,0xfff8fafc,0xffb0d3ef,0xffb7c4d2,.9f,6,3,.45f),
            new ThemeSpec("Midnight",0xff101526,0xff1b2041,0xff7876a8,0xfff6f4ff,0xffc0a9ff,0xffa6a3db,.27f,15,5,.5f)
        };
    }
}
