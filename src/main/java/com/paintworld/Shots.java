package com.paintworld;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class Shots {
	private record Shot(ItemEntity entity, ServerPlayer owner, int tier) {}

	private static final List<Shot> FLYING = new ArrayList<>();

	// tier: 1 balloon, 2 gun, 3 cannon, 4 gauntlet
	public static void fire(ServerPlayer player, int tier) {
		ServerLevel level = player.level();
		ItemStack stack = new ItemStack(tier == 1 ? PaintWorld.balloon : tier == 2 ? PaintWorld.pellet : PaintWorld.orb);
		Vec3 look = player.getLookAngle();
		Vec3 start = player.getEyePosition().add(look.scale(0.6)).subtract(0, 0.25, 0);
		Vec3 speed = look.scale(tier == 1 ? 1.0 : tier == 2 ? 2.5 : 1.8);
		ItemEntity entity = new ItemEntity(level, start.x, start.y, start.z, stack, speed.x, speed.y, speed.z);
		entity.setNeverPickUp();
		entity.setNoGravity(tier == 2 || tier == 4);
		level.addFreshEntity(entity);
		FLYING.add(new Shot(entity, player, tier));
		level.playSound(null, player.blockPosition(),
				tier >= 3 ? SoundEvents.FIREWORK_ROCKET_LAUNCH : SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1, 1);
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> FLYING.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> FLYING.removeIf(shot -> {
			ItemEntity e = shot.entity();
			if (e.isRemoved()) return true;
			ServerLevel level = (ServerLevel) e.level();
			Vec3 from = e.position();
			BlockHitResult hit = level.clip(new ClipContext(from, from.add(e.getDeltaMovement()),
					ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, e));
			boolean blocked = hit.getType() == HitResult.Type.BLOCK;
			if (!blocked && !e.onGround() && !e.horizontalCollision && !e.verticalCollision && e.tickCount < 60) return false;
			splash(shot, level, blocked ? hit.getBlockPos() : e.blockPosition());
			e.discard();
			return true;
		}));
	}

	private static void splash(Shot shot, ServerLevel level, BlockPos center) {
		double x = center.getX() + 0.5, y = center.getY() + 1, z = center.getZ() + 0.5;
		level.sendParticles(ParticleTypes.SPLASH, x, y, z, 80, 1, 0.5, 1, 0.2);
		level.sendParticles(ParticleTypes.END_ROD, x, y, z, 20 * shot.tier(), 0.5, 0.5, 0.5, 0.15);
		level.playSound(null, center, SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 1, 1);
		if (shot.tier() == 4) {
			PaintWorld.paintEverything(shot.owner());
			return;
		}
		int r = shot.tier() == 1 ? 2 : shot.tier() == 2 ? 3 : 8;
		List<BlockPos> targets = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
			if (p.distSqr(center) <= r * r + 1) targets.add(p.immutable());
		}
		PaintWorld.paintMany(shot.owner(), targets, true);
	}
}
