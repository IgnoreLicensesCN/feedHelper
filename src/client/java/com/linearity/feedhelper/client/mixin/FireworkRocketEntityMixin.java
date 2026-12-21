package com.linearity.feedhelper.client.mixin;

import com.linearity.feedhelper.client.utils.BlockPosUtils;
import com.linearity.feedhelper.client.utils.IProjectileSimulationSupported;
import com.linearity.feedhelper.client.utils.projectiletrace.MissHitResultForPos;
import com.linearity.feedhelper.client.utils.projectiletrace.ProjectileSimulateContext;
import com.linearity.feedhelper.client.utils.projectiletrace.ProjectileState;
import com.linearity.feedhelper.client.utils.projectiletrace.additionalinfo.FireworkRocketAdditionalInfo;
import com.linearity.feedhelper.config.Configs;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

import static com.linearity.feedhelper.client.utils.ProjectilePredictionRenderer.getFireworkBeamColor;
import static com.linearity.feedhelper.client.utils.ProjectilePredictionRenderer.renderFireworkSphere;
import static com.linearity.feedhelper.client.utils.RangingSystemRelated.predictFireworkPath;
import static com.linearity.feedhelper.client.utils.RangingSystemRelated.renderPath;
import static com.linearity.feedhelper.config.Configs.ProjectileTraceArgs.FIREWORK_BEAM_WIDTH;

@Mixin(FireworkRocketEntity.class)
public class FireworkRocketEntityMixin implements IProjectileSimulationSupported {

    @Override
    public void feedhelper$renderSimulationResult(Minecraft client, PoseStack matrices, SubmitNodeCollector submitNodeCollector) {
        var camera = client.getEntityRenderDispatcher().camera;
        if (camera == null) return;
        var cameraPos = camera.position();

        var accessor = (FireworkRocketEntityAccessor)this;
        var firework = (FireworkRocketEntity)accessor;

        var world = Minecraft.getInstance().level;

        var lifetime = 0;
        var info = FireworkRocketAdditionalInfo.of(firework);
        var context = new ProjectileSimulateContext<>(
                world,
                false,
                _any -> 1.F,
                false,
                0,
                firework.getType().getSpawnAABB(0, 0, 0),
                info
        );
        var canHoldTicks = info.lifetimeLimit();

        var duration = 1;
        var fireworkStack = firework.getItem();
        Fireworks fireworks = fireworkStack.get(DataComponents.FIREWORKS);
        if (fireworks != null) {
            duration += fireworks.flightDuration();
        }
        lifetime = accessor.feedhelper$getLife();
        canHoldTicks = Math.max(10 * duration,accessor.feedhelper$getLifetime()) - lifetime;

        var startState = new ProjectileState(
                firework.position(),
                firework.getDeltaMovement(),
                false,
                BlockPosUtils.fromVec3(firework.position()),
                lifetime,
                new MissHitResultForPos(firework.position()),
                world
        );
        int pathSize = Math.min(Configs.ProjectileTraceArgs.FIREWORK_PREDICATE_TICKS,canHoldTicks);
        float[] color = getFireworkBeamColor(fireworkStack);
        var last = renderPath(predictFireworkPath(context, startState,pathSize),color,color,FIREWORK_BEAM_WIDTH,matrices,submitNodeCollector);
        if (last == null) {
            return;
        }
        matrices.pushPose();
        Vec3 hitPos = last.pos()
                .subtract(cameraPos);
        renderFireworkSphere(matrices,submitNodeCollector, hitPos, info.radius(), color, 16);
        info.submitExplodeHitEntityResults(world, last.hitResult().getLocation());
//        renderAdditionalFireworkPrediction(world, matrices, cameraPos, info, context, last, color, beamWidth);
        matrices.popPose();
    }
}
