package lowa.charts;

import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.Vec3;

/** A validated inclusive plot box. All coordinates in Cloud are relative to its minimum. */
record Plot(int x, int y, int z, int dx, int dy, int dz) {
    static Plot of(SubLevel ship) {
        var box = ship.getPlot().getBoundingBox();
        if (box == null) return null;
        long dx = (long) box.maxX() - box.minX() + 1;
        long dy = (long) box.maxY() - box.minY() + 1;
        long dz = (long) box.maxZ() - box.minZ() + 1;
        if (dx <= 0 || dy <= 0 || dz <= 0 ||
                dx > Projection.MAX_SIDE || dy > Projection.MAX_SIDE || dz > Projection.MAX_SIDE) return null;
        return new Plot(box.minX(), box.minY(), box.minZ(), (int) dx, (int) dy, (int) dz);
    }

    Projection.Frame pose(SubLevel ship) {
        var pose = ship.logicalPose();
        var origin = new Vec3(x + .5, y + .5, z + .5);
        var world = pose.transformPosition(origin);
        return new Projection.Frame(world.x, world.y, world.z,
                axis(pose.transformPosition(origin.add(1, 0, 0)), world),
                axis(pose.transformPosition(origin.add(0, 1, 0)), world),
                axis(pose.transformPosition(origin.add(0, 0, 1)), world));
    }

    private static Projection.Axis axis(Vec3 next, Vec3 origin) {
        return new Projection.Axis(next.x - origin.x, next.y - origin.y, next.z - origin.z);
    }

    boolean scan(SubLevel ship, Cloud cloud, BlockColors colors) {
        cloud.begin();
        var pos = new BlockPos.MutableBlockPos();
        for (var holder : ship.getPlot().getLoadedChunks()) {
            var chunk = holder.getChunk();
            if (chunk == null) continue;
            int bx = chunk.getPos().getMinBlockX(), bz = chunk.getPos().getMinBlockZ();
            int x0 = Math.max(0, x - bx), x1 = Math.min(16, x + dx - bx);
            int z0 = Math.max(0, z - bz), z1 = Math.min(16, z + dz - bz);
            if (x0 >= x1 || z0 >= z1) continue;
            var sections = chunk.getSections();
            for (int i = 0; i < sections.length; i++) {
                var section = sections[i];
                if (section.hasOnlyAir()) continue;
                int by = chunk.getSectionYFromSectionIndex(i) * 16;
                int y0 = Math.max(0, y - by), y1 = Math.min(16, y + dy - by);
                for (int iy = y0; iy < y1; iy++) {
                    for (int iz = z0; iz < z1; iz++) {
                        for (int ix = x0; ix < x1; ix++) {
                            var state = section.getBlockState(ix, iy, iz);
                            if (state.isAir() || state.getRenderShape() == RenderShape.INVISIBLE) continue;
                            pos.set(bx + ix, by + iy, bz + iz);
                            int pixel = colors.read(chunk, pos, state);
                            if (!cloud.add(pos.getX() - x, pos.getY() - y, pos.getZ() - z, pixel)) return false;
                        }
                    }
                }
            }
        }
        return true;
    }
}
