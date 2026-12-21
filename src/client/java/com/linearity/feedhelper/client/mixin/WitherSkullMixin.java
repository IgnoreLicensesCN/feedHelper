package com.linearity.feedhelper.client.mixin;

import com.linearity.feedhelper.client.utils.IProjectileSimulationSupported;
import com.linearity.feedhelper.client.utils.RenderingUtils;
import com.linearity.feedhelper.client.utils.projectiletrace.MissHitResultForPos;
import com.linearity.feedhelper.client.utils.projectiletrace.ProjectileSimulateContext;
import com.linearity.feedhelper.client.utils.projectiletrace.ProjectileState;
import com.linearity.feedhelper.client.utils.projectiletrace.impl.WitherSkullSimulator;
import com.linearity.feedhelper.config.Configs.ProjectileTraceArgs;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

import static com.linearity.feedhelper.client.utils.RangingSystemRelated.*;
import static com.linearity.feedhelper.client.utils.projectiletrace.impl.WitherSkullSimulator.WitherSkullChargedInfo.CHARGED_INFO;
import static com.linearity.feedhelper.client.utils.projectiletrace.impl.WitherSkullSimulator.WitherSkullChargedInfo.NOT_CHARGED_INFO;
import static com.linearity.feedhelper.config.Configs.ProjectileTraceArgs.*;

@Mixin(WitherSkull.class)
public class WitherSkullMixin implements IProjectileSimulationSupported {
    @Override
    public void feedhelper$renderSimulationResult(Minecraft client, PoseStack matrices, SubmitNodeCollector submitNodeCollector) {
        var skull = (WitherSkull) (Object) this;
        var world = client.level;
        var camera = client.getEntityRenderDispatcher().camera;
        if (camera == null) return;
        var cameraPos = camera.position();
        Vec3 startPos = skull.position()/*.subtract(cameraPos)*/;

        boolean charged = skull.isDangerous();

        var path = predictPath(new ProjectileSimulateContext<>(
                        world,
                        skull.onGround(),
                        pos -> 0,//unused
                        skull.noPhysics,
                        skull.getGravity(),
                        skull.getType().getSpawnAABB(0, 0, 0),
                        skull.isDangerous() ? CHARGED_INFO : NOT_CHARGED_INFO
                ),
                new ProjectileState(
                        skull.position(),
                        skull.getDeltaMovement(),
                        skull.isOnFire(),
                        skull.blockPosition(),
                        skull.tickCount,
                        new MissHitResultForPos(skull.position()),
                        skull.level()
                ), ProjectileTraceArgs.WITHER_SKULL_PREDICATE_TICKS, WitherSkullSimulator.INSTANCE);
        if (path.size() > 2) {
            path = List.of(path.getFirst(),path.getLast());
        }
        var color = charged ? WITHER_SKULL_CHARGED_COLOR : WITHER_SKULL_NOT_CHARGED_COLOR;
        var last = renderPath(
                path,color,color,WITHER_SKULL_BEAM_WIDTH,matrices,submitNodeCollector
        );
        if (last == null) return;
        var hitPos = last.pos().subtract(cameraPos);
        float radius = 2.0f;
        matrices.pushPose();
        matrices.translate(hitPos.x, hitPos.y, hitPos.z);

        RenderingUtils.renderTransparentSphere(
                matrices,submitNodeCollector,
                0, 0, 0,
                radius,
                color,
                16, 16
        );
        RenderingUtils.renderTransparentSphere(
                matrices,submitNodeCollector,
                0, 0, 0,
                radius*2,
                color,
                16, 16
        );
        matrices.popPose();
    }
}
