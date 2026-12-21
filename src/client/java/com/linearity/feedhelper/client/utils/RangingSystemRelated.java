package com.linearity.feedhelper.client.utils;

import com.linearity.feedhelper.client.mixin.AbstractArrowAccessor;
import com.linearity.feedhelper.client.mixin.CreeperEntityAccessor;
import com.linearity.feedhelper.client.utils.projectiletrace.IProjectileSimulator;
import com.linearity.feedhelper.client.utils.projectiletrace.MissHitResultForPos;
import com.linearity.feedhelper.client.utils.projectiletrace.ProjectileSimulateContext;
import com.linearity.feedhelper.client.utils.projectiletrace.ProjectileState;
import com.linearity.feedhelper.client.utils.projectiletrace.impl.AbstractArrowSimulator;
import com.linearity.feedhelper.client.utils.projectiletrace.impl.FireworkSimulator;
import com.linearity.feedhelper.config.Configs;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.*;

import static com.linearity.feedhelper.client.utils.ProjectilePredictionRenderer.*;
import static com.linearity.feedhelper.client.utils.RenderingUtils.*;
import static com.linearity.feedhelper.client.utils.projectiletrace.impl.AbstractArrowSimulator.arrowInertiaAtPosFunc;
import static com.linearity.feedhelper.config.Configs.ProjectileTraceArgs.FIREWORK_PREDICATE_TICKS;
import static com.linearity.feedhelper.config.RangingSystemFeatureToggle.SHOW_CREEPER_RANGE;

public class RangingSystemRelated {

    public static final float beamWidth = 0.2f;
    public static void rangingSystemLoopRendering(Minecraft client, PoseStack matrices, SubmitNodeCollector submitNodeCollector, float tickDelta) {
        renderForPredictEntities(client,matrices,submitNodeCollector,tickDelta);
    }

    public static void renderForPredictEntities(Minecraft client, PoseStack matrices,SubmitNodeCollector submitNodeCollector, float tickDelta) {
        var world = client.level;
        if (world == null) return;

        var camera = client.getEntityRenderDispatcher().camera;
        if (camera == null) return;

        for (Entity entity : world.entitiesForRendering()) {
            if (entity instanceof IProjectileSimulationSupported supported){
                if (supported.feedhelper$supportsPorjectileSimulation()){
                    supported.feedhelper$renderSimulationResult(client, matrices,submitNodeCollector);
                }
                continue;
            }

            if (entity instanceof DragonFireball fireball) {
                renderDragonFireballHitRange(client,world,fireball, matrices,submitNodeCollector);
                continue;
            }
            if (entity instanceof AbstractCubeMob slime){
                renderSlimeJumping(client,world,slime, matrices,submitNodeCollector);
                continue;
            }
            if (entity instanceof Creeper creeper) {
                renderCreeperBoomRange(client, creeper, matrices,submitNodeCollector, tickDelta);
                continue;
            }
            if (entity instanceof SmallFireball smallFireball){
                renderSmallFireballHitLocation(client,world,smallFireball, matrices,submitNodeCollector);
                continue;
            }
            if (entity instanceof Player player){
                renderPlayerWeaponPrediction(world,player, matrices,submitNodeCollector, tickDelta);
                continue;
            }
        }
    }

    public static void renderSmallFireballHitLocation(Minecraft client,
                                                      ClientLevel world,
                                                      SmallFireball fireball,
                                                      PoseStack matrices,SubmitNodeCollector collector
    ) {
        var camera = client.getEntityRenderDispatcher().camera;
        if (camera == null) return;
        var cameraPos = camera.position();

        // 预测火球落点
        Vec3 hitPos = predictFireballHitPos(fireball.position(), fireball.getDeltaMovement(), world);

        // 火球影响范围半径（小火球一般较小）
        float radius = 1.5f;

        // 保存矩阵状态
        matrices.pushPose();

        // 平移到落点相对于摄像机的位置
        matrices.translate(hitPos.x - cameraPos.x,
                hitPos.y - cameraPos.y,
                hitPos.z - cameraPos.z);

        // 球体颜色，可以选择橙红色渐变
        float[] color = new float[]{1f, 0.5f, 0f, 0.5f}; // 半透明橙色

        int latDivisions = 16;
        int lonDivisions = 16;

        // 渲染半透明球
        RenderingUtils.renderTransparentSphere(matrices,collector, 0, 0, 0, radius, color,
                latDivisions, lonDivisions);

        matrices.popPose();

        // 渲染光束，从火球当前位置指向落点
        Vec3 start = fireball.position().subtract(cameraPos);
        Vec3 end = hitPos.subtract(cameraPos);
        float beamWidth = 0.05f; // 光束宽度
        RenderingUtils.renderBeam(matrices,collector, start, end, color, beamWidth);
    }

