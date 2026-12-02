package com.linearity.feedhelper.client.utils.projectiletrace.impl;

import com.linearity.feedhelper.client.utils.projectiletrace.IProjectileSimulator;
import com.linearity.feedhelper.client.utils.projectiletrace.ProjectileSimulateContext;
import com.linearity.feedhelper.client.utils.projectiletrace.ProjectileState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import org.jetbrains.annotations.NotNull;

public class WitherSkullSimulator implements IProjectileSimulator<@NotNull WitherSkull> {
    public static final WitherSkullSimulator INSTANCE = new WitherSkullSimulator();
    public static class WitherSkullChargedInfo {
        public static final WitherSkullChargedInfo CHARGED_INFO = new WitherSkullChargedInfo(true);
        public static final WitherSkullChargedInfo NOT_CHARGED_INFO = new WitherSkullChargedInfo(false);
        public final boolean charged;

        public WitherSkullChargedInfo(boolean charged) {
            this.charged = charged;
        }
    }
    @Override
    public ProjectileState simulateNextTick(ProjectileSimulateContext<?> context, ProjectileState current) {
        var currentPos = current.pos();
        var velocity = current.velocity();
        var nextPos = currentPos.add(velocity);
        velocity = velocity.scale(context.additionalInfo() instanceof WitherSkullChargedInfo chargedInfo && chargedInfo.charged ? 0.73F: 0.99f/*charged:0.73f*/ );
        return new ProjectileState(
                nextPos,
                velocity,
                current.onFire(),
                new BlockPos((int)nextPos.x,(int)nextPos.y,(int)nextPos.z),
                current.lifetime()+1,
                getHitResult(context,current,nextPos),
                current.level()
        );
    }
}
