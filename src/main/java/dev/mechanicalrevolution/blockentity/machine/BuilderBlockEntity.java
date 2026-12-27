package dev.mechanicalrevolution.blockentity.machine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

import org.jetbrains.annotations.Nullable;

import org.joml.Quaternionf;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import dev.mechanicalrevolution.blockentity.ClientTicking;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.construction.BuildingBlocks;
import dev.mechanicalrevolution.construction.Construction;
import dev.mechanicalrevolution.construction.Plan;
import dev.mechanicalrevolution.construction.Site;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModComponents;
import dev.mechanicalrevolution.registry.ModItems;

/**
 * Builds what a blueprint shows, block by block from the bottom to the top. The material comes from its own slots and from all
 * storages next to it. A redstone signal stops it.
 */
public class BuilderBlockEntity extends MachineBlockEntity implements RedstoneListener, ClientTicking, Usable {
	/** Second mode: do not show players what is still missing. */
	public static final int HIDDEN = 1;
	/** Ticks for one block at 64 RPM. */
	private static final double TICKS = 8;
	private static final double RANGE = 64;
	private static final int SURVEY_INTERVAL = 20;
	private static final int PREVIEW_INTERVAL = 10;
	private static final int LONGEST_PREVIEW = 400;
	private static final int SHOWN_ITEMS = 3;

	private static final Codec<List<Item>> ITEMS = BuiltInRegistries.ITEM.byNameCodec().listOf();

	/** What the machine is doing or waiting for. */
	public enum Status {
		NO_PLAN, NO_SITE, TOO_FAR, STOPPED, BUILDING, NO_MATERIAL, BLOCKED, FINISHED;

		public String key() {
			return "builder_" + name().toLowerCase(Locale.ROOT);
		}
	}

	/** Material that was not found, with the amount the whole building still needs. */
	public record Lack(Item item, int amount) {
	}

	private @Nullable Construction construction;
	private Status status = Status.NO_PLAN;
	private boolean stopped;
	private int built;
	private int total;
	private List<Lack> lacking = List.of();

	// Only on the server
	private List<Plan.Entry> open = new ArrayList<>();
	private final Set<Item> notFound = new HashSet<>();
	private int untilSurvey;
	/** Set when no block could be placed, until the next survey. */
	private boolean stuck;

	// Only for players
	private List<Plan.Entry> preview = List.of();
	private int untilPreview;
	private final Quaternionf aim = new Quaternionf();

