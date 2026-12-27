package dev.mechanicalrevolution.client.render;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.mojang.blaze3d.vertex.PoseStack;

import org.joml.Matrix4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.block.MovingPartBlock;
import dev.mechanicalrevolution.block.MovingPartBlock.Part;
import dev.mechanicalrevolution.client.hud.Readings;
import dev.mechanicalrevolution.registry.ModBlocks;

/** The moving parts of one block with their places for a single frame. Lengths are in blocks, angles in radians. */
public final class PartCollector {
	private static final float QUARTER = (float) (Math.PI / 2);

	private record Placed(BlockState state, Matrix4f pose) {
	}

	private record PlacedItem(ItemStackRenderState item, Matrix4f pose) {
	}

	private record PlacedText(FormattedCharSequence text, int width, Matrix4f pose, int color, boolean shines) {
	}

	/** A rectangle in the plane of its matrix, which starts in the lower left corner. */
	private record PlacedPicture(Identifier texture, Matrix4f pose, float width, float height, float left, float top, float right, float bottom) {
	}

	private final Function<BlockPos, BlockState> surroundings;
	private final Function<BlockPos, BlockEntity> neighbours;
	private final List<Placed> parts = new ArrayList<>();
	private final List<PlacedItem> items = new ArrayList<>();
	private final List<PlacedText> texts = new ArrayList<>();
	private final List<PlacedPicture> pictures = new ArrayList<>();

	public PartCollector() {
		this(pos -> Blocks.AIR.defaultBlockState(), pos -> null);
	}

	/**
	 * @param surroundings finds the neighbours of blocks that belong to no world
	 * @param neighbours   the same for their block entities
	 */
	public PartCollector(Function<BlockPos, BlockState> surroundings, Function<BlockPos, BlockEntity> neighbours) {
		this.surroundings = surroundings;
		this.neighbours = neighbours;
	}

	/** What instruments would say about a block that belongs to no world. */
	List<Readings.Line> example(BlockPos pos) {
		Readings readings = Readings.of(neighbours.apply(pos));
		return readings == null ? List.of() : readings.lines();
	}

	/** Whether a block travels on a moving structure, where its position does not belong to the world. */
	static boolean isTravelling(BlockEntity block) {
		return block.getLevel() != null && block.getLevel().getBlockEntity(block.getBlockPos()) != block;
	}

	/** The block next to another one, for parts that connect neighbours. */
	BlockState neighbour(BlockEntity block, Direction side) {
		BlockPos pos = block.getBlockPos().relative(side);
		return block.getLevel() == null ? surroundings.apply(pos) : block.getLevel().getBlockState(pos);
	}

	public void add(Part part, Matrix4f pose) {
		parts.add(new Placed(ModBlocks.MOVING_PART.defaultBlockState().setValue(MovingPartBlock.PART, part), pose));
	}

	/** An ordinary block drawn at an unusual place. */
	public void add(BlockState state, Matrix4f pose) {
		parts.add(new Placed(state, pose));
	}

