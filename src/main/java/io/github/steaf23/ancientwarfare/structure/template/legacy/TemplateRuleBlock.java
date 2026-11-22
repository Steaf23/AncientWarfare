package io.github.steaf23.ancientwarfare.structure.template.legacy;


import com.mojang.serialization.Codec;
import io.github.steaf23.ancientwarfare.core.registry.AWBlocks;
import io.github.steaf23.ancientwarfare.core.util.CoinMetal;
import io.github.steaf23.ancientwarfare.structure.block.CoinStackBlock;
import io.github.steaf23.ancientwarfare.structure.block.advancedspawner.AdvancedSpawnerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeetrootBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.MissingResourceException;
import java.util.Optional;
import java.util.Set;


public class TemplateRuleBlock extends TemplateRule {

	protected BlockState state = Blocks.AIR.defaultBlockState();
	private Identifier legacyId;
	private CompoundTag jsonRule = null;
	private boolean placeInSurvival = false;
	private CompoundTag nbt = new CompoundTag();

	List<String> failComment = List.of();

	public TemplateRuleBlock() {
	}

	@Override
	public List<ItemStack> getResources() {
		return List.of();
	}

	@Override
	public boolean shouldPlaceOnBuildPass(Level world, int turns, BlockPos pos, int buildPass) {
		return false;
	}

	@Override
	public boolean placeInSurvival() {

		return state.getBlock() != Blocks.AIR && placeInSurvival;
	}

	@Override
	protected String getRuleType() {
		return "rule";
	}

	@Override
	public void parseRule(ValueInput tag) {
		try {
			legacyId = Identifier.parse(tag.childOrEmpty("blockState").getStringOr("blockName", "minecraft:air"));
			List<String> failReason = new ArrayList<>();
			state = readBlockState(tag, failReason);
			if (!failReason.isEmpty()) {
				failComment = failReason;
				state = AWBlocks.INVALID_CONVERSION.defaultBlockState();
				this.nbt = new CompoundTag();
				this.nbt.store("comment", Codec.STRING.listOf(), failComment);
			} else {
				this.nbt = tag.read("teData", CompoundTag.CODEC).orElse(new CompoundTag());
			}
		} catch (MissingResourceException e) {
//			AncientWarfareStructure.LOG.warn("Unable to find blockstate while parsing structure template thus replacing it with air - {}.", e.getMessage());
			state = Blocks.AIR.defaultBlockState();
		} catch (TemplateParsingException.TemplateRuleParsingException e) {
			System.out.println(e.getMessage());
			state = Blocks.AIR.defaultBlockState();
		}
	}

	public BlockState getState() {
		return state;
	}

	public void writeBlockEntityData(HolderLookup.Provider registries, ValueOutput output) {
		if (!failComment.isEmpty()) {
			output.putString("id", "ancientwarfare:invalid_conversion");
			output.store("comment", Codec.STRING.listOf(), failComment);
			this.state = AWBlocks.INVALID_CONVERSION.defaultBlockState();
			return;
		}

		ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, registries, nbt);
		TemplateBlockEntityDataParser.TileEntityConversionContext context = new TemplateBlockEntityDataParser.TileEntityConversionContext(
				legacyId,
				state,
				input,
				registries
		);
		failComment = TemplateBlockEntityDataParser.convert(context, output);
		if (!failComment.isEmpty()) {
			output.putString("id", "ancientwarfare:invalid_conversion");
			output.store("comment", Codec.STRING.listOf(), failComment);
			this.state = AWBlocks.INVALID_CONVERSION.defaultBlockState();
		}
	}
