package com.paintworld;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public class WeaponItem extends Item {
	private final int tier;

	public WeaponItem(Properties properties, int tier) {
		super(properties);
		this.tier = tier;
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user instanceof ServerPlayer player) {
			Shots.fire(player, tier);
			int cooldown = new int[] {0, 10, 5, 30, 100}[tier];
			player.getCooldowns().addCooldown(player.getItemInHand(hand), cooldown);
		}
		return InteractionResult.SUCCESS;
	}
}