	/** An item centred on the origin of the matrix, one block large and facing south. */
	public void addItem(ItemStack stack, Matrix4f pose) {
		if (!stack.isEmpty()) {
			ItemStackRenderState item = new ItemStackRenderState();
			Minecraft minecraft = Minecraft.getInstance();
			minecraft.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.FIXED, minecraft.level, null, 0);
			items.add(new PlacedItem(item, pose));
		}
	}

	/**
	 * A line of text centred on the origin of the matrix. One unit is one pixel of the font.
	 *
	 * @param shines whether it can be read in the dark
	 */
	public void addText(String text, Matrix4f pose, int color, boolean shines) {
		texts.add(new PlacedText(Component.literal(text).getVisualOrderText(), Minecraft.getInstance().font.width(text), pose, color, shines));
	}

	/**
	 * A picture that shines by itself, facing south. As much of it is shown as fits into the rectangle without distortion; the
	 * lower edge, where the time stands, is never cut off.
	 *
	 * @param pose  its origin is the lower left corner of the rectangle
	 * @param shape width of the whole picture divided by its height
	 */
	public void addPicture(Identifier texture, Matrix4f pose, float width, float height, float shape) {
		float across = Math.min(1, width / height / shape);
		float down = Math.min(1, height / width * shape);
		pictures.add(new PlacedPicture(texture, pose, width, height, (1 - across) / 2, 1 - down, (1 + across) / 2, 1));
	}

	/**
	 * A part on an axle through the centre of the block.
	 *
	 * @param side  where the top of the model points
	 * @param angle around the positive direction of the axis, like all speeds
	 */
	public void spin(Part part, Direction side, double angle) {
		add(part, uncentred(turn(centred(), side.getAxis(), angle).mul(towards(side))));
	}

	/** Matrix whose origin is the centre of the block. */
	public static Matrix4f centred() {
		return new Matrix4f().translation(0.5F, 0.5F, 0.5F);
	}

	/** Goes back to the corner, where models have their origin. */
	public static Matrix4f uncentred(Matrix4f pose) {
		return pose.translate(-0.5F, -0.5F, -0.5F);
	}

	public static Matrix4f turn(Matrix4f pose, Direction.Axis axis, double angle) {
		float radians = (float) (angle % (2 * Math.PI));
		return switch (axis) {
			case X -> pose.rotateX(radians);
			case Y -> pose.rotateY(radians);
			case Z -> pose.rotateZ(radians);
		};
	}

	/** Rotation that makes the top of a model point to a side. */
	public static Matrix4f towards(Direction side) {
		return switch (side) {
			case UP -> new Matrix4f();
			case DOWN -> new Matrix4f().rotateX(2 * QUARTER);
			case EAST -> new Matrix4f().rotateZ(-QUARTER);
			case WEST -> new Matrix4f().rotateZ(QUARTER);
			case SOUTH -> new Matrix4f().rotateX(QUARTER);
			case NORTH -> new Matrix4f().rotateX(-QUARTER);
		};
	}

	/** Rotation that makes the south side of a model point to a side. */
	public static Matrix4f front(Direction side) {
		return switch (side) {
			case SOUTH -> new Matrix4f();
			case EAST -> new Matrix4f().rotateY(QUARTER);
			case NORTH -> new Matrix4f().rotateY(2 * QUARTER);
			case WEST -> new Matrix4f().rotateY(-QUARTER);
			case UP -> new Matrix4f().rotateX(-QUARTER);
			case DOWN -> new Matrix4f().rotateX(QUARTER);
		};
	}

	/** Translates an angle around the positive axis into one around the direction in which a side points. */
	public static double around(Direction side, double angle) {
		return side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? angle : -angle;
	}

	void clear() {
		parts.clear();
		items.clear();
		texts.clear();
		pictures.clear();
	}

	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light) {
		for (Placed part : parts) {
			poseStack.pushPose();
			poseStack.mulPose(part.pose());
			collector.submitBlock(poseStack, part.state(), light, OverlayTexture.NO_OVERLAY, 0);
			poseStack.popPose();
		}

		for (PlacedPicture picture : pictures) {
			poseStack.pushPose();
			poseStack.mulPose(picture.pose);
			collector.submitCustomGeometry(poseStack, RenderTypes.text(picture.texture), (pose, vertices) -> {
				vertices.addVertex(pose, 0, picture.height, 0).setColor(-1).setUv(picture.left, picture.top).setLight(LightTexture.FULL_BRIGHT);
				vertices.addVertex(pose, 0, 0, 0).setColor(-1).setUv(picture.left, picture.bottom).setLight(LightTexture.FULL_BRIGHT);
				vertices.addVertex(pose, picture.width, 0, 0).setColor(-1).setUv(picture.right, picture.bottom).setLight(LightTexture.FULL_BRIGHT);
				vertices.addVertex(pose, picture.width, picture.height, 0).setColor(-1).setUv(picture.right, picture.top).setLight(LightTexture.FULL_BRIGHT);
			});
			poseStack.popPose();
		}

		for (PlacedItem placed : items) {
			poseStack.pushPose();
			poseStack.mulPose(placed.pose());
			placed.item().submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
			poseStack.popPose();
		}

		for (PlacedText placed : texts) {
			poseStack.pushPose();
			poseStack.mulPose(placed.pose());
			collector.submitText(poseStack, -placed.width() / 2.0F, -4, placed.text(), false, Font.DisplayMode.POLYGON_OFFSET,
					placed.shines() ? LightTexture.FULL_BRIGHT : light, placed.color(), 0, 0);
			poseStack.popPose();
		}
	}
}
