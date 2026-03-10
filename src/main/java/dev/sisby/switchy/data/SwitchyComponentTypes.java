package dev.sisby.switchy.data;

import com.google.common.primitives.Bytes;
import com.google.common.primitives.Ints;
import com.google.common.primitives.Longs;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.sisby.switchy.Switchy;
import dev.sisby.switchy.compat.StyledNicknamesCompat;
import dev.sisby.switchy.util.DispatchMapCodec;
import dev.sisby.switchy.util.FormatUtils;
import dev.sisby.switchy.util.SwitchyCodecs;
import dev.sisby.switchy.util.TypeRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.NonNullList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

@SuppressWarnings("unused")
public class SwitchyComponentTypes extends TypeRegistry<SwitchyComponentType<?>> {
	private static SwitchyComponentTypes INSTANCE = null;
	private static final SwitchyComponentTypes STATIC = new SwitchyComponentTypes();
	public final Codec<Set<SwitchyComponentType<?>>> SET_CODEC = Codec.list(codec()).xmap(LinkedHashSet::new, ArrayList::new);
	public final Codec<Map<SwitchyComponentType<?>, Object>> TYPE_TO_VALUE_MAP_CODEC = DispatchMapCodec.of(codec(), t -> (Codec<Object>) t.codec());

	public static final Map<ResourceLocation, Codec<?>> CODECS = new HashMap<>(Map.ofEntries(
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "nbt"), SwitchyCodecs.NBT),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "byte"), Codec.BYTE),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "short"), Codec.SHORT),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "int"), Codec.INT),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "long"), Codec.LONG),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "float"), Codec.FLOAT),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "double"), Codec.DOUBLE),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "bytes"), Codec.BYTE_BUFFER.xmap(ByteBuffer::array, ByteBuffer::wrap).xmap(Bytes::asList, Bytes::toArray)),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "ints"), Codec.INT_STREAM.xmap(IntStream::toArray, IntStream::of).xmap(Ints::asList, Ints::toArray)),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "longs"), Codec.LONG_STREAM.xmap(LongStream::toArray, LongStream::of).xmap(Longs::asList, Longs::toArray)),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "boolean"), Codec.BOOL),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "string"), Codec.STRING),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "text"), ComponentSerialization.CODEC),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "vec3d"), Vec3.CODEC),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "identifier"), ResourceLocation.CODEC),
		Map.entry(ResourceLocation.fromNamespaceAndPath("minecraft", "inventory"), SwitchyCodecs.INVENTORY_CODEC)
	));
	public static final Map<ResourceLocation, SwitchyComponentType.TextProvider<?>> TEXT_PROVIDERS = new HashMap<>(Map.of(
		ResourceLocation.fromNamespaceAndPath("minecraft", "trunc"), new SwitchyComponentType.SimpleTextProvider<>(FormatUtils::truncate),
		ResourceLocation.fromNamespaceAndPath("minecraft", "nbt"), new SwitchyComponentType.SimpleTextProvider<net.minecraft.nbt.Tag>(e -> FormatUtils.nbtPathResultText(List.of(e), true)),
		ResourceLocation.fromNamespaceAndPath("minecraft", "text"), new SwitchyComponentType.SimpleTextProvider<Component>(t -> t),
		ResourceLocation.fromNamespaceAndPath("minecraft", "percent"), new SwitchyComponentType.SimpleTextProvider<Number>(n -> Component.nullToEmpty("%.0f%%".formatted(n.floatValue() * 100.0))),
		ResourceLocation.fromNamespaceAndPath("minecraft", "rounded"), new SwitchyComponentType.SimpleTextProvider<Number>(n -> Component.nullToEmpty("%.0f".formatted(n.floatValue()))),
		ResourceLocation.fromNamespaceAndPath("minecraft", "halves"), new SwitchyComponentType.SimpleTextProvider<>(FormatUtils::statText),
		ResourceLocation.fromNamespaceAndPath("minecraft", "vec3d"), new SwitchyComponentType.SimpleTextProvider<Vec3>(c -> ComponentUtils.formatList(List.of(
			Component.empty().append(Component.literal("X:").withStyle(ChatFormatting.GRAY)).append(Component.literal(String.valueOf(BlockPos.containing(c).getX()))),
			Component.empty().append(Component.literal("Y:").withStyle(ChatFormatting.GRAY)).append(Component.literal(String.valueOf(BlockPos.containing(c).getY()))),
			Component.empty().append(Component.literal("Z:").withStyle(ChatFormatting.GRAY)).append(Component.literal(String.valueOf(BlockPos.containing(c).getZ())))
		), Component.literal(", ").withStyle(ChatFormatting.GRAY))),
		ResourceLocation.fromNamespaceAndPath("minecraft", "identifier"), new SwitchyComponentType.SimpleTextProvider<ResourceLocation>(i -> Component.nullToEmpty(FormatUtils.prettify(i.getPath()))),
		ResourceLocation.fromNamespaceAndPath("minecraft", "inventory"), new SwitchyComponentType.SimpleTextProvider<>(FormatUtils::inventoryText),
		ResourceLocation.fromNamespaceAndPath("minecraft", "skin"), new SwitchyComponentType.SimpleServerTextProvider<>(FormatUtils::skin)
	));

	public static final Map<ResourceLocation, SwitchyComponentType.ArgumentEditor<?>> ARGUMENT_EDITORS = new HashMap<>(Map.of(
		ResourceLocation.fromNamespaceAndPath("minecraft", "text"), new SwitchyComponentType.SimpleArgumentEditor<Component>(e -> Commands.argument("name", StringArgumentType.greedyString()).executes(c -> e.execute(c, Component.nullToEmpty(c.getArgument("name", String.class)))))
	));
	public static final Map<ResourceLocation, SwitchyComponentType.EmptyChecker<?>> EMPTY_CHECKERS = new HashMap<>(Map.of(
		ResourceLocation.fromNamespaceAndPath("minecraft", "inventory"), new SwitchyComponentType.SimpleEmptyChecker<NonNullList<ItemStack>>(dl -> dl.stream().allMatch(ItemStack::isEmpty))
	));
	public static final Map<ResourceLocation, SwitchyComponentType.Initializer<?>> INITIALIZERS = new HashMap<>(Map.of(
		ResourceLocation.fromNamespaceAndPath("minecraft", "spawn_pos"), (nbt, player, id) -> player.level().getServer().overworld().getLevelData().getRespawnData().globalPos().pos().getCenter()
	));

	public static final ResourceLocation NAME_ID = Switchy.id("name");
	public static final ResourceLocation TAG_ID = Switchy.id("tag");
	public static final ResourceLocation DIMENSION = ResourceLocation.fromNamespaceAndPath("minecraft", "location/dimension");
	public static final ResourceLocation POS = ResourceLocation.fromNamespaceAndPath("minecraft", "location/pos");
	public static final ResourceLocation YAW = ResourceLocation.fromNamespaceAndPath("minecraft", "location/yaw");
	public static final ResourceLocation PITCH = ResourceLocation.fromNamespaceAndPath("minecraft", "location/pitch");
	public static final ResourceLocation SPAWN_X = ResourceLocation.fromNamespaceAndPath("minecraft", "spawn/x");
	public static final ResourceLocation SPAWN_Y = ResourceLocation.fromNamespaceAndPath("minecraft", "spawn/y");
	public static final ResourceLocation SPAWN_Z = ResourceLocation.fromNamespaceAndPath("minecraft", "spawn/z");
	public static final ResourceLocation SPAWN_FORCED = ResourceLocation.fromNamespaceAndPath("minecraft", "spawn/forced");
	public static final ResourceLocation SPAWN_ANGLE = ResourceLocation.fromNamespaceAndPath("minecraft", "spawn/angle");
	public static final ResourceLocation SPAWN_DIMENSION = ResourceLocation.fromNamespaceAndPath("minecraft", "spawn/dimension");
	public static final ResourceLocation EFFECTS = ResourceLocation.fromNamespaceAndPath("minecraft", "effects");
	public static final ResourceLocation HEALTH = ResourceLocation.fromNamespaceAndPath("minecraft", "health");
	public static final ResourceLocation FOOD = ResourceLocation.fromNamespaceAndPath("minecraft", "hunger/food");
	public static final ResourceLocation SATURATION = ResourceLocation.fromNamespaceAndPath("minecraft", "hunger/saturation");
	public static final ResourceLocation EXHAUSTION = ResourceLocation.fromNamespaceAndPath("minecraft", "hunger/exhaustion");
	public static final ResourceLocation XP = ResourceLocation.fromNamespaceAndPath("minecraft", "xp/progress");
	public static final ResourceLocation LEVEL = ResourceLocation.fromNamespaceAndPath("minecraft", "xp/level");
	public static final ResourceLocation INVENTORY = ResourceLocation.fromNamespaceAndPath("minecraft", "inventory/inventory");
	public static final ResourceLocation EQUIPMENT = ResourceLocation.fromNamespaceAndPath("minecraft", "inventory/equipment");
	public static final ResourceLocation ENDER_CHEST = ResourceLocation.fromNamespaceAndPath("minecraft", "inventory/ender_chest");
	public static final ResourceLocation ORIGINS_ORIGIN = ResourceLocation.fromNamespaceAndPath("origins", "origin");
	public static final ResourceLocation ORIGINS_POWERS = ResourceLocation.fromNamespaceAndPath("origins", "powers");
	public static final ResourceLocation TAILOR_SKIN = ResourceLocation.fromNamespaceAndPath("fabrictailor", "skin");
	public static final ResourceLocation TRINKETS_SLOTS = ResourceLocation.fromNamespaceAndPath("trinkets", "slots");

	public static final SwitchyComponentType<String> NAME = registerStatic(NAME_ID, Codec.STRING, builder -> {
		builder = builder
			.importable(true)
			.textProvider((server, s) -> Component.literal(s.replaceAll("<?((?:\\\\>|.)*?)>", "")).withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(Component.nullToEmpty(s)))))
			.argumentEditor(e -> Commands.argument("name", StringArgumentType.greedyString()).executes(c -> e.execute(c, c.getArgument("name", String.class))));
		return Switchy.STYLED_NICKNAMES ? StyledNicknamesCompat.nameComponent(builder) : builder;
	});

	public record Tag(String prefix, String suffix) {
		public static final Codec<Tag> CODEC = RecordCodecBuilder.create(
			instance -> instance.group(
				Codec.STRING.fieldOf("prefix").forGetter(Tag::prefix),
				Codec.STRING.fieldOf("suffix").forGetter(Tag::suffix)
			).apply(instance, Tag::new)
		);
	}

	public static final SwitchyComponentType<List<Tag>> TAG = registerStatic(TAG_ID, Codec.list(Tag.CODEC), builder -> builder
			.textProvider((server, s) -> FormatUtils.tag(s, "text"))
			.argumentEditor(e -> Commands.argument("prefix_text_suffix", StringArgumentType.greedyString()).executes(c -> {
				String[] rawInput = c.getArgument("prefix_text_suffix", String.class).trim().split("text");
				return e.execute(c, List.of(new Tag(rawInput[0], rawInput.length > 1 ? rawInput[1] : "")));
			}))
	);

	public static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public static Map<ResourceLocation, List<SwitchyComponentType<?>>> grouped(Set<SwitchyComponentType<?>> keyset) {
		Comparator<ResourceLocation> prioritizedIdComparator = Comparator.comparing((Function<ResourceLocation, Boolean>) id -> !id.getNamespace().equals("switchy"))
			.thenComparing(id -> !id.getNamespace().equals("minecraft"))
			.thenComparing(id -> id);
		Map<ResourceLocation, List<SwitchyComponentType<?>>> grouped = new TreeMap<>(prioritizedIdComparator);
		Comparator<SwitchyComponentType<?>> comparator = Comparator.comparing((Function<SwitchyComponentType<?>, Integer>) SwitchyComponentType::previewPriority, Comparator.reverseOrder())
			.thenComparing(t -> Objects.requireNonNullElse(t.group(), t.id()), prioritizedIdComparator);
		for (SwitchyComponentType<?> t : keyset.stream().sorted(comparator).toList()) {
			ResourceLocation group = t.group();
			grouped.computeIfAbsent(group != null ? group : t.id(), k -> new ArrayList<>()).add(t);
		}
		return grouped;
	}

	public static <T> SwitchyComponentType<T> registerStatic(ResourceLocation id, Codec<T> codec, UnaryOperator<SwitchyComponentType.Builder<T>> operations) {
		return STATIC.register(id, i -> operations.apply(SwitchyComponentType.builder(i, codec)).build());
	}

	public static void setInstance(SwitchyComponentTypes types) {
		INSTANCE = types;
	}

	public <T> SwitchyComponentType<T> register(ResourceLocation id, Codec<T> codec, UnaryOperator<SwitchyComponentType.Builder<T>> operations) {
		return register(id, i -> operations.apply(SwitchyComponentType.builder(i, codec)).build());
	}

	@Nullable
	public static SwitchyComponentTypes instance() {
		return INSTANCE;
	}

	public static SwitchyComponentTypes getStatic() {
		return STATIC;
	}
}
