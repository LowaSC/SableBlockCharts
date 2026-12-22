package lowa.charts;

import com.mojang.logging.LogUtils;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.display.Context;
import journeymap.api.v2.client.display.ImageOverlay;
import journeymap.api.v2.client.util.UIState;
import journeymap.client.ui.fullscreen.Fullscreen;
import journeymap.client.ui.minimap.MiniMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** The two active JourneyMap views can select different cave heights. */
@SuppressWarnings("deprecation")
record MapViews(Integer miniSection, Integer fullSection) {
    private static boolean warned;

    static MapViews read(IClientAPI api, ResourceKey<Level> dimension) {
        return new MapViews(readOne(api, dimension, Context.UI.Minimap),
                readOne(api, dimension, Context.UI.Fullscreen));
    }

    private static Integer readOne(IClientAPI api, ResourceKey<Level> dimension, Context.UI ui) {
        try {
            return section(api.getUIState(ui), dimension, ui, MapViews::liveSection);
        } catch (RuntimeException | LinkageError unavailable) {
            // The renderer may still be starting or closing. Keep the surface available.
            if (!warned) {
                warned = true;
                LogUtils.getLogger().debug("JourneyMap cave selection temporarily unavailable.", unavailable);
            }
            return null;
        }
    }

    @FunctionalInterface
    interface Selector {
        Integer read(Context.UI ui, ResourceKey<Level> dimension);
    }

    static Integer section(UIState state, ResourceKey<Level> dimension, Context.UI ui, Selector selector) {
        if (state == null || !state.active || state.ui != ui || state.dimension != dimension
                || state.mapType != Context.MapType.Underground) return null;
        return selector.read(ui, dimension);
    }

    // In 6.0.11 a change of chunkY alone leaves the API's cached UIState equal.
    // Read the current public map selection each time, even while the player stands still.
    private static Integer liveSection(Context.UI ui, ResourceKey<Level> dimension) {
        var view = ui == Context.UI.Minimap ? MiniMap.state() : Fullscreen.state();
        if (view == null) return null;
        var type = view.getMapType();
        return type != null && type.dimension == dimension && type.apiMapType == Context.MapType.Underground
                ? type.vSlice : null;
    }

    enum Target {
        SURFACE, MINI_CAVE, FULL_CAVE;

        void configure(ImageOverlay overlay) {
            if (this == SURFACE) {
                overlay.setActiveUIs(Context.UI.Minimap, Context.UI.Fullscreen);
                overlay.setActiveMapTypes(Context.MapType.Day, Context.MapType.Night,
                        Context.MapType.Biome, Context.MapType.Topo);
            } else {
                overlay.setActiveUIs(this == MINI_CAVE ? Context.UI.Minimap : Context.UI.Fullscreen);
                overlay.setActiveMapTypes(Context.MapType.Underground);
            }
        }
    }
}