    public static List<ProjectileState> predictArrowPath(AbstractArrow arrow, int maxTicks) {
        ProjectileState state = new ProjectileState(
                arrow.position(),arrow.getDeltaMovement(),
                arrow.isOnFire(),
                arrow.blockPosition(),
                0,
                new MissHitResultForPos(arrow.position()),
                arrow.level()
        );
        var accessor = (AbstractArrowAccessor) arrow;
        var context = new ProjectileSimulateContext<>(
                (ClientLevel) arrow.level(),
                accessor.feedhelper$isInGround(),
                arrowInertiaAtPosFunc(arrow.level(),accessor.feedhelper$getWaterInertia(),accessor.feedhelper$getInertia()),
                arrow.isNoPhysics(),
                arrow.getGravity(),
                arrow.getType().getSpawnAABB(0,0,0),
                null
        );
        return predictArrowPath(context, state, maxTicks);
    }

    public static List<ProjectileState> predictFireworkPath(ProjectileSimulateContext<?> context, ProjectileState startState){
        return predictFireworkPath(context,startState,FIREWORK_PREDICATE_TICKS);
    }
    public static List<ProjectileState> predictFireworkPath(ProjectileSimulateContext<?> context, ProjectileState startState, int maxTicks){
        return predictPath(context,startState,maxTicks, FireworkSimulator.INSTANCE);
    }
    public static List<ProjectileState> predictArrowPath(ProjectileSimulateContext<?> context, ProjectileState startState){
        return predictArrowPath(context,startState, Configs.ProjectileTraceArgs.ARROW_PREDICATE_TICKS);
    }
    public static List<ProjectileState> predictArrowPath(ProjectileSimulateContext<?> context, ProjectileState startState, int maxTicks){
        return predictPath(context,startState,maxTicks,AbstractArrowSimulator.INSTANCE);
    }
    public static List<ProjectileState> predictPath(ProjectileSimulateContext<?> context, ProjectileState startState, int maxTicks, IProjectileSimulator<?> simulator){
        List<ProjectileState> path = new LinkedList<>();
        ProjectileState state = startState;
        for (int tick = 0; tick < maxTicks; tick++) {
            if (state.hitResult() != null && state.hitResult().getType() != HitResult.Type.MISS) {
                break;
            }
            var nextState = simulator.simulateNextTick(context, state);
            if (Objects.equals(state,nextState)){
                break;
            }
            path.add(nextState);
            state = nextState;
        }
        return path;
    }

