package io.github.steaf23.ancientwarfare.client.datagen.structure;

import com.google.common.hash.Hashing;
import com.mojang.serialization.Codec;
import io.github.steaf23.ancientwarfare.core.AncientWarfare;
import io.github.steaf23.ancientwarfare.structure.template.StructureEntry;
import io.github.steaf23.ancientwarfare.structure.template.legacy.ParsedStructure;
import io.github.steaf23.ancientwarfare.structure.template.legacy.TemplateRuleBlock;
import net.minecraft.SharedConstants;
import net.minecraft.client.resources.palette.PaletteMappingCache;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.data.CachedOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueOutput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LegacyConverter {

	private final CachedOutput output;
	private static final Logger LOGGER = LoggerFactory.getLogger("AncientWarfare");

	public LegacyConverter(CachedOutput output) {
		this.output = output;
	}

	public StructureEntry convertToTemplate(HolderLookup.Provider registries, HolderGetter<Block> blockLookup, ParsedStructure structure, Path filePath) {
		TagValueOutput writer = TagValueOutput.createWithoutContext(new ProblemReporter.ScopedCollector(LOGGER));

		Map<Integer, CompoundTag> blockEntityRuleData = new HashMap<>();
		Map<Integer, Integer> ruleToPaletteMap = new HashMap<>();

		var sizeList = writer.list("size", Codec.INT);
		sizeList.add(structure.size.getX());
		sizeList.add(structure.size.getY());
		sizeList.add(structure.size.getZ());

		List<BlockState> allStates = new ArrayList<>();
		for (int ruleNr : structure.getBlockRules().keySet()) {
			TemplateRuleBlock rule = structure.getBlockRules().get(ruleNr);
			if (rule.hasBlockEntityData()) {
				TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
				rule.writeBlockEntityData(registries, output);
				blockEntityRuleData.put(ruleNr, output.buildResult());
			}
			BlockState state = rule.getState();
			int paletteIdx = 0;
			for (var other : allStates) {
				if (state.equals(other)) {
					ruleToPaletteMap.put(ruleNr, paletteIdx);
					break;
				}

				paletteIdx += 1;
			}
			if (paletteIdx == allStates.size()) {
				allStates.add(state);
				ruleToPaletteMap.put(ruleNr, allStates.size() - 1);
			}
		}

		var list = writer.list("palette", BlockState.FULL_CODEC);
		for (var state : allStates) {
			list.add(state);
		}

		ValueOutput.ValueOutputList blocks = writer.childrenList("blocks");
		for (int y = 0; y < structure.size.getY(); y++) {
			for (int z = 0; z < structure.size.getZ(); z++) {
				for (int x = 0; x < structure.size.getX(); x++) {
					var blockNr = structure.getTemplateData()[ParsedStructure.getIndex(new Vec3i(x, y, z), structure.size)];
					if (blockNr == 0) {
						continue;
					}
					ValueOutput blockEntry = blocks.addChild();
					if (!ruleToPaletteMap.containsKey((int)blockNr)) {
						IO.println("Rule for block nr " + blockNr + " was not added to the palette map!");
						continue;
					}
					blockEntry.putInt("state", ruleToPaletteMap.get((int)blockNr));
					var posList = blockEntry.list("pos", Codec.INT);
					posList.add(x);
					posList.add(y);
					posList.add(z);

					TemplateRuleBlock rule = structure.getBlockRules().get((int)blockNr);
					if (rule == null) {
						continue;
					}

					if (blockEntityRuleData.containsKey((int)blockNr)) {
						blockEntry.store("nbt", CompoundTag.CODEC, blockEntityRuleData.get((int)blockNr));
					}
				}
			}
		}

		writer.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());

		try {
			File folder = filePath.getParent().toFile();
			if (!folder.exists()) {
				folder.mkdirs();
			}
			Path outputPath = folder.toPath().resolve(filePath.getFileName() + ".nbt");
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			byte[] data = bytes.toByteArray();
			NbtIo.writeCompressed(writer.buildResult(), bytes);
			output.writeIfNeeded(outputPath, bytes.toByteArray(), Hashing.sha256().hashBytes(data));
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
		StructureEntry.Header structureHeader = new StructureEntry.Header(structure.name, structure.getVersion(), structure.modDependencies, structure.size, structure.offset);
		StructureTemplate template = new StructureTemplate();
		template.load(blockLookup, writer.buildResult());
		return new StructureEntry(structureHeader, new StructureEntry.Validation(), template);
	}
}
