package com.linearity.feedhelper.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static com.linearity.feedhelper.config.FeatureToggle.AVOID_BREAK_TORCH_WHEN_HOLD_PICKAXE;


@Mixin(WallTorchBlock.class)
public abstract class WallTorchBlockMixin {
    @Inject(
            method = "getShape*",
            at =@At("HEAD"),
            cancellable = true
    )
    private void feedHelper$makeShapeInvalidWhenHoldingPickaxe(BlockState blockState, BlockGetter blockGetter, BlockPos blockPos,
                                                               CollisionContext collisionContext,
                                                               CallbackInfoReturnable<VoxelShape> cir){

        if (AVOID_BREAK_TORCH_WHEN_HOLD_PICKAXE.getBooleanValue()){
            Minecraft client = Minecraft.getInstance();
            if (client.level == null || client.player == null) return;
            if (!client.player.getMainHandItem().is(ItemTags.PICKAXES)) return;
            cir.setReturnValue(Shapes.empty());
        }
    }

}
