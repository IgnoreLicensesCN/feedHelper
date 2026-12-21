package com.linearity.feedhelper.client.utils;

import com.linearity.feedhelper.client.mixin.FireworkRocketEntityAccessor;
import com.linearity.feedhelper.client.utils.projectiletrace.HitResultFrameInfo;
import com.linearity.feedhelper.client.utils.projectiletrace.MissHitResultForPos;
import com.linearity.feedhelper.client.utils.projectiletrace.ProjectileSimulateContext;
import com.linearity.feedhelper.client.utils.projectiletrace.ProjectileState;
import com.linearity.feedhelper.client.utils.projectiletrace.additionalinfo.FireworkRocketAdditionalInfo;
import com.linearity.feedhelper.client.utils.projectiletrace.impl.AbstractArrowSimulator;
import com.linearity.feedhelper.config.Configs;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Iterator;
import java.util.List;

import static com.linearity.feedhelper.client.FeedhelperClient.hitResultInfo;
import static com.linearity.feedhelper.client.utils.RangingSystemRelated.*;
import static com.linearity.feedhelper.client.utils.projectiletrace.impl.AbstractArrowSimulator.arrowInertiaAtPosFunc;
import static com.linearity.feedhelper.config.Configs.ProjectileTraceArgs.FIREWORK_BEAM_WIDTH;
import static com.linearity.feedhelper.config.RangingSystemFeatureToggle.SHOW_ARROW_HIT_RESULT;

public class ProjectilePredictionRenderer {
    public static void renderProjectilePath(
            Level world,
            PoseStack matrices, List<ProjectileState> path, Vec3 cameraPos,
            float[] color, double beamWidth, float sphereRadius
    ) {
        if (path.isEmpty()) return;
        if (path.size() < 2) return;
        var pathIterator = path.iterator();
        var currentState = pathIterator.next();
        var nextState = currentState;
        matrices.pushPose();
        while (pathIterator.hasNext()) {
            nextState = pathIterator.next();
            Vec3 start = currentState.pos()
                    .subtract(cameraPos);
            Vec3 end = nextState.pos()
                    .subtract(cameraPos);
            RenderingUtils.renderBeam(matrices, start, end, color, (float) beamWidth);
            currentState = nextState;
        }

        // 渲染终点小球
        Vec3 hitPos = nextState.pos()
                .subtract(cameraPos);
        renderFireworkSphere(matrices, hitPos, sphereRadius, color, 8);
    }

