package antan.cobblemon_battle_overhaul.preview;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public class PreviewEntry {
    public transient ResourceLocation iconTexture;
    public transient boolean iconResolved;
    public String id = "";
    public String species = "";
    public int dex;
    public String form = "";
    public boolean shiny;
    public int level;
    public List<String> types = new ArrayList<>();
    public String item = "";
    public String itemId = "";
    public String ability = "";
    public boolean fainted;
}
