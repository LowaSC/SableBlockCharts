package lowa.charts;

import journeymap.api.v2.client.display.Context;
import journeymap.api.v2.client.display.ImageOverlay;
import journeymap.api.v2.client.util.UIState;
import java.util.Objects;

/** Exercises JourneyMap's own overlay filter on its API JAR. No game or world access. */
@SuppressWarnings("deprecation")
public final class MapApiTest {
    private static int count;
    private static void test(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        count++;
    }
    private static UIState state(Context.UI ui, boolean active, Context.MapType map, Integer slice) {
        return new UIState(ui, active, null, 2048, map, null, slice, null, null);
    }
    public static void main(String[] args) throws Exception {
        var mini = Context.UI.Minimap;
        var full = Context.UI.Fullscreen;
        var cave = Context.MapType.Underground;
        // A raw API overlay is enabled for every UI, including the underground view.
        var original = new ImageOverlay("sablecharts", null, null, null);
        original.setActiveUIs(mini,full);
        test(original.isActiveIn(state(full,true,cave,-4)), "reproduce leak in unfiltered image");
        System.out.println("Reproduced original surface overlay on cave section -4.");
        for (var target : MapViews.Target.values()) {
            var overlay = new ImageOverlay("sablecharts", null, null, null);
            target.configure(overlay);
            for (var ui : Context.UI.values()) for (var type : Context.MapType.values())
                for (boolean active : new boolean[]{true,false}) for (int section = -4; section <= 19; section++) {
                    var current = state(ui,active,type,section);
                    boolean wanted = active && switch (target) {
                        case SURFACE -> (ui == mini || ui == full) && type != cave;
                        case FULL_CAVE -> ui == full && type == cave;
                        case MINI_CAVE -> ui == mini && type == cave;
                    };
                    test(overlay.isActiveIn(current) == wanted, target+" "+ui+" "+type+" "+active);
                    for (var desired : new Context.UI[]{mini,full}) {
                        Integer selected = MapViews.section(current,null,desired,(u,d) -> current.chunkY);
                        Integer expected = type == cave && active && desired == ui ? section : null;
                        test(Objects.equals(expected,selected), "bad cave level");
                    }
                }
        }
        MapViews.Selector both = (u,d) -> u == mini ? -3 : 4;
        test(MapViews.section(null,null,full,both) == null, "startup");
        test(MapViews.section(state(full,true,cave,1),null,full,(u,d) -> null) == null, "missing live slice");
        var selected = new MapViews(MapViews.section(state(mini,true,cave,0),null,mini,both),
                MapViews.section(state(full,true,cave,0),null,full,both));
        test(selected.miniSection()==-3 && selected.fullSection()==4,"two independent maps");
        for (var ui : new Context.UI[]{mini,full}) {
            var cached = state(ui,true,cave,-2);
            test(cached.equals(state(ui,true,cave,-1)), "6.0.11 caches slice-only updates");
            for (int section = -4; section <= 19; section++) {
                int live = section;
                test(MapViews.section(cached,null,ui,(u,d) -> live) == section, "stale Y must be ignored");
            }
        }
        System.out.println("Verified changing cave height with a cached UIState on both maps.");
        System.out.println("PASS "+count+" assertions using real JourneyMap API, layers -4 through 19.");
    }
}