    public static void renderPlayerWeaponPrediction(
            ClientLevel world,
            Player player,
            PoseStack matrices,SubmitNodeCollector collector,
            float tickDelta) {
        if (player == null || world == null) return;

        var camera = Minecraft.getInstance().getEntityRenderDispatcher().camera;
        if (camera == null) return;
        Vec3 cameraPos = camera.position();

        // 遍历主手和副手
        List<ItemStack> hands = Arrays.asList(player.getMainHandItem(), player.getOffhandItem());
        for (ItemStack stack : hands) {
            if (stack.isEmpty()) continue;

            if (stack.getItem() instanceof BowItem) {
                renderPlayerBowPrediction(player, stack, world, matrices,collector, cameraPos);
            } else if (stack.getItem() instanceof CrossbowItem) {
                renderPlayerCrossbowPrediction(player, stack, world, matrices,collector, cameraPos,tickDelta);
            } else if (stack.getItem() instanceof TridentItem) {
                renderPlayerTridentPrediction(player, stack, world, matrices,collector, cameraPos);
            }
        }
    }
    public static void renderEndPointDefault(
            ProjectileState state,
            float[] color,
            PoseStack matrices,SubmitNodeCollector collector
    ){
        var camera = Minecraft.getInstance().getEntityRenderDispatcher().camera;
        if (camera == null) return;
        var cameraPos = camera.position();
        Vec3 hitPos = state.pos().subtract(cameraPos);
        float radius = 0.5f; // 小球半径
        matrices.pushPose();
        matrices.translate(hitPos.x, hitPos.y, hitPos.z);
        RenderingUtils.renderTransparentSphere(matrices,collector, 0, 0, 0, radius, color, 8, 8);
        matrices.popPose();
    }
    public static @Nullable ProjectileState /*lastState*/ renderPath(
            List<ProjectileState> path,
            final float[] color,
            final float[] firedColor,
            float beamWidth,
            PoseStack matrices,
            SubmitNodeCollector submitNodeCollector
    ){
        if (path.isEmpty()) return null;
        var camera = Minecraft.getInstance().getEntityRenderDispatcher().camera;
        if (camera == null) return path.getFirst();
        var cameraPos = camera.position();
        if (path.size() < 2) return path.getFirst();
        var pathIterator = path.iterator();
        var currentState = pathIterator.next();
        var nextState = currentState;

        // 遍历路径渲染每一段光束
        matrices.pushPose();
        while (pathIterator.hasNext()){
            nextState = pathIterator.next();
            RenderingUtils.renderBeam(
                    matrices,
                    submitNodeCollector,
                    currentState.pos().subtract(cameraPos),
                    nextState.pos().subtract(cameraPos),
                    nextState.onFire()?firedColor:color,
                    beamWidth);
            currentState = nextState;
        }
        matrices.popPose();
        return currentState;
    }

    public static void renderCreeperBoomRange(Minecraft client,
                                              Creeper creeper,
                                              PoseStack matrices,SubmitNodeCollector collector,
                                              float tickDelta) {
        if (!SHOW_CREEPER_RANGE.getBooleanValue()) {
            return;
        }
        var camera = client.getEntityRenderDispatcher().camera;
        if (camera == null) return;
        var cameraPos = camera.position();
        float radius = ((CreeperEntityAccessor)creeper).getExplosionRadius() * (creeper.isPowered() ? 2f : 1f);

        // 颜色渐变逻辑：正在蓄力则红色，否则灰色
        float fuseProgress = creeper.getSwelling(tickDelta); // 0~1
        float r = 0.5f + (1f - 0.5f) * fuseProgress; // 0.5 -> 1
        float g = 0.5f * (1f - fuseProgress);         // 0.5 -> 0
        float b = 0.5f * (1f - fuseProgress);         // 0.5 -> 0
        float a = 0.5f;                               // 半透明
        float[] color = new float[]{r, g, b, a};

        Vec3 pos = creeper.position();

        matrices.pushPose();
        matrices.translate(
                pos.x - cameraPos.x,
                pos.y - cameraPos.y,
                pos.z - cameraPos.z
        );

        int latDivisions = 16;
        int lonDivisions = 16;
        RenderingUtils.renderTransparentSphere(matrices,collector, 0, 0, 0, radius, color, latDivisions, lonDivisions);
        RenderingUtils.renderTransparentSphere(matrices,collector, 0, 0, 0, radius*2, color, latDivisions, lonDivisions);
        matrices.popPose();
    }


