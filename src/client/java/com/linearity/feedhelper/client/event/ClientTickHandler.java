package com.linearity.feedhelper.client.event;

import com.linearity.feedhelper.client.utils.ActiveDefenseRelated;
import com.linearity.feedhelper.client.utils.ClientShotPredictor;
import com.linearity.feedhelper.config.FeatureToggle;
import fi.dy.masa.malilib.interfaces.IClientTickHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.component.ChargedProjectiles;

import static com.linearity.feedhelper.client.FeedhelperClient.*;
import static com.linearity.feedhelper.client.utils.ElytraHelper.avoidElytraCollisionLoop;
import static com.linearity.feedhelper.client.utils.ElytraHelper.avoidElytraCollisionWithBreakLoop;
import static com.linearity.feedhelper.client.utils.InventoryUtils.equipToHandIf;
import static com.linearity.feedhelper.config.FeatureToggle.AUTO_CHANGE_CROSSBOW;

public class ClientTickHandler implements IClientTickHandler {
    @Override
    public void onClientTick(Minecraft client) {

        if (FeatureToggle.FILL_LAVA.getBooleanValue()){
            fillLavaLoop(client);
        }
        if (FeatureToggle.PLACE_WATER_PREVENT_DAMAGE.getBooleanValue()) {
            checkIfPlaceWater(client);
        }
        if (FeatureToggle.AUTO_ATTACK.getBooleanValue()){
            autoAttackLoop(client);
        }
        if (FeatureToggle.ACTIVE_DEFENSE.getBooleanValue()) {
            ActiveDefenseRelated.activeDefenseLoop(client);
        }
        if (FeatureToggle.ACTIVE_DEFENSE_SHIELDING.getBooleanValue()) {
            ActiveDefenseRelated.activeDefenseShieldingLoop(client);
        }
        if (FeatureToggle.AUTO_TORCH.getBooleanValue()){
            autoTorchLoop(client);
        }
        if (FeatureToggle.AVOID_ELYTRA_COLLISION.getBooleanValue()){
            avoidElytraCollisionLoop(client);
        }
        if (FeatureToggle.AVOID_ELYTRA_COLLISION_WITH_BREAK.getBooleanValue()){
            avoidElytraCollisionWithBreakLoop(client);
        }
        while (!runOnNextTickQueue.isEmpty()) {
            Runnable r = runOnNextTickQueue.poll();
            if (r != null) {
                r.run();
            }
        }

        if (AUTO_CHANGE_CROSSBOW.getBooleanValue()){
            checkAndChangePlayerCrossbow();
        }

        ClientShotPredictor.onClientTick(client);
    }

    private static void checkAndChangePlayerCrossbow() {
        var player = Minecraft.getInstance().player;
        if (player == null){
            return;
        }
        if (player.isUsingItem()){
            return;
        }
        for (var hand : InteractionHand.values()) {
            var handItem = player.getItemInHand(hand);
            if (handItem.getItem() instanceof CrossbowItem) {
                ChargedProjectiles projectileInHand = handItem.get(DataComponents.CHARGED_PROJECTILES);
                if (projectileInHand == null || projectileInHand.isEmpty()) {
                    equipToHandIf(
                            (invStack) -> {
                                var p = Minecraft.getInstance().player;
                                if (p != null) {
                                    if (invStack == p.getMainHandItem() || invStack == p.getOffhandItem()) {
                                        return false;
                                    }
                                }
                                if (invStack.getItem() instanceof CrossbowItem) {
                                    ChargedProjectiles projectileComponent = invStack.get(DataComponents.CHARGED_PROJECTILES);
                                    return projectileComponent != null && !projectileComponent.isEmpty();
                                }
                                return false;
                            }, Minecraft.getInstance(), hand
                    );
                    break;
                }
            }
        }
    }
}
