package lowa.charts;

import com.mojang.logging.LogUtils;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.io.IOException;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.Map;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.display.DisplayType;
import journeymap.api.v2.client.event.FullscreenRenderEvent;
import journeymap.api.v2.client.fullscreen.IFullscreen;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.FullscreenEventRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = Charts.ID, dist = Dist.CLIENT)
public final class Charts {
    static final String ID = "sablecharts";
    private static volatile int resourceRevision;

    public Charts(IEventBus modBus) {
        modBus.addListener(Charts::registerReload);
    }

    private static void registerReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> resourceRevision++);
    }

    @JourneyMapPlugin(apiVersion = "2.0.0")
    public static final class Plugin implements IClientPlugin {
        private final Path config = FMLPaths.CONFIGDIR.get().resolve("sablecharts.properties");
        private final Map<SubLevel, Layer> layers = new IdentityHashMap<>();
        private final Layer.Scene scene = new Layer.Scene();
        private Options options = Options.DEFAULT;
        private IClientAPI api;
        private ClientLevel world;
        private BlockColors colors;
        private int revision;
        private long ticks;
        private int nextPhase;

        @Override public String getModId() { return ID; }

        @Override
        public void initialize(IClientAPI client) {
            if (api == null) {
                try {
                    options = Options.load(config);
                } catch (IOException | IllegalArgumentException error) {
                    LogUtils.getLogger().warn("Could not load Sable Block Charts preferences. Using defaults.", error);
                }
                NeoForge.EVENT_BUS.addListener(this::tick);
                NeoForge.EVENT_BUS.addListener(this::click);
                NeoForge.EVENT_BUS.addListener(this::logout);
                FullscreenEventRegistry.FULLSCREEN_RENDER_EVENT.subscribe(ID, this::draw);
            } else if (api != client) {
                reset();
            }
            api = client;
        }

        private void click(ScreenEvent.MouseButtonPressed.Pre event) {
            if (event.getButton() != 0 || !(event.getScreen() instanceof IFullscreen)) return;
            int index = Layout.hit(event.getMouseX(), event.getMouseY());
            if (index < 0) return;
            event.setCanceled(true);
            options = options.toggle(index);
            if (!options.enabled()) reset();
            try {
                options.save(config);
            } catch (IOException error) {
                LogUtils.getLogger().warn("Could not save Sable Block Charts preferences.", error);
            }
        }

        private void draw(FullscreenRenderEvent event) {
            var client = Minecraft.getInstance();
            if (!(client.screen instanceof IFullscreen)) return;
            var w = client.getWindow();
            if (w.getScreenWidth() == 0 || w.getScreenHeight() == 0) return;
            int mouseX = (int) (client.mouseHandler.xpos() * w.getGuiScaledWidth() / w.getScreenWidth());
            int mouseY = (int) (client.mouseHandler.ypos() * w.getGuiScaledHeight() / w.getScreenHeight());
            Controls.draw(event.getGraphics(), mouseX, mouseY, options);
        }

        private void logout(ClientPlayerNetworkEvent.LoggingOut event) { reset(); }

        private void reset() {
            layers.values().forEach(Layer::clear);
            layers.clear();
            colors = null;
            world = null;
            nextPhase = 0;
        }

        private void tick(ClientTickEvent.Post event) {
            if ((++ticks & 1) != 0) return;
            ClientLevel level = Minecraft.getInstance().level;
            if (world != level || revision != resourceRevision) {
                reset();
                revision = resourceRevision;
                world = level;
            }
            if (level == null || !options.enabled() || api == null) return;
            var container = SubLevelContainer.getContainer(level);
            if (container == null || !api.playerAccepts(ID, DisplayType.Image)) {
                if (!layers.isEmpty()) reset();
                return;
            }
            if (colors == null) colors = new BlockColors();
            MapViews views = MapViews.read(api, level.dimension());
            long step = ticks / 2;
            for (SubLevel ship : container.getAllSubLevels()) {
                if (ship.isRemoved()) continue;
                Layer layer = layers.computeIfAbsent(ship, key -> new Layer(api, nextPhase++, scene));
                layer.update(level, ship, colors, options.showCovered(), step, views);
            }
            layers.values().removeIf(layer -> {
                if (layer.seen == step) return false;
                layer.clear();
                return true;
            });
            scene.resolve();
            for (Layer layer : layers.values()) layer.publish(level, step);
        }
    }
}
