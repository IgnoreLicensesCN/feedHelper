package com.linearity.feedhelper.client.utils.projectiletrace;

import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class MissHitResultForPos extends HitResult {

    public MissHitResultForPos(Vec3 vec3) {
        super(vec3);
    }

    @Override
    public HitResult.Type getType() {
        return HitResult.Type.MISS;
    }
}
