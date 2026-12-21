package com.linearity.feedhelper.client.utils;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;

public interface IProjectileSimulationSupported {
    default boolean feedhelper$supportsPorjectileSimulation(){
        return true;
    }
    void feedhelper$renderSimulationResult(
            Minecraft client,
            PoseStack matrices,
            SubmitNodeCollector submitNodeCollector
    );
}