    private static boolean hasFlame(ClientLevel level, ItemStack stack) {
        // 通过 level 的 registryAccess 查找附魔注册表
        return level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT) // 找到附魔表
                .get(Enchantments.FLAME)              // 用 ResourceKey 换取 Holder
                .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack) > 0)
                .orElse(false);
    }
    public static void renderPlayerAbstractArrowPrediction(
            Player player,
            @Nullable ItemStack weaponStack,
            ClientLevel world, PoseStack matrices,
            float[] color, double beamWidth, float sphereRadius,
            Vec3 cameraPos,
            Vec3 startPos,
            Vec3 velocity,
            boolean startWithFire,
            AABB aabbAtPosZero,
            ProjectileSimulateContext.InertiaAtPosFunction inertiaAtPosFunc
            ){

        var startState = new ProjectileState(
                startPos, velocity, startWithFire, BlockPosUtils.fromVec3(startPos), 0, new MissHitResultForPos(startPos),
                player.level()
        );
        var context = new ProjectileSimulateContext<>(
                world,
                false,
                inertiaAtPosFunc,
                false,
                0.05,
                aabbAtPosZero,
                null
        );
        var path = predictArrowPath(context, startState);

        renderProjectilePath(world,matrices, path, cameraPos,color,beamWidth,sphereRadius);


        var hitResult = path.getLast().hitResult();
        var currentHealthLine = "";
        var expectHealthLine = "";
        if (hitResult instanceof EntityHitResult entityHitResult){
            var entityHit = entityHitResult.getEntity();
            if (entityHit instanceof LivingEntity living){
                currentHealthLine = "%.2f/%.2f".formatted(living.getHealth(),living.getMaxHealth());
                var absorptionAmount = living.getAbsorptionAmount();
                if (absorptionAmount > 0){
                    currentHealthLine = "(+%.2f)".formatted(absorptionAmount) + currentHealthLine;
                }
                if (living.canBeHitByProjectile()){
                    var dmgRange = AbstractArrowSimulator.damageSimulate(world,player.fallDistance>0,entityHitResult,
                            weaponStack,path.getLast().velocity());
                    expectHealthLine = "%.2f~%.2f".formatted(dmgRange.min(),dmgRange.max());
                }
            }
        }
        submitHitResultOnScreen(world,hitResult,currentHealthLine,expectHealthLine);
    }
    public static void renderPlayerBowPrediction(
            Player player, ItemStack bow,
            ClientLevel world, PoseStack matrices,
            Vec3 cameraPos
    ) {
        int useTicks = player.getTicksUsingItem();
        float charge = BowItem.getPowerForTime(useTicks);

        Vec3 startPos = player.getEyePosition();
        Vec3 velocity = player.getLookAngle()
                .scale(charge * 3.0); // Minecraft 弓初速度

        boolean startWithFire = hasFlame(world, bow);

        renderPlayerAbstractArrowPrediction(
                player,
                bow,
                world,
                matrices,
                new float[]{1f, 0.9f, 0.1f, 0.5f},
                0.1,
                0.5f,
                cameraPos,
                startPos,
                velocity,
                startWithFire,
                EntityType.ARROW.getSpawnAABB(0,0,0),
                arrowInertiaAtPosFunc(world,0.6F,0.99F)
        );
    }

    public static Vector3f getProjectileShotVectorCrossbow(LivingEntity livingEntity, Vec3 vec3, float f) {
        Vector3f vector3f = vec3.toVector3f().normalize();
        Vector3f vector3f2 = new Vector3f(vector3f).cross(new Vector3f(0.0F, 1.0F, 0.0F));
        if (vector3f2.lengthSquared() <= 1.0E-7) {
            Vec3 vec32 = livingEntity.getUpVector(1.0F);
            vector3f2 = new Vector3f(vector3f).cross(vec32.toVector3f());
        }

        Vector3f vector3f3 = new Vector3f(vector3f).rotateAxis((float) (Math.PI / 2), vector3f2.x, vector3f2.y, vector3f2.z);
        return new Vector3f(vector3f).rotateAxis(f * (float) (Math.PI / 180.0), vector3f3.x, vector3f3.y, vector3f3.z);
    }

    private static final RandomSource CROSSBOW_SPREAD_RANDOM = RandomSource.createNewThreadLocalInstance();
    public static void renderPlayerCrossbowPrediction(
            Player shooter,
            ItemStack weaponStack,
            ClientLevel world,
            PoseStack matrices,
            Vec3 cameraPos,
            float tickDelta
    ) {
        if (!(weaponStack.getItem() instanceof CrossbowItem) || !CrossbowItem.isCharged(weaponStack)) return;

        ChargedProjectiles projectiles = weaponStack.getOrDefault(
                DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);

        boolean multishot = weaponStack.getEnchantments()
                .keySet()
                .stream()
                .anyMatch(e -> e.unwrapKey()
                        .map(k -> k == Enchantments.MULTISHOT)
                        .orElse(false));

        float[] angles = multishot ? new float[]{0f, 10f, -10f} : new float[]{0f};
        float multishotSpreadFactor/*projectile spread*/ = multishot ? 10 : 0;
        float shootingPower/*shooting power*/ = projectiles.contains(Items.FIREWORK_ROCKET) ? 1.6F : 3.15F;
        float spreadScale = 1;
        int listsize = multishot?3:1;

//        float h = EnchantmentHelper.processProjectileSpread(serverLevel, itemStack, livingEntity, 0.0F);
        float i = listsize == 1 ? 0.0F : 2.0F * multishotSpreadFactor / (listsize - 1);
        float j = (listsize - 1) % 2 * i / 2.0F;
        float k = 1.0F;

        LivingEntity target = null;
        for (int itemIndex = 0;itemIndex < projectiles.getItems().size();itemIndex++) {

            ItemStack proj = projectiles.getItems().get(itemIndex);
            if (!proj.isEmpty()) {
                float m = j + k * ((itemIndex + 1) / 2) * i;
                k = -k;
                int n = itemIndex;
                Vector3f vec3f;
                var startPos = new Vec3(shooter.getX(), shooter.getEyeY() - 0.1F, shooter.getZ());
                if (target != null) {
                    double d1 = target.getX() - shooter.getX();
                    double e1 = target.getZ() - shooter.getZ();
                    double j1 = Math.sqrt(d1 * d1 + e1 * e1);
                    double k1 = target.getY(0.3333333333333333) - startPos.y + j1 * 0.2F;
                    vec3f = getProjectileShotVectorCrossbow(shooter, new Vec3(d1, k1, e1), m);
                } else {
                    Vec3 vec3 = shooter.getUpVector(1.0F);
                    Quaternionf quaternionf = new Quaternionf().setAngleAxis(m * (float) (Math.PI / 180.0), vec3.x, vec3.y, vec3.z);
                    Vec3 vec32 = shooter.getViewVector(1.0F);
                    vec3f = vec32.toVector3f().rotate(quaternionf);
                }
                var velocity = new Vec3(vec3f.x,vec3f.y,vec3f.z)
                        .normalize()
                        .add(CROSSBOW_SPREAD_RANDOM.triangle(0.0, 0.0172275 * spreadScale),
                                CROSSBOW_SPREAD_RANDOM.triangle(0.0, 0.0172275 * spreadScale),
                                CROSSBOW_SPREAD_RANDOM.triangle(0.0, 0.0172275 * spreadScale)
                        )
                        .scale(shootingPower);
                boolean isFirework = proj.is(Items.FIREWORK_ROCKET);
                if (!isFirework) {
                    renderPlayerAbstractArrowPrediction(
                            shooter,
                            weaponStack,
                            world,
                            matrices,
                            new float[]{1f, 0.9f, 0.1f, 0.5f},
                            0.1,
                            0.5f,
                            cameraPos,
                            startPos,
                            new Vec3(velocity.x, velocity.y, velocity.z),
                            hasFlame(world, weaponStack),
                            EntityType.ARROW.getSpawnAABB(0,0,0),
                            arrowInertiaAtPosFunc(world,0.6F,0.99F)
                    );
                } else {
                    renderFireworkPrediction(world, matrices, cameraPos, proj, startPos, new Vec3(velocity.x, velocity.y, velocity.z), FireworkRocketAdditionalInfo.of(true, proj));
                }
            }
        }
    }

    public static void renderFireworkPrediction(
            ClientLevel world,
            PoseStack matrices,
            Vec3 cameraPos,
            ItemStack proj,
            Vec3 startPos,
            Vec3 velocity,
            FireworkRocketAdditionalInfo info
    ) {
        var lifetime = 0;
        var context = new ProjectileSimulateContext<>(
                world,
                false,
                _any -> 1.F,
                false,
                0,
                EntityType.FIREWORK_ROCKET.getSpawnAABB(0, 0, 0),
                info
        );
        var canHoldTicks = info.lifetimeLimit();
        if (info.entity() instanceof FireworkRocketEntityAccessor accessor) {
            var duration = 1;
            var fireworkStack = info.entity().getItem();
            Fireworks fireworks = fireworkStack.get(DataComponents.FIREWORKS);
            if (fireworks != null) {
                duration += fireworks.flightDuration();
            }
            lifetime = accessor.feedhelper$getLife();
            canHoldTicks = Math.max(10 * duration,accessor.feedhelper$getLifetime()) - lifetime;
        }
        var startState = new ProjectileState(
                startPos,
                velocity,
                false,
                BlockPosUtils.fromVec3(startPos),
                lifetime,
                new MissHitResultForPos(startPos),
                world
        );
        int pathLimit = Configs.ProjectileTraceArgs.FIREWORK_PREDICATE_TICKS;
        int pathSize = Math.min(pathLimit,canHoldTicks);
        float[] color = getFireworkBeamColor(proj);
        var last = renderPath(predictFireworkPath(context, startState,pathSize),color,color,FIREWORK_BEAM_WIDTH,matrices);
        if (last == null) {
            return;
        }
        matrices.pushPose();
        Vec3 hitPos = last.pos()
                .subtract(cameraPos);
        renderFireworkSphere(matrices, hitPos, info.radius(), color, 16);
        info.submitExplodeHitEntityResults(world, last.hitResult().getLocation());
//        renderAdditionalFireworkPrediction(world, matrices, cameraPos, info, context, last, color, beamWidth);
        matrices.popPose();
    }

    private static void renderAdditionalFireworkPrediction(
            ClientLevel world,
            PoseStack matrices,
            Vec3 cameraPos,
            FireworkRocketAdditionalInfo info, ProjectileSimulateContext<FireworkRocketAdditionalInfo> context, ProjectileState currentState, float[] color, float beamWidth) {
        ProjectileState nextState;
        Iterator<ProjectileState> pathIterator;
        Vec3 hitPos;
        var addPath = predictFireworkPath(
                new ProjectileSimulateContext<>(
                        context.level(),
                        context.isInGround(),
                        context.inertiaAtPos(),
                        context.isNoPhysics(),
                        context.gravity(),
                        context.boundingBoxAtZeroPos(),
                        new FireworkRocketAdditionalInfo(
                                info.shootAtAngle(),
                                info.entity(),
                                info.lifetimeLimit() + 11,
                                info.fireworkStack(),
                                info.radius(),
                                info.maxDamage(),
                                info.explosions()
                        )
                ), currentState,11);
        if (!addPath.isEmpty()) {
            pathIterator = addPath.iterator();
            while (pathIterator.hasNext()) {
                nextState = pathIterator.next();
                Vec3 start = currentState.pos()
                        .subtract(cameraPos);
                Vec3 end = nextState.pos()
                        .subtract(cameraPos);
                RenderingUtils.renderBeam(matrices, start, end, color, beamWidth);
                currentState = nextState;
            }
            hitPos = currentState.pos().subtract(cameraPos);
            renderFireworkSphere(matrices, hitPos, info.radius(), color, 16);
            info.submitExplodeHitEntityResults(world, currentState.hitResult().getLocation());
        }
    }

    public static void renderFireworkSphere(PoseStack matrices, Vec3 hitPos, float info, float[] color, int latDivisions) {
        matrices.pushPose();
        matrices.translate(hitPos.x, hitPos.y, hitPos.z);
        RenderingUtils.renderTransparentSphere(matrices, 0, 0, 0, info, color, latDivisions, latDivisions);
        matrices.popPose();
    }


    public static void submitHitResultOnScreen(Level level, HitResult hitResult,String currentHealthLine,String expectHitHealthLine) {
        if (!SHOW_ARROW_HIT_RESULT.getBooleanValue()){
            return;
        }
//        if (hitResult.getType() == HitResult.Type.MISS) {
//            return;
//        }
        var client = Minecraft.getInstance();
        var hitPos = hitResult.getLocation();
        Vec3 screen = RenderingUtils.worldToScreen(client, hitPos);
        if (screen == null) return;

        int x = (int) screen.x;
        int y = (int) screen.y;


        var name = "";
        if (hitResult instanceof EntityHitResult entityHitResult) {
            name = entityHitResult.getEntity()
                    .getName()
                    .getString();
        }
        if (hitResult instanceof BlockHitResult blockHitResult) {
            name = level.getBlockState(blockHitResult.getBlockPos())
                    .getBlock()
                    .getName()
                    .getString();
        }
        String printText = name + " " + String.format("x=%.3f,y=%.3f,z=%.3f", hitPos.x(), hitPos.y(), hitPos.z());
        hitResultInfo.add(new HitResultFrameInfo(printText,0xFF39C5BB,x,y,currentHealthLine,expectHitHealthLine));
    }

    private static final float[] NULL_FIREWORK_COLOR = {1,1,1,.5F};
    public static float[] getFireworkBeamColor(@Nullable ItemStack proj) {
        if (proj == null){return NULL_FIREWORK_COLOR;}
        float[] color = new float[]{1,1,1,.5F};

        var fireworkComp = proj.getComponents()
                .get(DataComponents.FIREWORKS);
        if (fireworkComp != null && !fireworkComp.explosions()
                .isEmpty()) {
            FireworkExplosion explosion = fireworkComp.explosions()
                    .getFirst();
            if (!explosion.colors()
                    .isEmpty()) {
                int c = explosion.colors()
                        .getInt(0);
                color[0] = ((c >> 16) & 0xFF) / 255f;
                color[1] = ((c >> 8) & 0xFF) / 255f;
                color[2] = (c & 0xFF) / 255f;
            }
            if (!explosion.fadeColors()
                    .isEmpty()) {
                int c = explosion.fadeColors()
                        .getInt(0);
                color[0] = (color[0] + ((c >> 16) & 0xFF) / 255f) / 2f;
                color[1] = (color[1] + ((c >> 8) & 0xFF) / 255f) / 2f;
                color[2] = (color[2] + (c & 0xFF) / 255f) / 2f;
            }
        } else {
            color[0] = 1f;
            color[1] = 0.5f;
            color[2] = 0f; // 默认橙色
        }
        return color;
    }

    /**
     * 玩家三叉戟预测
     */
    public static void renderPlayerTridentPrediction(
            Player player, ItemStack trident,
            ClientLevel world, PoseStack matrices,
            Vec3 cameraPos
    ) {
        Vec3 startPos = player.getEyePosition();
        Vec3 velocity = player.getLookAngle()
                .scale(2.5);
        renderPlayerAbstractArrowPrediction(
                player,
                trident,
                world,
                matrices,
                new float[]{1f, 0.9f, 0.1f, 0.5f},
                0.1,
                0.5f,
                cameraPos,
                startPos,
                velocity,
                false,
                EntityType.ARROW.getSpawnAABB(0,0,0),
                _any -> 0.99F
        );
    }
}

