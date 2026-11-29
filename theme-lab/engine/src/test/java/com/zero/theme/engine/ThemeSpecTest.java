package com.zero.theme.engine;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.HashSet;
public class ThemeSpecTest {
 @Test public void collectionHasUniqueNamesAndEveryMaterial(){HashSet<String> names=new HashSet<>();HashSet<ThemeSpec.Material> materials=new HashSet<>();for(ThemeSpec t:ThemeSpec.presets()){assertTrue(names.add(t.id));materials.add(t.material);}assertEquals(14,names.size());assertEquals(6,materials.size());}
 @Test public void clampsInvalidValues(){ThemeSpec t=ThemeSpec.presets()[0].customize(ThemeSpec.Material.GLASS,Float.NaN,100,-5,Float.POSITIVE_INFINITY,2,-1,99,9999,0);assertEquals(0,t.opacity,0);assertEquals(24,t.radius,0);assertEquals(0,t.gap,0);assertEquals(1,t.depth,0);assertEquals(0,t.ambient,0);assertEquals(10,t.trailWidth,0);assertEquals(1200,t.trailMs);assertEquals(.7f,t.fontScale,0);}
 @Test public void contrastFallback(){for(int i=0;i<=255;i++){int bg=0xff000000|(i<<16)|(i<<8)|i;assertTrue(ThemeSpec.contrast(ThemeSpec.readableInk(0xff777777,bg),bg)>=4.5);}}
 @Test public void paletteRetainsMaterialAndParameters(){ThemeSpec t=ThemeSpec.presets()[4];ThemeSpec x=t.colors("Custom",1,2,3,4,5,6);assertEquals(t.material,x.material);assertEquals(t.depth,x.depth,0);assertEquals(0xff000001,x.top);assertEquals("Custom",x.id);}
 @Test public void immutableCustomization(){ThemeSpec t=ThemeSpec.presets()[0];ThemeSpec x=t.customize(1,0,0,0);assertNotSame(t,x);assertEquals(.25f,t.opacity,0);assertEquals(1,x.opacity,0);}
}
