package dev.unlimitedvoid.client;

import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.entity.TojiEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;

public final class TojiRenderer extends HumanoidMobRenderer<TojiEntity,PlayerModel<TojiEntity>> {
    private static final ResourceLocation SKIN=new ResourceLocation(UnlimitedVoid.ID,"textures/entity/toji.png");
    public TojiRenderer(EntityRendererProvider.Context ctx){super(ctx,new FighterModel(ctx.bakeLayer(ModelLayers.PLAYER)),.45f);addLayer(new InventoryCurse(this));addLayer(new SecondBlade(this));}
    @Override public ResourceLocation getTextureLocation(TojiEntity e){return SKIN;}
    private static final class SecondBlade extends RenderLayer<TojiEntity,PlayerModel<TojiEntity>>{
        SecondBlade(TojiRenderer renderer){super(renderer);}
        @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,TojiEntity e,float limb,float amount,float partial,float age,float yaw,float pitch){
            if(!dev.unlimitedvoid.item.CursedToolItem.dual(e)||e.isInvisible())return;
            pose.pushPose();getParentModel().translateToHand(net.minecraft.world.entity.HumanoidArm.LEFT,pose);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));pose.translate(-1/16.0,.125,-.625);
            net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(e,e.getMainHandItem(),net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND,true,pose,buffers,e.level(),light,OverlayTexture.NO_OVERLAY,e.getId());pose.popPose();
        }
    }
    private static final class FighterModel extends PlayerModel<TojiEntity>{
        FighterModel(ModelPart root){super(root,false);}
        @Override public void setupAnim(TojiEntity e,float swing,float amount,float age,float yaw,float pitch){
            super.setupAnim(e,swing,amount,age,yaw,pitch);body.yRot=0;body.xRot=0;rightArm.x=-5;leftArm.x=5;rightArm.z=leftArm.z=0;
            if(e.drawing()){rightArm.xRot=-1.6f;rightArm.yRot=-.9f;leftArm.xRot=-.8f;body.yRot=-.25f;}
            else if(e.attackAge(age-e.tickCount)<18){
                float t=e.attackAge(age-e.tickCount),wind=Math.min(1,t/4),release=Math.max(0,Math.min(1,(t-4)/3)),recover=Math.max(0,Math.min(1,(t-11)/7));
                float twist=(-.35f*wind+.7f*release)*(1-recover);body.yRot=twist;head.yRot-=twist*.6f;body.xRot=.18f*release*(1-recover);
                boolean left=e.combo()==1&&dev.unlimitedvoid.item.CursedToolItem.dual(e);var hit=left?leftArm:rightArm;var guard=left?rightArm:leftArm;
                hit.xRot=(-1.0f*wind-.65f*release)*(1-recover);hit.yRot=(left?1:-1)*(.65f*wind-.65f*release)*(1-recover);guard.xRot=-.8f*(1-recover);
                if(e.combo()==2){rightArm.xRot=(-2.6f*wind+1.8f*release)*(1-recover);leftArm.xRot=rightArm.xRot;}
                rightArm.x=-5*(float)Math.cos(twist);rightArm.z=-5*(float)Math.sin(twist);leftArm.x=-rightArm.x;leftArm.z=-rightArm.z;
                rightLeg.xRot=-.35f*release*(1-recover);leftLeg.xRot=.35f*release*(1-recover);
            }
            rightSleeve.copyFrom(rightArm);leftSleeve.copyFrom(leftArm);jacket.copyFrom(body);hat.copyFrom(head);rightPants.copyFrom(rightLeg);leftPants.copyFrom(leftLeg);
        }
    }
    /** Shoulder inventory follows the torso; animated mouth opens while drawing a weapon. */
    private static final class InventoryCurse extends RenderLayer<TojiEntity,PlayerModel<TojiEntity>>{
        final ModelPart root,jaw;
        final ResourceLocation texture=new ResourceLocation(UnlimitedVoid.ID,"textures/entity/inventory_curse.png");
        InventoryCurse(TojiRenderer parent){super(parent);var mesh=new MeshDefinition();var base=mesh.getRoot();
            for(int i=0;i<18;i++){double a=i*.29;float x=(float)Math.cos(a)*6,y=2+i*.5f,z=(float)Math.sin(a)*4;
                base.addOrReplaceChild("segment"+i,CubeListBuilder.create().texOffs(0,0).addBox(-1.6f,-1.6f,-1.6f,3.2f,3.2f,3.2f,new CubeDeformation(.05f)),PartPose.offsetAndRotation(x,y,z,0,0,(float)a));}
            base.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,0).addBox(-2,-1.5f,-2,4,2.5f,4),PartPose.offset(-6,3,-3));
            base.addOrReplaceChild("jaw",CubeListBuilder.create().texOffs(0,10).addBox(-2,0,-3,4,1,3),PartPose.offset(-6,4,-2));
            base.addOrReplaceChild("eyes",CubeListBuilder.create().texOffs(22,0).addBox(-1.4f,0,0,.7f,.6f,.3f).addBox(.7f,0,0,.7f,.6f,.3f),PartPose.offset(-6,2.5f,-5.1f));
            root=LayerDefinition.create(mesh,32,32).bakeRoot();jaw=root.getChild("jaw");
        }
        @Override public void render(PoseStack poses,MultiBufferSource buffers,int light,TojiEntity e,float swing,float amount,float partial,float age,float yaw,float pitch){
            if(e.rampaging()||e.isInvisible())return;poses.pushPose();getParentModel().body.translateAndRotate(poses);jaw.xRot=e.drawing()?.65f:.05f;root.render(poses,buffers.getBuffer(RenderType.entityCutoutNoCull(texture)),light,OverlayTexture.NO_OVERLAY);poses.popPose();
        }
    }
}
