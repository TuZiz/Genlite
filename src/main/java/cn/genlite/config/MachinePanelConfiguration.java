package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;

/** Reject mismatched font data or hit areas before opening a player's inventory. */
public final class MachinePanelConfiguration {
    private MachinePanelConfiguration() {}
    public static void validate(String name,YamlConfiguration yaml) {
        if(!yaml.contains("pixel.background")) return;
        String prefix="gui/"+name+".yml:";
        if(!yaml.getStringList("shape").equals(java.util.List.of("FFFF OOOO","FFFF OOOO","SSSSSSSSS","UUUPPP  H")))
            throw new IllegalArgumentException(prefix+"shape: pixel panel requires its paired four-row hit areas");
        String chars=yaml.getString("pixel.characters","");
        int count=chars.codePointCount(0,chars.length());
        if(count==0 || count>256 || chars.indexOf('?')<0 || yaml.getIntegerList("pixel.widths").size()!=count)
            throw new IllegalArgumentException(prefix+"pixel.characters/widths: invalid font mapping");
        if(yaml.getInt("pixel.base")!=0x106400 || yaml.getInt("pixel.stride")!=256 || yaml.getString("pixel.background","").codePointCount(0,yaml.getString("pixel.background","").length())!=1)
            throw new IllegalArgumentException(prefix+"pixel.base/background: invalid allocation");
        var lines=yaml.getConfigurationSection("pixel.lines");
        String alertBackground=yaml.getString("pixel.alert-background","");
        if(alertBackground.codePointCount(0,alertBackground.length())!=1)
            throw new IllegalArgumentException(prefix+"pixel.alert-background: invalid allocation");
        if(!glyph(yaml.getString("pixel.eye.shown")) || !glyph(yaml.getString("pixel.eye.hidden"))
                || yaml.getInt("pixel.eye.x")!=152 || yaml.getInt("pixel.eye.advance")!=18)
            throw new IllegalArgumentException(prefix+"pixel.eye: invalid eye glyph or placement");
        var progress=yaml.getStringList("pixel.progress.frames");
        if(name.equals("generator") && (progress.size()!=11 || progress.stream().anyMatch(g -> !glyph(g))
                || yaml.getInt("pixel.progress.x")!=105 || yaml.getInt("pixel.progress.advance")!=59))
            throw new IllegalArgumentException(prefix+"pixel.progress: invalid progress glyphs or placement");
        if(lines==null) throw new IllegalArgumentException(prefix+"pixel.lines: missing");
        for(String key:java.util.List.of("effects-title","materials-title","owned-enough","owned-missing","ready","insufficient",
                "effects.interval","effects.output","effects.fuel","effects.value","effects.unlock"))
            if(!yaml.isString("pixel.upgrade."+key)) throw new IllegalArgumentException(prefix+"pixel.upgrade."+key+": missing text");
        if(yaml.getStringList("pixel.upgrade.max-lore").isEmpty()) throw new IllegalArgumentException(prefix+"pixel.upgrade.max-lore: missing");
        for(String key:lines.getKeys(false)) {
            String path="pixel.lines."+key+".";
            if(!yaml.isString(path+"text") || yaml.getInt(path+"row",-1)<0 || yaml.getInt(path+"row")>3
                    || yaml.getInt(path+"x",-1)<0 || yaml.getInt(path+"width",0)<1
                    || yaml.getInt(path+"x")+yaml.getInt(path+"width")>171
                    || !yaml.getString(path+"color","").matches("#[0-9A-Fa-f]{6}")
                    || yaml.getInt(path+"row")>=1 && yaml.getInt(path+"row")<=3 && !yaml.getString(path+"alert-color","").matches("#[0-9A-Fa-f]{6}"))
                throw new IllegalArgumentException(prefix+path+"invalid text placement/color");
        }
    }

    private static boolean glyph(String value) {
        return value!=null && value.codePointCount(0,value.length())==1;
    }
}
