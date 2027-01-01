package com.example.barrelfinder.client;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public class BarrelfinderClient implements ClientModInitializer {
	// {chunkX, chunkZ, salt}
	private final List<long[]> found = new ArrayList<>();
	private List<BlockPos> marks = new ArrayList<>();
	private int ticks = 0;

	@Override
	public void onInitializeClient() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(ClientCommands.literal("hilfe").executes(c -> {
				say("/barrels - Barrels suchen");
				say("/find - freiliegende Emerald Ores und Ancient Debris");
				say("/netherportal - Koordinaten umrechnen");
				say("/pyramide - auf den blauen Block in der Mitte stellen (wird markiert)");
				say("/dschungel - in die Mitte vom Tempel stellen");
				say("/hexe - in die Hexenhuette stellen");
				say("/iglu - in das Iglu stellen");
				say("/crackseed - Seed suchen (ab 8 Strukturen), /reset - Liste leeren");
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("barrels").executes(c -> {
				show(search(8, s -> is(s, "barrel")));
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("find").executes(c -> {
				List<BlockPos> ores = search(8, s -> is(s, "deepslate_emerald_ore") || is(s, "ancient_debris"));
				ores.removeIf(p -> !exposed(p));
				show(ores);
				return 1;
			}));
			dispatcher.register(ClientCommands.literal("netherportal").executes(c -> {
				BlockPos p = Minecraft.getInstance().player.blockPosition();
				say("Du bist in der Oberwelt -> Nether: X " + (p.getX() >> 3) + "  Z " + (p.getZ() >> 3));
				say("Du bist im Nether -> Oberwelt: X " + (p.getX() * 8) + "  Z " + (p.getZ() * 8));
				return 1;
			}));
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
				startCrack();
				return 1;
			}));
		});

		// markiert den blauen Block in Wuestenpyramiden mit Partikeln
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null || client.level == null) {
				marks.clear();
				return;
			}
			ticks++;
			if (ticks % 40 == 0) {
				List<BlockPos> now = findMarks();
				if (marks.isEmpty() && !now.isEmpty()) {
					say(describe(now.get(0)));
				}
				marks = now;
			}
			if (ticks % 5 == 0) {
				for (BlockPos p : marks.subList(0, Math.min(5, marks.size()))) {
					for (int i = 0; i < 6; i++) {
						client.level.addParticle(ParticleTypes.END_ROD,
							p.getX() + 0.5, p.getY() + 1.2 + i * 0.5, p.getZ() + 0.5, 0, 0, 0);
					}
				}
			}
		});
	}

	private static List<BlockPos> findMarks() {
		List<BlockPos> hits = search(3, s -> is(s, "blue_terracotta") || is(s, "cauldron")
			|| is(s, "dispenser") || is(s, "furnace") || is(s, "campfire"));
		hits.removeIf(p -> describe(p) == null);
		return hits;
	}

	private static String describe(BlockPos p) {
		BlockState s = Minecraft.getInstance().level.getBlockState(p);
		if (is(s, "blue_terracotta")) return "Pyramide erkannt: auf die Markierung stellen, /pyramide";
		if (is(s, "cauldron") && near(p, "crafting_table")) return "Hexenhuette erkannt: zur Markierung stellen, /hexe";
		if (is(s, "dispenser") && near(p, "mossy_cobblestone")) return "Dschungeltempel erkannt: zur Markierung stellen, /dschungel";
		if (is(s, "furnace") && near(p, "red_bed") && near(p, "snow_block")) return "Iglu erkannt: zur Markierung stellen, /iglu";
		if (is(s, "campfire") && near(p, "white_wool_stairs")) return "Abandoned Camp erkannt (zaehlt nicht fuer den Seed)";
		return null;
	}

	private static boolean near(BlockPos p, String name) {
		for (BlockPos q : BlockPos.betweenClosed(p.offset(-4, -3, -4), p.offset(4, 3, 4))) {
			if (is(Minecraft.getInstance().level.getBlockState(q), name)) return true;
		}
		return false;
	}

	private static boolean is(BlockState state, String name) {
		return state.getBlock().getDescriptionId().equals("block.minecraft." + name);
	}

	private static List<BlockPos> search(int radius, Predicate<BlockState> wanted) {
		Minecraft client = Minecraft.getInstance();
		BlockPos me = client.player.blockPosition();
		List<BlockPos> result = new ArrayList<>();
		for (int cx = (me.getX() >> 4) - radius; cx <= (me.getX() >> 4) + radius; cx++) {
			for (int cz = (me.getZ() >> 4) - radius; cz <= (me.getZ() >> 4) + radius; cz++) {
				LevelChunk chunk = client.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
				if (chunk == null) continue;
				LevelChunkSection[] sections = chunk.getSections();
				for (int i = 0; i < sections.length; i++) {
					if (!sections[i].maybeHas(wanted)) continue;
					int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
					for (int x = 0; x < 16; x++)
						for (int y = 0; y < 16; y++)
							for (int z = 0; z < 16; z++)
								if (wanted.test(sections[i].getBlockState(x, y, z)))
									result.add(new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z));
				}
			}
		}
		result.sort(Comparator.comparingDouble(pos -> pos.distSqr(me)));
		return result;
	}

	private static boolean exposed(BlockPos p) {
		for (Direction d : Direction.values()) {
			if (Minecraft.getInstance().level.getBlockState(p.relative(d)).isAir()) return true;
		}
		return false;
	}

	private static void show(List<BlockPos> list) {
		say(list.size() + " Treffer");
		for (BlockPos p : list.subList(0, Math.min(15, list.size()))) {
			say("X " + p.getX() + "  Y " + p.getY() + "  Z " + p.getZ());
		}
	}

	private int add(long salt) {
		BlockPos p = Minecraft.getInstance().player.blockPosition();
		long x = p.getX() >> 4, z = p.getZ() >> 4;
		for (long[] s : found) {
			if (s[0] == x && s[1] == z) {
				say("Diese Struktur ist schon gespeichert");
				return 0;
			}
		}
		found.add(new long[] {x, z, salt});
		say("Gespeichert: Chunk " + x + " / " + z + " (" + found.size() + " von 8)");
		return 1;
	}

	private void startCrack() {
		if (found.size() < 8) {
			say("Du brauchst mindestens 8 Strukturen, du hast " + found.size());
			return;
		}
		try {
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
			Field field = BiomeManager.class.getDeclaredField("biomeZoomSeed");
			field.setAccessible(true);
			long hash = field.getLong(manager);
			List<long[]> copy = new ArrayList<>(found);
			say("Suche laeuft...");
			new Thread(() -> crack(copy, hash)).start();
		} catch (ReflectiveOperationException e) {
			say("Fehler: " + e);
		}
	}

	private static void crack(List<long[]> list, long hash) {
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

	private static List<Long> structureSeeds(List<long[]> list) {
		List<Long> result = new ArrayList<>();
		for (long low = 0; low < (1L << 20); low++) {
			if (!matches(low, list, 8)) continue;
			long bits = low;
			IntStream.range(0, 1 << 28).parallel()
				.mapToLong(high -> ((long) high << 20) | bits)
				.filter(seed -> matches(seed, list, 24))
				.forEachOrdered(result::add);
		}
		return result;
	}

	private static boolean matches(long seed, List<long[]> list, int mod) {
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
}
