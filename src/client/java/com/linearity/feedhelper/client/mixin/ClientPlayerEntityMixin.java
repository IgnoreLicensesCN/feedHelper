package com.linearity.feedhelper.client.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import static com.linearity.feedhelper.config.FeatureToggle.AVOID_KNOCKBACK;
import static com.linearity.feedhelper.config.FeatureToggle.AVOID_KNOCKBACK_ELYTRA;

@Mixin(LocalPlayer.class)
public abstract class ClientPlayerEntityMixin extends LivingEntity {

    private ClientPlayerEntityMixin(EntityType<? extends LivingEntity> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public void knockback(double power, double xd, double zd, final DamageSource source, final float damage, final boolean comesFromEffect) {
        var thiz = ((Player)(Object)this);
        if (thiz == Minecraft.getInstance().player){
            if (AVOID_KNOCKBACK.getBooleanValue() || (thiz.isFallFlying() && AVOID_KNOCKBACK_ELYTRA.getBooleanValue())){
                return;
            }
        }
        super.knockback(power, xd, zd, source, damage, comesFromEffect);
    }
}

