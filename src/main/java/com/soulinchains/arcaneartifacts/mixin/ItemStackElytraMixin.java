package com.soulinchains.arcaneartifacts.mixin;

import com.soulinchains.arcaneartifacts.geo.HoardVisuals;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IItemStackExtension;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Stone Wings glide like an elytra: whatever is (or is not) worn on the chest, a creature under Stone Wings may start and
 * keep a glide. Every elytra check of the game - starting the glide on the client and on the server, keeping it each tick -
 * goes through these two methods of the chest item's stack.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackElytraMixin implements IItemStackExtension {
    @Override
    public boolean canElytraFly(LivingEntity entity) {
        ItemStack self = (ItemStack) (Object) this;
        return HoardVisuals.wings(entity) || self.getItem().canElytraFly(self, entity);
    }

    @Override
    public boolean elytraFlightTick(LivingEntity entity, int flightTicks) {
        ItemStack self = (ItemStack) (Object) this;
        // the stone holds you up: a worn elytra is not worn down meanwhile
        return HoardVisuals.wings(entity) || self.getItem().elytraFlightTick(self, entity, flightTicks);
    }
}
