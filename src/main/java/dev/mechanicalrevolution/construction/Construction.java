package dev.mechanicalrevolution.construction;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.entity.WeldEntity;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.network.AdjustPayload;

/** A building that is being made: one plan at one site. */
public final class Construction {
	private final Plan plan;
	private final Site site;
	private final List<Plan.Entry> entries;

	public Construction(Plan plan, Site site) {
		this.plan = plan;
		this.site = site;
		entries = plan.entries(site.quarters());
	}

	public boolean isOf(Plan otherPlan, Site otherSite) {
		return plan.equals(otherPlan) && site.equals(otherSite);
	}

	public Site site() {
		return site;
	}

	public int size() {
		return entries.size();
	}

	public BlockPos place(Plan.Entry entry) {
		return site.corner().offset(entry.pos());
	}

	/** Everything that does not stand yet, from the bottom to the top. Places that are not loaded count as missing. */
	public List<Plan.Entry> missing(Level level) {
		List<Plan.Entry> result = new ArrayList<>();

		for (Plan.Entry entry : entries) {
			BlockPos pos = place(entry);

			if (!level.isLoaded(pos) || !BuildingBlocks.matches(level.getBlockState(pos), entry.state())) {
				result.add(entry);
			}
		}

		return result;
	}

	/** Whether a block can be placed right now by somebody. */
	public boolean canPlace(ServerLevel level, Plan.Entry entry, Player builder) {
		BlockPos pos = place(entry);
		return level.isLoaded(pos) && level.mayInteract(builder, pos) && BuildingBlocks.canPlace(level, pos, entry.state());
	}

	/** Places a block and sets the machine in it as it was in the original. */
	public void put(ServerLevel level, Plan.Entry entry) {
		BlockPos pos = place(entry);
		BuildingBlocks.place(level, pos, entry.state());

		if (entry.setting() != null && level.getBlockEntity(pos) instanceof Adjustable adjustable) {
			adjustable.setValue(AdjustPayload.snap(entry.setting(), adjustable));
		}
	}

	/** Welds the copy where the original was welded. Doing it twice changes nothing. */
	public void weld(ServerLevel level) {
		for (MovingStructure.Weld weld : plan.welds(site.quarters())) {
			BlockPos from = site.corner().offset(weld.from());
			BlockPos to = site.corner().offset(weld.to());

			if (level.getEntitiesOfClass(WeldEntity.class, new AABB(from), known -> known.contains(from) && known.contains(to)).isEmpty()) {
				level.addFreshEntity(new WeldEntity(level, from, to));
			}
		}
	}

	/**
	 * Builds everything at once and without material. Blocks that need others to hold them wait until those stand.
	 *
	 * @return number of blocks that had no place
	 */
	public int finish(ServerLevel level, Player builder) {
		List<Plan.Entry> open = missing(level);
		int before;

		do {
			before = open.size();
			open.removeIf(entry -> {
				boolean possible = canPlace(level, entry, builder);

				if (possible) {
					put(level, entry);
				}

				return possible;
			});
		} while (open.size() < before);

		weld(level);
		return open.size();
	}
}
