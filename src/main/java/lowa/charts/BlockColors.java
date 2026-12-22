package lowa.charts;

import com.mojang.logging.LogUtils;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Copycat integrations load lazily. Ordinary craft only need Sable and JourneyMap. */
final class BlockColors {
    private final Map<BlockState, Integer> samples = new IdentityHashMap<>();
    private boolean create = ModList.get().isLoaded("create");
    private boolean plus = create && ModList.get().isLoaded("copycats");
    private boolean warned;

    int read(LevelChunk chunk, BlockPos pos, BlockState state) {
        if (create && state.hasBlockEntity()) {
            var entity = chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
            if (entity != null) {
                var material = material(entity);
                if (material != null && !material.isAir()) {
                    state = material;
                    int sampled = samples.computeIfAbsent(material, this::sample);
                    if (sampled != 0) return sampled;
                }
            }
        }
        var color = state.getMapColor(chunk.getLevel(), pos);
        return color == MapColor.NONE ? 0xffbbbbbb : color.calculateRGBColor(MapColor.Brightness.HIGH);
    }

    private BlockState material(BlockEntity entity) {
        if (plus) {
            try {
                BlockState state = Plus.material(entity);
                if (state != null) return state;
            } catch (LinkageError incompatible) {
                plus = false;
                LogUtils.getLogger().warn("Copycats+ integration unavailable. Using map colors.", incompatible);
            } catch (RuntimeException unavailable) {
                warnOnce(unavailable);
            }
        }
        if (create) {
            try {
                return Create.material(entity);
            } catch (LinkageError incompatible) {
                create = false;
                LogUtils.getLogger().warn("Create integration unavailable. Using map colors.", incompatible);
            } catch (RuntimeException unavailable) {
                warnOnce(unavailable);
            }
        }
        return null;
    }

    private void warnOnce(RuntimeException error) {
        if (!warned) {
            warned = true;
            LogUtils.getLogger().debug("Unable to sample one or more block materials. Using map colors.", error);
        }
    }

    private int sample(BlockState material) {
        try {
            var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(material);
            var sprite = model.getParticleIcon(ModelData.EMPTY);
            var data = sprite.contents();
            if (data.name().getPath().equals("missingno")) return 0;
            long red = 0, green = 0, blue = 0, weight = 0;
            int width = data.width(), height = data.height();
            // Bound first-use work even on high-resolution resource packs.
            int step = Math.max(1, (Math.max(width, height) + 63) / 64);
            for (int y = step / 2; y < height; y += step) {
                for (int x = step / 2; x < width; x += step) {
                    int pixel = sprite.getPixelRGBA(0, x, y);
                    int alpha = pixel >>> 24;
                    red += (pixel & 255) * alpha;
                    green += (pixel >>> 8 & 255) * alpha;
                    blue += (pixel >>> 16 & 255) * alpha;
                    weight += alpha;
                }
            }
            return weight == 0 ? 0 : 0xff000000 | (int) (blue / weight) << 16
                    | (int) (green / weight) << 8 | (int) (red / weight);
        } catch (RuntimeException unavailable) {
            warnOnce(unavailable);
            return 0;
        }
    }

    private static final class Create {
        static BlockState material(BlockEntity entity) {
            return entity instanceof com.simibubi.create.content.decoration.copycat.CopycatBlockEntity copycat
                    ? copycat.getMaterial() : null;
        }
    }

    private static final class Plus {
        static BlockState material(BlockEntity entity) {
            return entity instanceof com.copycatsplus.copycats.foundation.copycat.ICopycatBlockEntity copycat
                    ? copycat.getMaterial() : null;
        }
    }
}