    public static void renderSlimeJumping(Minecraft client,
                                          ClientLevel world,
                                          AbstractCubeMob slime,
                                          PoseStack matrices,
                                          SubmitNodeCollector collector) {

        float[] color = slime instanceof MagmaCube
                ? new float[]{1.f, 0xa5 / 255.f, 0x50 / 255.f, 1f}
                : new float[]{0f, 1f, 0f, 1f};

        collector.submitCustomGeometry(
                matrices,RenderTypes.lines(),((pose, consumer) -> {

                    Vec3 startPos = slime.position();
                    Vec3 velocity = slime.getDeltaMovement();

                    double gravity = 0.08;
                    double drag = 0.98;
                    int maxTicks = 40; // 2秒预测

                    Vec3 pos = startPos;
                    Vec3 vel = velocity;
                    var camera = client.getEntityRenderDispatcher().camera;
                    if (camera == null) return;
                    var cameraPos = camera.position();

                    List<Vec3> trajectory = new ArrayList<>();
                    trajectory.add(pos);

                    for (int i = 0; i < maxTicks; i++) {
                        // 预测下一位置
                        Vec3 nextPos = pos.add(vel);

                        // 检查方块碰撞（近似，只检测垂直）
                        BlockPos blockBelow = new BlockPos(
                                (int)Math.floor(nextPos.x),
                                (int)Math.floor(nextPos.y - 0.01),
                                (int)Math.floor(nextPos.z)
                        );
                        if (!world.isEmptyBlock(blockBelow)) {
                            // 落地，停止预测
                            nextPos = new Vec3(nextPos.x, Math.ceil(nextPos.y), nextPos.z);
                            trajectory.add(nextPos);
                            break;
                        }

                        trajectory.add(nextPos);

                        // 更新速度
                        vel = new Vec3(vel.x * drag, vel.y - gravity, vel.z * drag);

                        pos = nextPos;
                    }

                    if (trajectory.size() < 2){return;}
                    // 渲染轨迹
                    for (int i = 0; i < trajectory.size() - 1; i++) {
                        Vec3 from = trajectory.get(i).subtract(cameraPos);
                        Vec3 to = trajectory.get(i + 1).subtract(cameraPos);
                        putLine(consumer, matrices.last().pose(), 0, 0, 0,
                                new Vector3f((float) from.x, (float) from.y, (float) from.z),
                                new Vector3f((float) to.x, (float) to.y, (float) to.z),
                                color);
                    }

                    // 落点Box
                    Vec3 landingPos = trajectory.getLast();
                    AABB landingBox = slime.getBoundingBox().move(landingPos.subtract(slime.position()));
                    renderBoxLines(landingBox, matrices, consumer, color, cameraPos);
                })
        );
    }

    public static void renderDragonFireballHitRange(Minecraft client,
                                                    ClientLevel world,DragonFireball fireball,
                                                    PoseStack matrices, SubmitNodeCollector collector) {
        var camera = client.getEntityRenderDispatcher().camera;
        if (camera == null) return;
        var cameraPos = camera.position();
        Vec3 hitPos = predictDragonFireballHitPos(fireball.position(), fireball.getDeltaMovement(), world);
        float radius = 3.0f; // 范围半径

        // 开始渲染球
        matrices.pushPose();

        // 平移到落点
        matrices.translate(hitPos.x - cameraPos.x,
                hitPos.y - cameraPos.y,
                hitPos.z - cameraPos.z);
        float[] color = ENDER_DRAGON_PURPLE;

        int latDivisions = 16;  // 纬度分割数
        int lonDivisions = 16;  // 经度分割数
        RenderingUtils.renderTransparentSphere(matrices,collector, 0, 0, 0, radius, color,
                latDivisions, lonDivisions);

        matrices.popPose();

        RenderingUtils.renderBeam(matrices,collector,
                fireball.position().subtract(cameraPos),
                hitPos.subtract(cameraPos),
                color,
                beamWidth);
    }

    @Deprecated(forRemoval = true)
    public static Vec3 predictDragonFireballHitPos(Vec3 startPos, Vec3 velocity, Level world) {
        Vec3 endPos = startPos.add(velocity.scale(200)); // 远距离延长射线
        ClipContext context = new ClipContext(
                startPos,
                endPos,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                CollisionContext.empty()
        );

        BlockHitResult result = world.clip(context);
        if (result.getType() != HitResult.Type.MISS) {
            return result.getLocation();
        }
        else {
            return endPos; // 如果射线没有撞到方块，就延长到最大范围
        }
    }

    @Deprecated(forRemoval = true)
    public static Vec3 predictFireballHitPos(Vec3 startPos, Vec3 velocity, ClientLevel world) {
        Vec3 pos = startPos;

        double maxDistance = 100.0; // 最远预测距离
        double step = 0.1; // 每次移动步长
        double traveled = 0;

        while (traveled < maxDistance) {
            Vec3 nextPos = pos.add(velocity.scale(step));

            // 射线检测方块
            var hit = world.clip(new ClipContext(
                    pos, nextPos,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    CollisionContext.empty()
            ));

            if (hit.getType() != HitResult.Type.MISS) {
                return hit.getLocation();
            }

            pos = nextPos;
            traveled += velocity.length() * step;

            // 可选：考虑引力/阻力等
            // vel = vel.add(0, -0.03, 0); // 如果模拟小火球下坠
        }

        // 没有撞击，返回终点
        return pos;
    }
}
