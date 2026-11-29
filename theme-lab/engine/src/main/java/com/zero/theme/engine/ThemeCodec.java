package com.zero.theme.engine;
import org.json.JSONObject;
/** Data-only interchange; no executable assets, URLs, files or permissions. */
public final class ThemeCodec {
    private ThemeCodec(){}
    public static String encode(ThemeSpec t) throws Exception {
        JSONObject j=new JSONObject();j.put("schema",2);j.put("name",t.id);j.put("material",t.material.name());
        j.put("top",hex(t.top));j.put("bottom",hex(t.bottom));j.put("key",hex(t.key));j.put("text",hex(t.text));j.put("accent",hex(t.accent));j.put("edge",hex(t.edge));
        j.put("opacity",t.opacity);j.put("radius",t.radius);j.put("gap",t.gap);j.put("gleam",t.gleam);j.put("depth",t.depth);j.put("ambient",t.ambient);j.put("trailWidth",t.trailWidth);j.put("trailMs",t.trailMs);j.put("fontScale",t.fontScale);return j.toString(2);
    }
    public static ThemeSpec decode(String raw) throws Exception{
        if(raw==null||raw.length()>32768)throw new IllegalArgumentException("Theme is empty or too large");
        JSONObject j=new JSONObject(raw);int v=j.getInt("schema");if(v!=2)throw new IllegalArgumentException("Unsupported schema");
        return new ThemeSpec(j.getString("name"),ThemeSpec.Material.valueOf(j.getString("material")),color(j.getString("top")),color(j.getString("bottom")),color(j.getString("key")),color(j.getString("text")),color(j.getString("accent")),color(j.getString("edge")),(float)j.getDouble("opacity"),(float)j.getDouble("radius"),(float)j.getDouble("gap"),(float)j.getDouble("gleam"),(float)j.getDouble("depth"),(float)j.getDouble("ambient"),(float)j.getDouble("trailWidth"),j.getInt("trailMs"),(float)j.getDouble("fontScale"));
    }
    public static String hex(int c){return String.format(java.util.Locale.ROOT,"#%06X",c&0xffffff);}
    public static int color(String s){if(s==null||!s.matches("#[0-9a-fA-F]{6}"))throw new IllegalArgumentException("Use #RRGGBB");return 0xff000000|Integer.parseInt(s.substring(1),16);}
}
