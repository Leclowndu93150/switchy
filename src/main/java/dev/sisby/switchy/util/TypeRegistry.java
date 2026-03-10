package dev.sisby.switchy.util;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public abstract class TypeRegistry<T extends TypeRegistry.Type> {
	private final Codec<T> codec = ResourceLocation.CODEC.comapFlatMap(id -> Optional.ofNullable(get(id))
			.map(DataResult::success)
			.orElse(DataResult.error(() -> "No type found with id " + id)), this::id);
	private final BiMap<ResourceLocation, T> map = HashBiMap.create();

	public Codec<T> codec() {
		return codec;
	}

	public boolean contains(ResourceLocation id) {
		return map.containsKey(id);
	}

	public boolean contains(T id) {
		return map.containsValue(id);
	}

	public T get(ResourceLocation id) {
		return map.get(id);
	}

	public ResourceLocation id(T type) {
		return map.inverse().get(type);
	}

	public Set<ResourceLocation> keys() {
		return Set.copyOf(map.keySet());
	}

	public Set<T> values() {
		return Set.copyOf(map.values());
	}

	public <B extends T> B register(ResourceLocation id, Function<ResourceLocation,B> typeSupplier) {
		B type = typeSupplier.apply(id);
		if (contains(id) || contains(type)) {
			throw new IllegalArgumentException("Type double-registration with ID: %s".formatted(id));
		}
		map.put(id, type);
		return type;
	}

	public interface Type {
		ResourceLocation id();
	}
}
