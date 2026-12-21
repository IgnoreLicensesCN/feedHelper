package com.linearity.feedhelper.config;

import com.linearity.feedhelper.gui.GuiConfigs;
import fi.dy.masa.malilib.gui.GuiBase;
import net.minecraft.client.Minecraft;

import static com.linearity.feedhelper.client.FeedhelperClient.*;
import static com.linearity.feedhelper.client.utils.ElytraHelper.elytraBreak;
import static com.linearity.feedhelper.config.Hotkeys.*;

public class Callbacks {

    public static void init() {
        OPEN_CONFIG_GUI.getKeybind().setCallback((keyAction, iKeybind) -> {
            GuiBase.openGui(new GuiConfigs());
            return true;
        });
        FARM.getKeybind().setCallback((keyAction, iKeybind) -> {
            tryFarm(Minecraft.getInstance());
            return true;
        });
        FEED.getKeybind().setCallback(((keyAction, iKeybind) -> {
            tryFeedNearbyAnimals(Minecraft.getInstance());
            return true;
        }));
        ATTACK_HEALTH_LOWEST_GROWN_ANIMAL.getKeybind().setCallback(((keyAction, iKeybind) -> {
            tryAttackHealthLowestGrownAnimal(Minecraft.getInstance());
            return true;
        }));
        ELYTRA_BREAK.getKeybind().setCallback(((keyAction, iKeybind) -> {
            elytraBreak();
            return true;
        }));
        SELECTED_AREA_TRY_INSTANT_BREAK.getKeybind().setCallback((keyAction, iKeybind) -> {
            tryInstantBreakInRange();
            return true;
        });
    }
}
