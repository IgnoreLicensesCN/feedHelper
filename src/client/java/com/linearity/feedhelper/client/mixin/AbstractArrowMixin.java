package com.linearity.feedhelper.client.mixin;

import com.linearity.feedhelper.client.utils.IProjectileSimulationSupported;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;

import static com.linearity.feedhelper.client.utils.RangingSystemRelated.*;
import static com.linearity.feedhelper.config.Configs.ProjectileTraceArgs.*;

@Mixin(AbstractArrow.class)
public class AbstractArrowMixin implements IProjectileSimulationSupported {
    @Override
    public void feedhelper$renderSimulationResult(Minecraft client, PoseStack matrices, SubmitNodeCollector submitNodeCollector) {
        var arrow = (AbstractArrow) (Object) this;
        if (arrow.getDeltaMovement().lengthSqr() < 1e-6) return;
        var last = renderPath(
                predictArrowPath(arrow, ARROW_PREDICATE_TICKS),
                ARROW_WITHOUT_FIRE_COLOR,
                ARROW_WITH_FIRE_COLOR,
                ARROW_BEAM_WIDTH,
                matrices,
                submitNodeCollector
        );
        if (last == null) {
            return;
        }
        renderEndPointDefault(
                last,
                ARROW_WITHOUT_FIRE_COLOR,
                matrices,
                submitNodeCollector
        );
    }
}
