package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rift.module.Modules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** TimeChanger and WeatherChanger. The single-player server is a Level too, and must keep the real time. */
@Mixin(Level.class)
abstract class LevelMixin {
	@Shadow protected float rainLevel;
	@Shadow protected float thunderLevel;
	@Shadow public abstract boolean canHaveWeather();

	@Unique private boolean rift$changesWeather() { return (Object) this instanceof ClientLevel && Modules.WEATHER.isActive() && canHaveWeather(); }

	/** WeatherChanger. The amount of rain is what gets drawn. */
	@ModifyReturnValue(method = "getRainLevel", at = @At("RETURN"))
	private float rift$rain(float real) { return rift$changesWeather() ? Modules.WEATHER.rain() : real; }

	@ModifyReturnValue(method = "getThunderLevel", at = @At("RETURN"))
	private float rift$thunder(float real) { return rift$changesWeather() ? Modules.WEATHER.thunder() : real; }

	/** The game asks these for its rules, such as whether a trident's Riptide works, so they must keep telling the truth. */
	@ModifyReturnValue(method = "isRaining", at = @At("RETURN"))
	private boolean rift$reallyRaining(boolean shown) { return rift$changesWeather() ? rainLevel > 0.2f : shown; }

	@ModifyReturnValue(method = "isThundering", at = @At("RETURN"))
	private boolean rift$reallyThundering(boolean shown) { return rift$changesWeather() ? thunderLevel * rainLevel > 0.9f : shown; }

	@ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
	private long rift$time(long time) {
		return (Object) this instanceof ClientLevel && Modules.TIME.isActive() ? Modules.TIME.time() : time;
	}
}
