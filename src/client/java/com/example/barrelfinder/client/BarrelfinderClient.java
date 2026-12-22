package com.example.barrelfinder.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public class BarrelfinderClient implements ClientModInitializer {
	// Suchradius in Chunks (begrenzt durch deine Sichtweite)
	private static final int RADIUS = 8;

	@Override
	public void onInitializeClient() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
			dispatcher.register(ClientCommands.literal("barrels").executes(context -> {
				Minecraft client = Minecraft.getInstance();
				BlockPos me = client.player.blockPosition();
				List<BlockPos> found = new ArrayList<>();

				for (int x = (me.getX() >> 4) - RADIUS; x <= (me.getX() >> 4) + RADIUS; x++) {
					for (int z = (me.getZ() >> 4) - RADIUS; z <= (me.getZ() >> 4) + RADIUS; z++) {
						LevelChunk chunk = client.level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
						if (chunk == null) continue;
						for (BlockEntity entity : chunk.getBlockEntities().values()) {
							if (entity instanceof BarrelBlockEntity) found.add(entity.getBlockPos());
						}
					}
				}

				found.sort(Comparator.comparingDouble(pos -> pos.distSqr(me)));
				context.getSource().sendFeedback(Component.literal(found.size() + " Barrel(s) gefunden"));
				for (BlockPos pos : found.subList(0, Math.min(20, found.size()))) {
					context.getSource().sendFeedback(Component.literal(
						"X " + pos.getX() + "  Y " + pos.getY() + "  Z " + pos.getZ()
						+ "  (" + (int) Math.sqrt(pos.distSqr(me)) + " Blöcke)"));
				}
				return found.size();
			})));
	}
}
