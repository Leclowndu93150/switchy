package dev.sisby.switchy.mixin;

import dev.sisby.switchy.duck.SwitchyPlayer;
import dev.sisby.switchy.exception.NbtException;
import net.minecraft.world.entity.Entity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class MixinEntity {
	@Inject(method = "saveWithoutId", at = @At("HEAD"), cancellable = true)
	public void applyHotSwapData(ValueOutput output, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if (self instanceof SwitchyPlayer sp && self instanceof ServerPlayer spe && output instanceof TagValueOutput tvo) {
			CompoundTag hotSwap = sp.switchy$hotSwapData();
			if (hotSwap != null) {
				CompoundTag nbt = ((MixinTagValueOutput) (Object) tvo).switchy$getOutput();
				if (self.level().getServer().isSingleplayerOwner(spe.nameAndId())) {
					CompoundTag levelDat = self.level().getServer().getWorldData().getLoadedPlayerTag();
					if (levelDat != null) {
						levelDat.keySet().clear();
						levelDat.merge(hotSwap);
						sp.switchy$getPlayerData().writeNbt(spe.registryAccess(), levelDat);
					}
				}
				nbt.merge(hotSwap);
				sp.switchy$getPlayerData().writeNbt(spe.registryAccess(), nbt);
				ci.cancel();
			}
		}
	}

	@Inject(method = "load", at = @At("TAIL"))
	public void cacheDisplayData(ValueInput input, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if (self instanceof SwitchyPlayer sp && self instanceof ServerPlayer spe) {
			if (sp.switchy$getPlayerData() != null) {
				for (String profile : sp.switchy$getPlayerData().keySet()) {
					try {
						sp.switchy$getPlayerData().getProfile(profile, spe).asTexts(spe);
					} catch (NbtException e) {
						// pass
					}
				}
			}
		}
	}
}
