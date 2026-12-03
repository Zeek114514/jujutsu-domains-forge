package dev.unlimitedvoid.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerMarkingsMixin {
    @Inject(method={"renderRightHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;)V","m_117770_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;)V"},at=@At("RETURN"),remap=false)
    private void unlimitedvoid$rightMarks(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer player,CallbackInfo info){dev.unlimitedvoid.client.SukunaMarkings.arm(pose,buffers,light,player,((PlayerRenderer)(Object)this).getModel().rightArm,false,net.minecraft.client.Minecraft.getInstance().getFrameTime(),true);}
    @Inject(method={"renderLeftHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;)V","m_117813_(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;)V"},at=@At("RETURN"),remap=false)
    private void unlimitedvoid$leftMarks(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer player,CallbackInfo info){dev.unlimitedvoid.client.SukunaMarkings.arm(pose,buffers,light,player,((PlayerRenderer)(Object)this).getModel().leftArm,true,net.minecraft.client.Minecraft.getInstance().getFrameTime(),true);}
}
