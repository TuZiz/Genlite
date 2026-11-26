package cn.genlite.gui;

import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;

/** Pure title layout. Glyphs use CE's default font so InventoryView.setTitle can refresh without reopening. */
final class WarehouseTitle {
    private final YamlConfiguration config;
    private final List<String> digits;
    private static final String ALPHABET="0123456789,.e/";
    WarehouseTitle(YamlConfiguration config) {
        this.config=config;digits=config.getStringList("glyphs.numbers");
    }
    String surface(WarehousePage page,int capacity) {
        var out=new StringBuilder(shift(-8)).append(config.getString(page.types()==0?"glyphs.empty-background":"glyphs.background")).append(shift(-177));
        for(int i=0;i<page.entries().size();i++) {
            var entry=page.entries().get(i);int row=i/2,col=i%2;
            String key="glyphs.labels."+entry.item();
            String glyph=config.getString(key+".chars",config.getString("glyphs.fallback.chars"));
            int width=config.getInt(key+".width",config.getInt("glyphs.fallback.width"));
            int textX=28+col*90;
            place(out,textX,String.valueOf(glyph.charAt(row)),width+1);
            String count=WarehousePage.visibleCount(entry.count());
            number(out,textX,count,row);
            // A quiet divider only separates two occupied entries in the same column.
            if(i+2<page.entries().size()) place(out,12+col*90,String.valueOf(config.getString("glyphs.separators").charAt(row)),61);
        }
        number(out,137,page.types()+"/"+capacity,3);
        String navigation=(page.index()+1)+"/"+page.pages();
        number(out,32,navigation,4);
        place(out,12,config.getString("glyphs.previous."+(page.index()>0?"enabled":"disabled")),5);
        place(out,67,config.getString("glyphs.next."+(page.index()+1<page.pages()?"enabled":"disabled")),5);
        if(page.types()==0) place(out,88-config.getInt("glyphs.empty.width")/2,config.getString("glyphs.empty.char"),config.getInt("glyphs.empty.width")+1);
        return out.append(shift(8)).toString();
    }
    private void number(StringBuilder out,int x,String value,int row) {
        StringBuilder glyphs=new StringBuilder();
        for(char c:value.toCharArray()) {
            glyphs.append(digits.get(row).charAt(ALPHABET.indexOf(c)));
        }
        place(out,x,glyphs.toString(),width(value));
    }
    static int width(String value) {
        return value.chars().map(c -> c==',' || c=='.'?2:5).sum();
    }
    private static void place(StringBuilder out,int x,String value,int advance) {
        out.append(shift(x)).append(value).append(shift(-x-advance));
    }
    /** CraftEngine internal default-font offset glyphs, verified against installed 26.9.2 resources. */
    static String shift(int pixels) {
        int[] amounts={128,64,32,16,8,4,2,1};
        int[] negative={0xf813,0xf812,0xf810,0xf80f,0xf807,0xf803,0xf801,0xf800};
        int[] positive={0xf843,0xf842,0xf840,0xf83f,0xf837,0xf833,0xf831,0xf830};
        int remaining=Math.abs(pixels);StringBuilder text=new StringBuilder();
        for(int i=0;i<amounts.length;i++) while(remaining>=amounts[i]) {text.append((char)(pixels<0?negative[i]:positive[i]));remaining-=amounts[i];}
        return text.toString();
    }
}
