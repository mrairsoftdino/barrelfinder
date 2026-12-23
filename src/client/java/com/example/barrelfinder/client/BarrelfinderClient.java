package com.example.barrelfinder.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public class BarrelfinderClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(ClientCommands.literal("barrels").executes(context -> {
				List<BlockPos> found = search(false);
				context.getSource().sendFeedback(Component.literal(found.size() + " Barrel(s)"));
				for (BlockPos pos : found.subList(0, Math.min(20, found.size()))) {
					context.getSource().sendFeedback(Component.literal(
						"X " + pos.getX() + "  Y " + pos.getY() + "  Z " + pos.getZ()));
				}
				return found.size();
			}));
			dispatcher.register(ClientCommands.literal("find").executes(context -> {
				List<BlockPos> found = search(true);
				context.getSource().sendFeedback(Component.literal(found.size() + " Erz(e)"));
				for (BlockPos pos : found.subList(0, Math.min(10, found.size()))) {
					context.getSource().sendFeedback(Component.literal(
						"X " + pos.getX() + "  Y " + pos.getY() + "  Z " + pos.getZ()));
				}
				return found.size();
			}));
		});
	}

	private static List<BlockPos> search(boolean ores) {
		Minecraft client = Minecraft.getInstance();
		BlockPos me = client.player.blockPosition();
		List<BlockPos> found = new ArrayList<>();

		for (int cx = (me.getX() >> 4) - 8; cx <= (me.getX() >> 4) + 8; cx++) {
			for (int cz = (me.getZ() >> 4) - 8; cz <= (me.getZ() >> 4) + 8; cz++) {
				LevelChunk chunk = client.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
				if (chunk == null) continue;
				LevelChunkSection[] sections = chunk.getSections();
				for (int i = 0; i < sections.length; i++) {
					if (!sections[i].maybeHas(s -> wanted(s.getBlock(), ores))) continue;
					int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
					for (int x = 0; x < 16; x++)
						for (int y = 0; y < 16; y++)
							for (int z = 0; z < 16; z++) {
								if (!wanted(sections[i].getBlockState(x, y, z).getBlock(), ores)) continue;
								BlockPos p = new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z);
								if (!ores || exposed(client, p)) found.add(p);
							}
				}
			}
		}
		found.sort(Comparator.comparingDouble(pos -> pos.distSqr(me)));
		return found;
	}

	private static boolean exposed(Minecraft client, BlockPos p) {
		for (Direction d : Direction.values()) {
			if (client.level.getBlockState(p.relative(d)).isAir()) return true;
		}
		return false;
	}

	private static boolean wanted(Block block, boolean ores) {
		if (!ores) return block == Blocks.BARREL;
		return block == Blocks.DEEPSLATE_EMERALD_ORE || block == Blocks.ANCIENT_DEBRIS;
	}
}