//
//	@Nullable
//	public TileEntity getTileEntity(int turns) {
//		return null;
//	}

	@SuppressWarnings("squid:S1172")
	public boolean isDynamicallyRendered(int turns) {
		return false;
	}


	public BlockState readBlockState(ValueInput data, List<String> failComment) throws TemplateParsingException.TemplateRuleParsingException {
		ValueInput blockStateData = data.childOrEmpty("blockState");
		Identifier originalId = Identifier.parse(blockStateData.getStringOr("blockName", "minecraft:air"));
		Identifier blockId = originalId;
		Set<String> propertiesToIgnore = new HashSet<>();
		ValueInput stateProperties = blockStateData.childOrEmpty("properties");
		if (blockId.getNamespace().equals("minecraft")) {
			switch (blockId.getPath()) {
				case "planks", "log", "log2" -> {
					String variant = stateProperties.getStringOr("variant", "");
					if (variant.isEmpty()) {
						return Blocks.AIR.defaultBlockState();
					}
					blockId = Identifier.withDefaultNamespace(variant + "_" + blockId.getPath().replace("2", ""));
				}
				case "wooden_slab", "double_wooden_slab" -> {
					String variant = stateProperties.getStringOr("variant", "");
					if (variant.isEmpty()) {
						return Blocks.AIR.defaultBlockState();
					}
					blockId = Identifier.withDefaultNamespace(variant + "_slab");
				}
				case "wooden_door" -> blockId = Identifier.withDefaultNamespace("oak_door");
				case "lit_pumpkin" -> {
					if (stateProperties.getString("lit").equals("false")) {
						blockId = Identifier.withDefaultNamespace("carved_pumpkin");
					} else {
						blockId = Identifier.withDefaultNamespace("jack_o_lantern");
					}
					propertiesToIgnore.add("lit");
				}
				case "pumpkin" -> {
					blockId = Identifier.withDefaultNamespace("carved_pumpkin");
				}
				case "magma" -> blockId = Identifier.withDefaultNamespace("magma_block");
				case "fence" -> blockId = Identifier.withDefaultNamespace("oak_fence");
				case "fence_gate" -> blockId = Identifier.withDefaultNamespace("oak_fence_gate");
				case "noteblock" -> blockId = Identifier.withDefaultNamespace("note_block");
				case "golden_rail" -> blockId = Identifier.withDefaultNamespace("powered_rail");
				case "stonebrick" -> {
					String variant = stateProperties.getStringOr("variant", "");
					blockId = switch (variant) {
						case "stonebrick" -> Identifier.withDefaultNamespace("stone_bricks");
						case "chiseled_stonebrick" -> Identifier.withDefaultNamespace("chiseled_stone_bricks");
						case "mossy_stonebrick" -> Identifier.withDefaultNamespace("mossy_stone_bricks");
						case "cracked_stonebrick" -> Identifier.withDefaultNamespace("cracked_stone_bricks");
						default -> Identifier.withDefaultNamespace(variant);
					};
				}
				case "bed" -> {
					int bedColor = data.getIntOr("bedColor", 0);
					blockId = Identifier.withDefaultNamespace(DyeColor.byId(bedColor).getName() + "_bed");
				}
				case "dirt" -> {
					String variant = stateProperties.getStringOr("variant", "");
					if (variant.isEmpty()) {
						return Blocks.AIR.defaultBlockState();
					}

					if (variant.equals("coarse_dirt")) {
						blockId = Identifier.withDefaultNamespace("coarse_dirt");
					}

					if (stateProperties.getStringOr("snowy", "false").equals("false")) {
						blockId = Identifier.withDefaultNamespace("dirt");
						propertiesToIgnore.add("snowy");
					} else {
						blockId = Identifier.withDefaultNamespace("grass_block");
					}
				}
				case "frosted_ice" -> {
					blockId = Identifier.withDefaultNamespace("ice");
					propertiesToIgnore.add("age");
				}
				case "grass_path" -> blockId = Identifier.withDefaultNamespace("dirt_path");
				case "stone_stairs" -> blockId = Identifier.withDefaultNamespace("cobblestone_stairs");
				case "nether_brick" -> blockId = Identifier.withDefaultNamespace("nether_bricks");
				case "daylight_detector_inverted" -> blockId = Identifier.withDefaultNamespace("daylight_detector");
				case "red_nether_brick" -> blockId = Identifier.withDefaultNamespace("red_nether_bricks");
				case "web" -> blockId = Identifier.withDefaultNamespace("cobweb");
				case "snow_layer" -> blockId = Identifier.withDefaultNamespace("snow");
				case "trapdoor" -> blockId = Identifier.withDefaultNamespace("oak_trapdoor");
				case "wooden_button" -> blockId = Identifier.withDefaultNamespace("oak_button");
				case "wooden_pressure_plate" -> blockId = Identifier.withDefaultNamespace("oak_pressure_plate");
				case "silver_glazed_terracotta" ->
						blockId = Identifier.withDefaultNamespace("light_gray_glazed_terracotta");
				case "grass" -> blockId = Identifier.withDefaultNamespace("grass_block");
				case "end_bricks" -> blockId = Identifier.withDefaultNamespace("end_stone_bricks");
				case "slime" -> blockId = Identifier.withDefaultNamespace("slime_block");
				case "quartz_ore" -> blockId = Identifier.withDefaultNamespace("nether_quartz_ore");
				case "reeds" -> blockId = Identifier.withDefaultNamespace("sugar_cane");
				case "deadbush" -> blockId = Identifier.withDefaultNamespace("dead_bush");
				case "melon_block" -> blockId = Identifier.withDefaultNamespace("melon");
				case "portal" -> blockId = Identifier.withDefaultNamespace("nether_portal");
				case "mob_spawner" -> blockId = Identifier.withDefaultNamespace("spawner");
				case "lit_furnace" -> blockId = Identifier.withDefaultNamespace("furnace");
				case "lit_redstone_lamp" -> blockId = Identifier.withDefaultNamespace("redstone_lamp");
				case "lit_redstone_ore" -> blockId = Identifier.withDefaultNamespace("redstone_ore");
				case "powered_repeater" -> blockId = Identifier.withDefaultNamespace("repeater");
				case "unpowered_repeater" -> blockId = Identifier.withDefaultNamespace("repeater");
				case "unpowered_comparator" -> blockId = Identifier.withDefaultNamespace("comparator");
				case "powered_comparator" -> blockId = Identifier.withDefaultNamespace("comparator");
				case "hardened_clay" -> blockId = Identifier.withDefaultNamespace("terracotta");
				case "waterlily" -> blockId = Identifier.withDefaultNamespace("lily_pad");
				case "brick_block" -> blockId = Identifier.withDefaultNamespace("bricks");
				case "stained_hardened_clay" -> {
					blockId = Identifier.withDefaultNamespace(getColorString(blockStateData) + "_terracotta");
				}
				case "leaves", "leaves2" -> {
					blockId = Identifier.withDefaultNamespace(stateProperties.getStringOr("variant", blockId.getPath()) + "_leaves");
				}
				case "brown_mushroom_block", "red_mushroom_block" -> {
					if (stateProperties.getStringOr("variant", "").equals("stem")) {
						blockId = Identifier.withDefaultNamespace("mushroom_stem");
					}
				}
				case "sapling" -> {
					blockId = Identifier.withDefaultNamespace(stateProperties.getStringOr("type", blockId.getPath()) + "_sapling");
				}
				case "stained_glass", "stained_glass_pane", "wool", "carpet", "concrete", "concrete_powder" -> {
					blockId = Identifier.withDefaultNamespace(getColorString(blockStateData) + "_" + blockId.getPath());
				}
				case "wall_banner" -> {
					// banner color ids are somehow inverted compared to normal dye color ids
					DyeColor bannerColor = DyeColor.byId(15 - data.childOrEmpty("teData").getIntOr("Base", 0));
					blockId = Identifier.withDefaultNamespace(bannerColor.getSerializedName() + "_wall_banner");
				}
				case "standing_banner" -> {
					DyeColor bannerColor = DyeColor.byId(15 - data.childOrEmpty("teData").getIntOr("Base", 0));
					blockId = Identifier.withDefaultNamespace(bannerColor.getSerializedName() + "_banner");
				}
				case "sandstone", "red_sandstone" -> {
					blockId = Identifier.withDefaultNamespace(stateProperties.getStringOr("type", blockId.getPath()));
				}
				case "stone_slab", "double_stone_slab", "stone_slab2", "double_stone_slab2" -> {
					String variant = stateProperties.getStringOr("variant", "stone");
					variant = variant.equals("stone") ? "smooth_stone" : variant;
					variant = variant.equals("wood_old") ? "oak" : variant;
					blockId = Identifier.withDefaultNamespace(variant + "_slab");

					if (originalId.getPath().contains("double_stone_slab")) {
						if (stateProperties.getStringOr("seamless", "false").equals("true")) {
							String smoothVariant = stateProperties.getStringOr("variant", "stone");

							if (!smoothVariant.equals("nether_brick") && !smoothVariant.equals("stone_brick")) {
								blockId = Identifier.withDefaultNamespace("smooth_" + stateProperties.getStringOr("variant", "stone"));
								propertiesToIgnore.add("type");
							}
						}
					}
				}
				case "quartz_block" -> {
					switch (stateProperties.getStringOr("variant", "default")) {
						case "chiseled" -> blockId = Identifier.withDefaultNamespace("chiseled_quartz_block");
						case "lines_x", "lines_y", "lines_z" ->
								blockId = Identifier.withDefaultNamespace("quartz_pillar");
						default -> blockId = Identifier.withDefaultNamespace("quartz_block");
					}
				}
				case "prismarine" -> {
					blockId = Identifier.withDefaultNamespace(stateProperties.getStringOr("variant", blockId.getPath()));
				}
				case "red_flower", "yellow_flower" -> {
					blockId = Identifier.withDefaultNamespace(getFlowerString(blockStateData));
				}
				case "flower_pot" -> {
					blockId = Identifier.withDefaultNamespace(getFlowerPotString(data.getStringOr("itemName", ""), data.getIntOr("itemMeta", 0)));
				}
				case "skull" -> {
					String skullType = data.childOrEmpty("teData").getStringOr("SkullType", "0b");
					switch (skullType) {
						case "0b" -> blockId = Identifier.withDefaultNamespace("skeleton_skull");
						case "1b" -> blockId = Identifier.withDefaultNamespace("wither_skeleton_skull");
						case "2b" -> blockId = Identifier.withDefaultNamespace("zombie_head");
						case "3b" -> blockId = Identifier.withDefaultNamespace("player_head");
						case "4b" -> blockId = Identifier.withDefaultNamespace("creeper_head");
						case "5b" -> blockId = Identifier.withDefaultNamespace("dragon_head");
					}
				}
				case "monster_egg" -> {
					String blockType = stateProperties.getStringOr("variant", "stone");
					switch (blockType) {
						case "stone" -> blockId = Identifier.withDefaultNamespace("infested_stone");
						case "cobblestone" -> blockId = Identifier.withDefaultNamespace("infested_cobblestone");
						case "stone_brick" -> blockId = Identifier.withDefaultNamespace("infested_stone_bricks");
						case "mossy_brick" -> blockId = Identifier.withDefaultNamespace("infested_mossy_stone_bricks");
						case "cracked_brick" ->
								blockId = Identifier.withDefaultNamespace("infested_cracked_stone_bricks");
						case "chiseled_brick" ->
								blockId = Identifier.withDefaultNamespace("infested_chiseled_stone_bricks");
					}
				}
				case "stone" -> {
					String blockType = stateProperties.getStringOr("variant", "stone");
					blockType = switch (blockType) {
						case "smooth_andesite" -> "polished_andesite";
						case "smooth_diorite" -> "polished_diorite";
						case "smooth_granite" -> "polished_granite";
						default -> blockType;
					};
					blockId = Identifier.withDefaultNamespace(blockType);
				}
				case "tallgrass" -> {
					String grassType = stateProperties.getStringOr("type", "tall_grass");
					if (grassType.equals("tall_grass")) {
						blockId = Identifier.withDefaultNamespace("short_grass");
					} else if (grassType.equals("fern")) {
						blockId = Identifier.withDefaultNamespace("fern");
					} else {
						blockId = Identifier.withDefaultNamespace(grassType);
					}
				}
				case "double_plant" -> {
					String grassType = stateProperties.getStringOr("variant", "double_grass");
					switch (grassType) {
						case "double_grass" -> blockId = Identifier.withDefaultNamespace("tall_grass");
						case "sunflower" -> blockId = Identifier.withDefaultNamespace("sunflower");
						case "syringa" -> blockId = Identifier.withDefaultNamespace("lilac");
						case "double_fern" -> blockId = Identifier.withDefaultNamespace("large_fern");
						case "double_rose" -> blockId = Identifier.withDefaultNamespace("rose_bush");
						case "paeonia" -> blockId = Identifier.withDefaultNamespace("peony");
						default -> blockId = Identifier.withDefaultNamespace(grassType);
					}
					propertiesToIgnore.add("facing");
				}
				case "wall_sign", "standing_sign" -> blockId = Identifier.withDefaultNamespace("oak_sign");
				case "anvil" -> {
					String damage = stateProperties.getStringOr("damage", "0");
					switch (damage) {
						case "0" -> blockId = Identifier.withDefaultNamespace("anvil");
						case "1" -> blockId = Identifier.withDefaultNamespace("chipped_anvil");
						case "2" -> blockId = Identifier.withDefaultNamespace("damaged_anvil");
					}
				}
				case "torch" -> {
					if (stateProperties.getStringOr("facing", "up").equals("up")) {
						blockId = Identifier.withDefaultNamespace("torch");
						propertiesToIgnore.add("facing");
					} else {
						blockId = Identifier.withDefaultNamespace("wall_torch");
					}
				}
				case "melon_stem" -> {
					if (stateProperties.getStringOr("facing", "up").equals("up")) {
						blockId = Identifier.withDefaultNamespace("attached_melon_stem");
						propertiesToIgnore.add("facing");
						propertiesToIgnore.add("age");
					} else {
						blockId = Identifier.withDefaultNamespace("melon_stem");
					}
				}
				case "pumpkin_stem" -> {
					if (stateProperties.getStringOr("facing", "up").equals("up")) {
						blockId = Identifier.withDefaultNamespace("attached_pumpkin_stem");
						propertiesToIgnore.add("facing");
						propertiesToIgnore.add("age");
					} else {
						blockId = Identifier.withDefaultNamespace("pumpkin_stem");
					}
				}
				case "unlit_redstone_torch", "redstone_torch" -> {
					if (stateProperties.getStringOr("facing", "up").equals("up")) {
						blockId = Identifier.withDefaultNamespace("redstone_torch");
						propertiesToIgnore.add("facing");
					} else {
						blockId = Identifier.withDefaultNamespace("redstone_wall_torch");
					}
				}
				case "cauldron" -> {
					if (stateProperties.getStringOr("level", "0").equals("0")) {
						blockId = Identifier.withDefaultNamespace("cauldron");
					} else {
						blockId = Identifier.withDefaultNamespace("water_cauldron");
					}
				}
			}
		} else if (blockId.getNamespace().equals("ancientwarfarestructure")) {
			switch (blockId.getPath()) {
				case "fire_pit" -> blockId = Identifier.withDefaultNamespace("campfire");
				case "advanced_loot_chest", "loot_basket" ->
						blockId = BuiltInRegistries.BLOCK.getKey(AWBlocks.WARDED_BLOCK);
				case "advanced_spawner" -> blockId = BuiltInRegistries.BLOCK.getKey(AWBlocks.ADVANCED_SPAWNER);
				case "urn" -> blockId = Identifier.withDefaultNamespace("decorated_pot");
				case "coin_stack_gold", "coin_stack_copper", "coin_stack_silver", "coin_stack_ancient" ->
						blockId = BuiltInRegistries.BLOCK.getKey(AWBlocks.COIN_STACK);
				case "decorative_flag" -> blockId = BuiltInRegistries.BLOCK.getKey(AWBlocks.FACTION_BANNER);
				case "chair", "table" -> {
					String woodType = stateProperties.getStringOr("variant", "oak");
					blockId = furniture(woodType + "_" + blockId.getPath());
					if (stateProperties.getStringOr("visible", "true").equals("false")) {
						blockId = Identifier.withDefaultNamespace("air");
					}
				}
			}
		}

		// The future is now!
		if (blockId.getNamespace().equals("minecraftfuture")) {
			blockId = Identifier.withDefaultNamespace(blockId.getPath());
		}

		var opt = BuiltInRegistries.BLOCK.get(blockId);
		if (opt.isEmpty()) {
			if (blockId.getNamespace().equals("minecraft")) {
				System.out.println("block with id " + blockId + " not registered");
				failComment.add("Block with id " + blockId + " is not registered on the server");
			} else {
				System.out.println("modded block with id " + blockId + " not registered");
				failComment.add("Modded block with id " + blockId + " is not registered on the server");
			}
			return Blocks.AIR.defaultBlockState();
		}

		Block block = opt.get().value();

		BlockState state = block.defaultBlockState();

		if (originalId.getPath().contains("double_") && originalId.getPath().contains("_slab")) {
			if (blockId.getPath().contains("_slab")) {
				state = tryApplyProperty(propertiesToIgnore, state, BlockStateProperties.SLAB_TYPE, SlabType.DOUBLE);
			}
		}
		if (originalId.getPath().equals("daylight_detector_inverted")) {
			state = tryApplyProperty(propertiesToIgnore, state, BlockStateProperties.INVERTED, true);
		}
		if (originalId.getPath().contains("unlit_")) {
			state = tryApplyProperty(propertiesToIgnore, state, BlockStateProperties.LIT, false);
		} else if (originalId.getPath().contains("lit_")) {
			state = tryApplyProperty(propertiesToIgnore, state, BlockStateProperties.LIT, true);
		}
		if (originalId.getPath().contains("unpowered_")) {
			state = tryApplyProperty(propertiesToIgnore, state, BlockStateProperties.POWERED, false);
		} else if (originalId.getPath().contains("powered_")) {
			state = tryApplyProperty(propertiesToIgnore, state, BlockStateProperties.POWERED, true);
		}
		if (originalId.getPath().equals("skull")) {
			byte rotationData = data.getByteOr("skullRotation", (byte) 0);
			state = tryApplyProperty(propertiesToIgnore, state, SkullBlock.ROTATION, (int) rotationData);
		}

		if (blockId.getPath().equals("mushroom_stem") && !stateProperties.getStringOr("variant", "stem").equals("all_stem")) {
			state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, false);
			state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.DOWN, false);
		} else if (blockId.getPath().contains("mushroom_block")) {
			state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.NORTH, false);
			state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.SOUTH, false);
			state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.EAST, false);
			state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.WEST, false);
			state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, false);
			state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.DOWN, false);

			switch (stateProperties.getStringOr("variant", "all_outside")) {
				case "north" -> {
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.NORTH, true);
				}
				case "south" -> {
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.SOUTH, true);
				}
				case "west" -> {
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.WEST, true);
				}
				case "east" -> {
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.EAST, true);
				}
				case "center" -> {
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, true);
				}
				case "north_west" -> {
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.NORTH, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.WEST, true);
				}
				case "north_east" -> {
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.NORTH, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.EAST, true);
				}
				case "south_west" -> {
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.SOUTH, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.WEST, true);
				}
				case "south_east" -> {
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.SOUTH, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.EAST, true);
				}
				case "all_outside" -> {
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.NORTH, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.SOUTH, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.EAST, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.WEST, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.UP, true);
					state = tryApplyProperty(propertiesToIgnore, state, HugeMushroomBlock.DOWN, true);
				}
			}
		}
		if (blockId.getPath().equals("quartz_pillar")) {
			String variant = stateProperties.getStringOr("variant", "lines_y");
			state = tryApplyProperty(propertiesToIgnore, state, RotatedPillarBlock.AXIS, Direction.Axis.byName(variant.replace("lines_", "")));
		}
		if (blockId.getPath().equals("coin_stack")) {
			int size = Integer.parseInt(stateProperties.getStringOr("size", "8"));
			state = tryApplyProperty(propertiesToIgnore, state, CoinStackBlock.STACK_SIZE, CoinStackBlock.StackSize.byAmount(size));

			CoinMetal metal = switch (originalId.getPath().replace("coin_stack_", "")) {
				case "copper" -> CoinMetal.COPPER;
				case "silver" -> CoinMetal.SILVER;
				case "ancient" -> CoinMetal.ANCIENT;
				default -> CoinMetal.GOLD;
			};
			state = tryApplyProperty(propertiesToIgnore, state, CoinStackBlock.METAL, metal);
		}

		//~ if <=1.21.11 'keySet' -> 'keys'
		for (String propName : stateProperties.keySet()) {
			// TODO: check which one of these to check for item types
			if (switch (propName) {
				case "variant",
				     "contents",
				     "damage",
				     "custom",
				     "type",
				     "wet",
				     "explode",
				     "color",
				     "seamless",
				     "nodrop",
				     "check_decay",
				     "legacy_data",
				     "visible",
				     "double",
				     "size" -> true;
				default -> propertiesToIgnore.contains(propName);
			}) {
				continue;
			}

			Property<?> property = switch (propName) {
				case "snowy" -> BlockStateProperties.SNOWY;
				case "facing" -> {
					if (block.getStateDefinition().getProperties().contains(BlockStateProperties.HORIZONTAL_FACING)) {
						yield BlockStateProperties.HORIZONTAL_FACING;
					} else if (block.getStateDefinition().getProperties().contains(BlockStateProperties.FACING_HOPPER)) {
						yield BlockStateProperties.FACING_HOPPER;
					} else if (block.getStateDefinition().getProperties().contains(BlockStateProperties.ROTATION_16)) {
						yield BlockStateProperties.ROTATION_16;
					} else {
						yield BlockStateProperties.FACING;
					}
				}
				case "shape" -> {
					if (blockId.getPath().contains("stairs")) {
						yield BlockStateProperties.STAIRS_SHAPE;
					} else if (blockId.getPath().equals("rail")) {
						yield BlockStateProperties.RAIL_SHAPE;
					} else {
						yield BlockStateProperties.RAIL_SHAPE_STRAIGHT;
					}
				}
				case "half" -> {
					if (blockId.getPath().contains("door")) {
						yield BlockStateProperties.DOUBLE_BLOCK_HALF;
					} else if (blockId.getPath().contains("slab")) {
						yield BlockStateProperties.SLAB_TYPE;
					} else if (originalId.getPath().equals("double_plant")) {
						yield DoublePlantBlock.HALF;
					} else {
						yield BlockStateProperties.HALF;
					}
				}
				case "hinge" -> BlockStateProperties.DOOR_HINGE;
				case "powered" -> BlockStateProperties.POWERED;
				case "south" -> {
					if (blockId.getPath().contains("_wall")) {
						yield BlockStateProperties.SOUTH_WALL;
					} else {
						yield BlockStateProperties.SOUTH;
					}
				}
				case "north" -> {
					if (blockId.getPath().contains("_wall")) {
						yield BlockStateProperties.NORTH_WALL;
					} else {
						yield BlockStateProperties.NORTH;
					}
				}
				case "east" -> {
					if (blockId.getPath().contains("_wall")) {
						yield BlockStateProperties.EAST_WALL;
					} else {
						yield BlockStateProperties.EAST;
					}
				}
				case "west" -> {
					if (blockId.getPath().contains("_wall")) {
						yield BlockStateProperties.WEST_WALL;
					} else {
						yield BlockStateProperties.WEST;
					}
				}
				case "up" -> BlockStateProperties.UP;
				case "down" -> BlockStateProperties.DOWN;
				case "axis" -> {
					if (block.getStateDefinition().getProperties().contains(BlockStateProperties.HORIZONTAL_AXIS)) {
						yield BlockStateProperties.HORIZONTAL_AXIS;
					} else {
						yield BlockStateProperties.AXIS;
					}
				}
				case "lit" -> BlockStateProperties.LIT;
				case "open" -> BlockStateProperties.OPEN;
				case "part" -> BlockStateProperties.BED_PART;
				case "moisture" -> BlockStateProperties.MOISTURE;
				case "age" -> switch (blockId.getPath()) {
					case "nether_wart" -> NetherWartBlock.AGE;
					case "beetroots" -> BeetrootBlock.AGE;
					case "cocoa" -> CocoaBlock.AGE;
					case "chorus_flower" -> ChorusFlowerBlock.AGE;
					case "pumpkin_stem", "melon_stem" -> StemBlock.AGE;
					case "wheat", "potatoes", "carrots" -> CropBlock.AGE;
					case "sugar_cane" -> SugarCaneBlock.AGE;
					case "fire" -> FireBlock.AGE;
					case "cactus" -> CactusBlock.AGE;
					default -> BlockStateProperties.AGE_25;
				};
				case "level" -> {
					if (block.getStateDefinition().getProperties().contains(BlockStateProperties.LEVEL)) {
						yield BlockStateProperties.LEVEL;
					} else {
						yield BlockStateProperties.LEVEL_CAULDRON;
					}
				}
				case "in_wall" -> BlockStateProperties.IN_WALL;
				case "occupied" -> BlockStateProperties.OCCUPIED;
				case "has_bottle_0" -> BlockStateProperties.HAS_BOTTLE_0;
				case "has_bottle_1" -> BlockStateProperties.HAS_BOTTLE_1;
				case "has_bottle_2" -> BlockStateProperties.HAS_BOTTLE_2;
				case "power" -> BlockStateProperties.POWER;
				case "enabled" -> BlockStateProperties.ENABLED;
				case "triggered" -> BlockStateProperties.TRIGGERED;
				case "eye" -> BlockStateProperties.EYE;
				case "disarmed" -> BlockStateProperties.DISARMED;
				case "extended" -> BlockStateProperties.EXTENDED;
				case "bites" -> BlockStateProperties.BITES;
				case "attached" -> BlockStateProperties.ATTACHED;
				case "has_record" -> BlockStateProperties.HAS_RECORD;
				case "conditional" -> BlockStateProperties.CONDITIONAL;
				case "short" -> BlockStateProperties.SHORT;
				case "decayable" -> LeavesBlock.PERSISTENT;
				case "layers" -> BlockStateProperties.LAYERS;
				case "rotation" -> BlockStateProperties.ROTATION_16;
				case "stage" -> BlockStateProperties.STAGE;
				case "delay" -> BlockStateProperties.DELAY;
				case "mode" -> BlockStateProperties.MODE_COMPARATOR;
				case "locked" -> BlockStateProperties.LOCKED;
				case "transparent" -> AdvancedSpawnerBlock.TRANSPARENT;
				default ->
						throw new TemplateParsingException.TemplateRuleParsingException("Unknown block state property: " + propName + " for block " + blockId);
			};
			String propertyValue = stateProperties.getStringOr(propName, "");
			if (propName.equals("decayable")) { // decayable to persistent flips the meaning of the property.
				propertyValue = Boolean.toString(!propertyValue.equals("true"));
			}
			state = applyProperty(state, property, propertyValue);
		}

		return state;
	}

	private static <T extends Comparable<T>> BlockState applyProperty(
			BlockState state,
			Property<T> property,
			String propertyValue
	) {
		Optional<T> value = property.getValue(propertyValue);
		return value.map(v -> applyProperty(state, property, v)).orElse(state);
	}

	private static <T extends Comparable<T>> BlockState applyProperty(
			BlockState state,
			Property<T> property,
			T value
	) {
		if (state.isAir()) {
			return state;
		}
		try {
			return state.setValue(property, value);
		} catch (IllegalArgumentException illegalArgumentException) {
			IO.println("!!Cannot set property " + property.getName() + " to value {" + value + "} for state " + state);
		}

		return state;
	}

	private static <T extends Comparable<T>> BlockState tryApplyProperty(
			Set<String> propertiesToIgnore,
			BlockState state,
			Property<T> property,
			T value
	) {
		if (!propertiesToIgnore.contains(property.getName())) {
			return applyProperty(state, property, value);
		}
		return state;
	}

	private static String getFlowerString(ValueInput blockState) {
		return blockState.childOrEmpty("properties").getStringOr("type", "").replace("houstonia", "azure_bluet");
	}

	private static String getFlowerPotString(String itemName, int itemMeta) {
		if (itemName.isEmpty()) {
			return "flower_pot";
		}
		Identifier id = Identifier.parse(itemName);
		return "potted_" + switch (id.getPath()) {
			case "sapling" -> TemplateRuleItem.saplingNameFromMeta(itemMeta);
			case "red_flower" -> TemplateRuleItem.redFlowerNameFromMeta(itemMeta);
			case "yellow_flower" -> "dandelion";
			case "deadbush" -> "dead_bush";
			case "tallgrass" -> "fern";
			default -> id.getPath();
		};
	}

	private static String getColorString(ValueInput blockState) {
		return blockState.childOrEmpty("properties").getStringOr("color", "white").replace("silver", "light_gray");
	}

	public boolean hasBlockEntityData() {
		return !nbt.isEmpty();
	}

	public Identifier furniture(String name) {
		return Identifier.fromNamespaceAndPath("mcwfurnitures", name);
	}
}