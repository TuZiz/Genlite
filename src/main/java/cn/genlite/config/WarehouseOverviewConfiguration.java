package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;

/** Validate the fixed chest/font alignment before publishing the loaded configuration. */
public final class WarehouseOverviewConfiguration {
    private WarehouseOverviewConfiguration() {}
    public static void validate(YamlConfiguration y) {
        String file="gui/warehouse-overview.yml:";
        List<String> shape=y.getStringList("shape");
        if(!shape.equals(cn.genlite.gui.WarehouseOverviewLayout.SHAPE))
            throw new IllegalArgumentException(file+"shape="+shape+"; must match the warehouse texture/font grid");
        for(var e:Map.of("O","stock","C","stock","P","previous","G","global","X","close","N","next").entrySet()) {
            String path="elements."+e.getKey();
            if(!e.getValue().equals(y.getString(path+".action"))) throw new IllegalArgumentException(file+path+".action="+y.get(path+".action"));
            if(!e.getKey().equals("O")&&y.getString(path+".item","").isBlank()) throw new IllegalArgumentException(file+path+".item missing");
        }
        if(!y.getString("title","").contains("<surface>")) throw new IllegalArgumentException(file+"title must contain <surface>");
        checkChars(y,file,"glyphs.background",1);
        checkChars(y,file,"glyphs.empty-background",1);
        checkChars(y,file,"glyphs.separators",2);
        for(String direction:List.of("previous","next"))
            for(String state:List.of("enabled","disabled")) checkChars(y,file,"glyphs."+direction+"."+state,1);
        var numbers=y.getStringList("glyphs.numbers");
        if(numbers.size()!=5||numbers.stream().anyMatch(n -> n.length()!=14)) throw new IllegalArgumentException(file+"glyphs.numbers="+numbers+"; five rows of 14 glyphs required");
        for(String key:List.of("glyphs.fallback","glyphs.empty")) {
            checkChars(y,file,key+(key.endsWith("empty")?".char":".chars"),key.endsWith("empty")?1:3);
            width(y,file,key);
        }
        var labels=y.getConfigurationSection("glyphs.labels");
        if(labels==null) throw new IllegalArgumentException(file+"glyphs.labels missing");
        for(String id:labels.getKeys(false)) {checkChars(y,file,"glyphs.labels."+id+".chars",3);width(y,file,"glyphs.labels."+id);}
    }
    private static void checkChars(YamlConfiguration y,String file,String path,int count) {
        String value=y.getString(path,"");
        if(value.length()!=count||value.chars().anyMatch(c -> c<0xe000||c>0xf8ff)) throw new IllegalArgumentException(file+path+"="+value+"; expected "+count+" private-use glyphs");
    }
    private static void width(YamlConfiguration y,String file,String key) {
        int width=y.getInt(key+".width",-1);
        if(width<1||width>176) throw new IllegalArgumentException(file+key+".width="+y.get(key+".width"));
    }
}
