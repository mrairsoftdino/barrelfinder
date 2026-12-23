package com.example.barrelfinder.client;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.biome.BiomeManager;

public class BarrelfinderClient implements ClientModInitializer {
	// {chunkX, chunkZ, salt}
	private final List<long[]> found = new ArrayList<>();

	@Override
	public void onInitializeClient() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(ClientCommands.literal("pyramide").executes(c -> add(14357617L)));
			dispatcher.register(ClientCommands.literal("dschungel").executes(c -> add(14357619L)));
			dispatcher.register(ClientCommands.literal("hexe").executes(c -> add(14357620L)));
			dispatcher.register(ClientCommands.literal("iglu").executes(c -> add(14357618L)));
			dispatcher.register(ClientCommands.literal("reset").executes(c -> {
				found.clear();
				say("Liste geleert");
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("crackseed").executes(c -> {
				if (found.size() < 8) {
					say("Du brauchst mindestens 8 Strukturen, du hast " + found.size());
					return 0;
				}
				try {
					Field field = BiomeManager.class.getDeclaredField("biomeZoomSeed");
					field.setAccessible(true);
					Object level = Minecraft.getInstance().level;
Object manager = null;
for (Class<?> k = level.getClass(); k != null; k = k.getSuperclass()) {
	for (Field f : k.getDeclaredFields()) {
		if (f.getType() == BiomeManager.class) {
			f.setAccessible(true);
			manager = f.get(level);
		}
	}
}
long hash = field.getLong(manager);
					List<long[]> copy = new ArrayList<>(found);
					say("Suche laeuft...");
					new Thread(() -> crack(copy, hash)).start();
				} catch (ReflectiveOperationException e) {
					say("Fehler: " + e);
				}
				return 1;
			}));
		});
	}

	private int add(long salt) {
		BlockPos p = Minecraft.getInstance().player.blockPosition();
		found.add(new long[] {p.getX() >> 4, p.getZ() >> 4, salt});
		say("Gespeichert: Chunk " + (p.getX() >> 4) + " / " + (p.getZ() >> 4) + " (" + found.size() + " gesamt)");
		return 1;
	}

	private void crack(List<long[]> list, long hash) {
		List<Long> structureSeeds = structureSeeds(list);
		say(structureSeeds.size() + " Struktur-Seed(s) gefunden");
		structureSeeds.parallelStream().forEach(lower -> {
			for (long upper = 0; upper < 65536; upper++) {
				long seed = (upper << 48) | lower;
				if (BiomeManager.obfuscateSeed(seed) == hash) say("SEED: " + seed);
			}
		});
		say("Suche fertig");
	}

	private static void say(String text) {
		Minecraft client = Minecraft.getInstance();
		client.execute(() -> client.player.sendSystemMessage(Component.literal(text)));
	}

	//CORE
	static List<Long> structureSeeds(List<long[]> list) {
		List<Long> result = new ArrayList<>();
		// Schritt 1: die unteren 20 Bit
		for (long low = 0; low < (1L << 20); low++) {
			if (!matches(low, list, 8)) continue;
			long bits = low;
			// Schritt 2: die restlichen 28 Bit
			IntStream.range(0, 1 << 28).parallel()
				.mapToLong(high -> ((long) high << 20) | bits)
				.filter(seed -> matches(seed, list, 24))
				.forEachOrdered(result::add);
		}
		return result;
	}

	static boolean matches(long seed, List<long[]> list, int mod) {
		for (long[] s : list) {
			long chunkX = s[0], chunkZ = s[1];
			long regionX = Math.floorDiv(chunkX, 32L), regionZ = Math.floorDiv(chunkZ, 32L);
			long state = (regionX * 341873128712L + regionZ * 132897987541L + seed + s[2]) ^ 0x5DEECE66DL;
			state = (state * 0x5DEECE66DL + 0xBL) & ((1L << 48) - 1);
			if ((state >>> 17) % 24 % mod != (chunkX - regionX * 32) % mod) return false;
			state = (state * 0x5DEECE66DL + 0xBL) & ((1L << 48) - 1);
			if ((state >>> 17) % 24 % mod != (chunkZ - regionZ * 32) % mod) return false;
		}
		return true;
	}
	//END
}