	public BuilderBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.BUILDER, pos, state, MachineKind.BUILDER);
	}

	public Status status() {
		return status;
	}

	public int built() {
		return built;
	}

	public int total() {
		return total;
	}

	public List<Lack> lacking() {
		return lacking;
	}

	@Override
	public ItemStack shownItem() {
		return ItemStack.EMPTY;
	}

	@Override
	protected boolean accepts(int slot, ItemStack stack) {
		return stack.is(ModItems.BLUEPRINT) == (slot == 0);
	}

	@Override
	public void onRedstone(boolean powered) {
		stopped = powered;
	}

	/** A click with a blueprint puts it in. */
	@Override
	public InteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Direction side) {
		if (!stack.is(ModItems.BLUEPRINT) || !getItem(0).isEmpty()) {
			return InteractionResult.PASS;
		}

		if (level != null && !level.isClientSide()) {
			setItem(0, stack.copyWithCount(1));
			stack.shrink(1);
			sync();
		}

		return InteractionResult.SUCCESS;
	}

	/** Reads the blueprint again after somebody has changed it. */
	private @Nullable Construction construction() {
		Plan plan = getItem(0).get(ModComponents.PLAN);
		Site site = getItem(0).get(ModComponents.SITE);

		if (plan == null || site == null) {
			construction = null;
		} else if (construction == null || !construction.isOf(plan, site)) {
			construction = new Construction(plan, site);
			untilSurvey = 0;
			untilPreview = 0;
		}

		return construction;
	}

	private void setStatus(Status next) {
		if (status != next) {
			status = next;
			sync();
		}
	}

	@Override
	protected boolean work(ServerLevel level, double rate) {
		Construction current = construction();

		if (current == null || !current.site().corner().closerThan(worldPosition, RANGE)) {
			boolean planned = getItem(0).get(ModComponents.PLAN) != null;
			setStatus(!planned ? Status.NO_PLAN : current == null ? Status.NO_SITE : Status.TOO_FAR);
			progress = 0;
			return false;
		}

		if (--untilSurvey <= 0) {
			untilSurvey = SURVEY_INTERVAL;
			survey(level, current);
		}

		if (stopped || open.isEmpty()) {
			if (open.isEmpty() && status != Status.FINISHED) {
				current.weld(level);
			}

			setStatus(open.isEmpty() ? Status.FINISHED : Status.STOPPED);
			progress = 0;
			return false;
		}

		if (stuck) {
			return false;
		}

		if (status != Status.NO_MATERIAL && status != Status.BLOCKED) {
			setStatus(Status.BUILDING);
		}

		progress += rate / TICKS;

		while (progress >= 1 && !open.isEmpty()) {
			progress -= 1;

			if (!buildNext(level, current)) {
				progress = 0;
				stuck = true;
				setStatus(notFound.isEmpty() ? Status.BLOCKED : Status.NO_MATERIAL);
				return false;
			}
		}

		return true;
	}

	/** Compares the building with its plan and notes what the players should know. */
	private void survey(ServerLevel level, Construction current) {
		open = current.missing(level);
		stuck = false;
		List<Lack> needed = new ArrayList<>();

		for (Item item : notFound) {
			int amount = open.stream().map(entry -> BuildingBlocks.cost(entry.state())).filter(cost -> cost.is(item)).mapToInt(ItemStack::getCount).sum();

			if (amount > 0 && needed.size() < SHOWN_ITEMS) {
				needed.add(new Lack(item, amount));
			}
		}

		notFound.clear();
		int standing = current.size() - open.size();

		if (standing != built || total != current.size() || !needed.equals(lacking)) {
			built = standing;
			total = current.size();
			lacking = List.copyOf(needed);
			sync();
		}
	}

	/** Places the lowest block that has material, support and room. Returns false when there is none. */
	private boolean buildNext(ServerLevel level, Construction current) {
		FakePlayer hand = FakePlayer.get(level);

		for (int index = 0; index < open.size(); index++) {
			Plan.Entry entry = open.get(index);
			ItemStack cost = BuildingBlocks.cost(entry.state());

			if (notFound.contains(cost.getItem()) || !current.canPlace(level, entry, hand)) {
				continue;
			}

			if (!take(level, cost)) {
				notFound.add(cost.getItem());
				continue;
			}

			current.put(level, entry);
			open.remove(index);
			show(level, Vec3.atCenterOf(current.place(entry)), entry.state());
			setStatus(Status.BUILDING);
			return true;
		}

		return false;
	}

	/** Takes the items for one block out of the own slots and the storages around. Takes nothing when there are too few. */
	private boolean take(ServerLevel level, ItemStack cost) {
		int own = 0;

		for (int slot = 1; slot < getContainerSize(); slot++) {
			own += ItemStack.isSameItemSameComponents(getItem(slot), cost) ? getItem(slot).getCount() : 0;
		}

		int fromSlots = Math.min(own, cost.getCount());
		long left = cost.getCount() - fromSlots;

		try (Transaction transaction = Transaction.openOuter()) {
			for (Direction side : Direction.values()) {
				Storage<ItemVariant> storage = left <= 0 ? null : ItemStorage.SIDED.find(level, worldPosition.relative(side), side.getOpposite());
				left -= storage == null ? 0 : storage.extract(ItemVariant.of(cost), left, transaction);
			}

			if (left > 0) {
				return false;
			}

			transaction.commit();
		}

		for (int slot = 1; slot < getContainerSize() && fromSlots > 0; slot++) {
			ItemStack stack = getItem(slot);

			if (ItemStack.isSameItemSameComponents(stack, cost)) {
				int taken = Math.min(fromSlots, stack.getCount());
				stack.shrink(taken);
				fromSlots -= taken;
				setChanged();
			}
		}

		return true;
	}

	/** Sparks run from the machine to the new block, and the block sounds as if somebody had placed it. */
	private void show(ServerLevel level, Vec3 place, BlockState state) {
		Vec3 from = Vec3.atCenterOf(worldPosition).add(0, 0.6, 0);
		Vec3 way = place.subtract(from);
		int sparks = Math.clamp((int) way.length(), 2, 12);

		for (int spark = 1; spark <= sparks; spark++) {
			Vec3 at = from.add(way.scale((double) spark / sparks));
			level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}

		SoundType sound = state.getSoundType();
		level.playSound(null, BlockPos.containing(place), sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
	}

	/** Small copies of the blocks that are still missing, for the players. */
	public List<Plan.Entry> preview() {
		return mode() == HIDDEN || construction == null ? List.of() : preview;
	}

	/**
	 * Lets the head glide towards its next goal. Called once per frame.
	 *
	 * @param goal place compared with this machine, or null to look at the horizon
	 */
	public Quaternionf aim(@Nullable BlockPos goal) {
		Quaternionf wanted = new Quaternionf();

		if (goal != null) {
			double height = goal.getY() - 0.5;
			wanted.rotateY((float) Math.atan2(goal.getX(), goal.getZ())).rotateX((float) -Math.atan2(height, Math.hypot(goal.getX(), goal.getZ())));
		}

		return aim.slerp(wanted, 0.12F);
	}

	/** Place of a planned block compared with this machine. */
	public BlockPos offset(Plan.Entry entry) {
		return construction == null ? BlockPos.ZERO : construction.place(entry).subtract(worldPosition);
	}

	@Override
	public void clientTick() {
		Construction current = construction();

		if (current == null || level == null || mode() == HIDDEN) {
			preview = List.of();
		} else if (--untilPreview <= 0) {
			untilPreview = PREVIEW_INTERVAL;
			List<Plan.Entry> missing = current.missing(level);
			preview = missing.size() > LONGEST_PREVIEW ? List.copyOf(missing.subList(0, LONGEST_PREVIEW)) : missing;
		}
	}

	/** For the window: the part of the building that stands. */
	@Override
	protected double shownProgress() {
		return total == 0 ? 0 : (double) built / total;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept(status.key(), "");

		if (total > 0) {
			lines.accept("builder_progress", built + " / " + total);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putString("Status", status.name());
		output.putBoolean("Stopped", stopped);
		output.putInt("Built", built);
		output.putInt("Total", total);
		output.store("LackingItems", ITEMS, lacking.stream().map(Lack::item).toList());
		output.putIntArray("LackingAmounts", lacking.stream().mapToInt(Lack::amount).toArray());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		String saved = input.getStringOr("Status", "");
		status = List.of(Status.values()).stream().filter(known -> known.name().equals(saved)).findFirst().orElse(Status.NO_PLAN);
		stopped = input.getBooleanOr("Stopped", false);
		built = input.getIntOr("Built", 0);
		total = input.getIntOr("Total", 0);
		List<Item> items = input.read("LackingItems", ITEMS).orElse(List.of());
		int[] amounts = input.getIntArray("LackingAmounts").orElse(new int[0]);
		lacking = IntStream.range(0, Math.min(items.size(), amounts.length)).mapToObj(index -> new Lack(items.get(index), amounts[index])).toList();
	}
}
